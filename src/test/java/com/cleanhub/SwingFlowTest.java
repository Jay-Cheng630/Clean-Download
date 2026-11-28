package com.cleanhub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.*;
import javax.swing.*;
import java.awt.*;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

@EnabledOnOs(OS.WINDOWS)
class SwingFlowTest {
    private static <T> T find(Container parent, String name, Class<T> type) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child) && (name == null || name.equals(child.getName()))) return type.cast(child);
            if (child instanceof Container container) { T match = find(container, name, type); if (match != null) return match; }
        }
        return null;
    }
    @Test @EnabledIfEnvironmentVariable(named="CLEAN_DOWNLOAD_NETWORK_TESTS", matches="true")
    void actualDownloadButtonCompletesVerificationAndSelectionClearsInstallGate(@org.junit.jupiter.api.io.TempDir java.nio.file.Path directory) throws Exception {
        AtomicReference<MainApp> frame = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        var catalog = Catalog.load();
        try {
            SwingUtilities.invokeAndWait(() -> {
                MainApp app = new MainApp(catalog); frame.set(app); app.setVisible(true);
                find(app, "search", JTextField.class).setText("压缩");
                JComboBox<?> choices = find(app, "installer-choice", JComboBox.class);
                for (int n = 0; n < choices.getItemCount(); n++)
                    if (((Catalog.Installer) choices.getItemAt(n)).type().equals("exe")) { choices.setSelectedIndex(n); break; }
                Timer chooseDirectory = new Timer(300, e -> {
                    try {
                        var chooser = Arrays.stream(app.getOwnedWindows()).filter(JDialog.class::isInstance)
                                .map(w -> find((Container) w, null, JFileChooser.class)).filter(java.util.Objects::nonNull).findFirst().orElseThrow();
                        chooser.setSelectedFile(directory.toFile()); chooser.approveSelection();
                    } catch (Throwable t) {
                        failure.set(t); for (Window w : app.getOwnedWindows()) if (w instanceof JDialog) w.dispose();
                    }
                });
                chooseDirectory.setRepeats(false); chooseDirectory.start();
                find(app, "download", JButton.class).doClick();
            });
            if (failure.get() != null) throw new AssertionError(failure.get());
            var finished = new java.util.concurrent.atomic.AtomicBoolean();
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(120);
            do {
                Thread.sleep(100);
                SwingUtilities.invokeAndWait(() -> finished.set(!find(frame.get(), null, JProgressBar.class).isIndeterminate()
                        && !find(frame.get(), "cancel", JButton.class).isEnabled()));
            } while (!finished.get() && System.nanoTime() < deadline);
            assertTrue(finished.get(), "UI download/verification timed out");
            SwingUtilities.invokeAndWait(() -> {
                assertTrue(find(frame.get(), "install", JButton.class).isEnabled(), find(frame.get(), null, JTextArea.class).getText());
                assertTrue(find(frame.get(), null, JTextArea.class).getText().contains("未签名"));
                find(frame.get(), "search", JTextField.class).setText("vscode");
                assertFalse(find(frame.get(), "install", JButton.class).isEnabled());
            });
        } finally { if (frame.get() != null) SwingUtilities.invokeAndWait(() -> frame.get().dispose()); }
    }
    @Test void dialogsLockOperationsAndCancellationRestoresUiWithoutLaunching() throws Exception {
        Catalog catalog = Catalog.load();
        SwingUtilities.invokeAndWait(() -> {
            MainApp app = new MainApp(catalog);
            AtomicReference<Throwable> failure = new AtomicReference<>();
            try {
                app.setVisible(true);
                find(app, "installer-choice", JComboBox.class).setSelectedIndex(0);
                var busy = MainApp.class.getDeclaredField("busy"); busy.setAccessible(true);
                var start = MainApp.class.getDeclaredMethod("startDownload"); start.setAccessible(true);
                Timer cancelDialog = new Timer(200, e -> {
                    try {
                        assertTrue(busy.getBoolean(app));
                        assertFalse(find(app, "download", JButton.class).isEnabled());
                        start.invoke(app); // Queued repeat invocation must return without opening another dialog.
                    } catch (Throwable t) { failure.set(t); }
                    finally { for (Window w : app.getOwnedWindows()) if (w instanceof JDialog) w.dispose(); }
                });
                cancelDialog.setRepeats(false); cancelDialog.start();
                start.invoke(app);
                if (failure.get() != null) throw new AssertionError(failure.get());
                assertFalse(busy.getBoolean(app));
                assertTrue(find(app, "download", JButton.class).isEnabled());
                assertFalse(find(app, "install", JButton.class).isEnabled());
                // Controlled snapshot with no file: dismiss confirmation; never enter Desktop.open.
                var snapshot = Arrays.stream(MainApp.class.getDeclaredClasses()).filter(c -> c.getSimpleName().equals("Ready")).findFirst().orElseThrow();
                var constructor = snapshot.getDeclaredConstructors()[0]; constructor.setAccessible(true);
                var ready = MainApp.class.getDeclaredField("ready"); ready.setAccessible(true);
                var software = catalog.software().get(0);
                ready.set(app, constructor.newInstance(new DownloadUtil.Downloaded(null, software.installers().get(0).sha256(), null),
                        new WindowsVerifier.Signature(WindowsVerifier.Status.VALID, "controlled", "test only"), software, software.installers().get(0)));
                var install = MainApp.class.getDeclaredMethod("startInstaller"); install.setAccessible(true);
                Timer dismissConfirmation = new Timer(200, e -> {
                    try {
                        assertTrue(busy.getBoolean(app));
                        assertFalse(find(app, "install", JButton.class).isEnabled());
                        install.invoke(app);
                    } catch (Throwable t) { failure.set(t); }
                    finally { for (Window w : app.getOwnedWindows()) if (w instanceof JDialog) w.dispose(); }
                });
                dismissConfirmation.setRepeats(false); dismissConfirmation.start(); install.invoke(app);
                if (failure.get() != null) throw new AssertionError(failure.get());
                assertFalse(busy.getBoolean(app));
                assertTrue(find(app, "install", JButton.class).isEnabled());
                find(app, "search", JTextField.class).setText("不存在的软件");
                assertFalse(find(app, "install", JButton.class).isEnabled());
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            finally { app.dispose(); }
        });
    }
    @Test void chineseSearchAndExplicitInstallerSelectionOnEdt() throws Exception {
        Catalog catalog = Catalog.load();
        MainApp.configureAppearance();
        AtomicReference<MainApp> frame = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                MainApp app = new MainApp(catalog); frame.set(app); app.setVisible(true);
                JTextField search = find(app, "search", JTextField.class);
                JTable table = find(app, "software-list", JTable.class);
                JButton download = find(app, "download", JButton.class);
                JButton install = find(app, "install", JButton.class);
                JComboBox<?> choice = find(app, "installer-choice", JComboBox.class);
                assertEquals(catalog.software().size(), table.getRowCount());
                assertFalse(download.isEnabled()); assertFalse(install.isEnabled());
                search.setText("压缩"); assertEquals(1, table.getRowCount()); assertEquals("7-Zip", table.getValueAt(0, 0));
                assertEquals(-1, choice.getSelectedIndex());
                search.setText(""); app.validate();
                var image = new java.awt.image.BufferedImage(app.getWidth(), app.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
                var graphics = image.createGraphics();
                try { app.printAll(graphics); } finally { graphics.dispose(); }
                try { javax.imageio.ImageIO.write(image, "png", java.nio.file.Path.of("target/ui-preview.png").toFile()); }
                catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
                choice.setSelectedIndex(0); assertTrue(download.isEnabled()); assertFalse(install.isEnabled());
                JTextArea summary = find(app, "verification", JTextArea.class);
                JDialog sourceDialog = (JDialog) app.getOwnedWindows()[0];
                JTextArea evidence = find(sourceDialog, "evidence", JTextArea.class);
                assertTrue(summary.getText().contains("尚未下载"));
                assertFalse(summary.getText().contains("https://"));
                assertTrue(evidence.getText().contains(catalog.upstreamCommit()));
                assertTrue(evidence.getText().contains(((Catalog.Installer) choice.getSelectedItem()).sha256()));
                for (Dimension size : java.util.List.of(new Dimension(780, 580), new Dimension(1200, 850))) {
                    app.setSize(size); app.validate();
                    find(app, "source-details", JButton.class).doClick(); app.validate();
                    assertTrue(summary.isShowing()); assertTrue(summary.getVisibleRect().height > 0);
                    assertTrue(evidence.isShowing()); sourceDialog.setVisible(false); app.validate();
                    assertFalse(evidence.isShowing());
                }
                search.setText("不存在的软件"); assertEquals(0, table.getRowCount()); assertFalse(download.isEnabled()); assertFalse(install.isEnabled());
                search.setText("vscode"); assertEquals(1, table.getRowCount()); assertEquals("Visual Studio Code", table.getValueAt(0, 0));
                assertEquals(-1, choice.getSelectedIndex());
            });
        } finally { if (frame.get() != null) SwingUtilities.invokeAndWait(() -> frame.get().dispose()); }
    }
}
