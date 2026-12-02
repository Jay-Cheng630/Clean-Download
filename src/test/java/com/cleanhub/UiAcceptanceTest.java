package com.cleanhub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.*;
import org.junit.jupiter.api.io.TempDir;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowEvent;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledOnOs(OS.WINDOWS)
class UiAcceptanceTest {
    @TempDir Path directory;

    private static <T> T find(Container parent, String name, Class<T> type) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child) && (name == null || name.equals(child.getName()))) return type.cast(child);
            if (child instanceof Container container) {
                T found = find(container, name, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void capture(MainApp app, String name) throws Exception {
        Path output = Path.of("target/ui-acceptance");
        Files.createDirectories(output);
        var image = new java.awt.image.BufferedImage(app.getWidth(), app.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        try { app.printAll(graphics); }
        finally { graphics.dispose(); }
        javax.imageio.ImageIO.write(image, "png", output.resolve(name + ".png").toFile());
    }

    @Test void minimumLayoutAndArchitectureChangePreserveExplicitSelection() throws Exception {
        MainApp.configureAppearance();
        SwingUtilities.invokeAndWait(() -> {
            MainApp app = new MainApp(unusuallyLongCatalogue());
            try {
                app.setVisible(true);
                for (Dimension size : List.of(new Dimension(780, 580), new Dimension(1000, 720), new Dimension(1200, 850))) {
                    app.setSize(size);
                    app.validate();
                    for (String name : List.of("download", "cancel", "install", "installer-choice", "architecture")) {
                        JComponent control = find(app, name, JComponent.class);
                        assertEquals(control.getWidth(), control.getVisibleRect().width, name);
                        assertEquals(control.getHeight(), control.getVisibleRect().height, name);
                        assertTrue(control.getHeight() >= 28, name);
                    }
                    JTextArea result = find(app, "verification", JTextArea.class);
                    assertTrue(result.getVisibleRect().height >= result.getFontMetrics(result.getFont()).getHeight() * 5);
                    capture(app, "long-name-" + size.width);
                }
                JComboBox<?> choices = find(app, "installer-choice", JComboBox.class);
                choices.setSelectedIndex(0);
                assertTrue(find(app, "download", JButton.class).isEnabled());
                find(app, "architecture", JComboBox.class).setSelectedItem("arm64");
                assertEquals(-1, choices.getSelectedIndex());
                assertFalse(find(app, "download", JButton.class).isEnabled());
                assertFalse(find(app, "install", JButton.class).isEnabled());
                find(app, "search", JTextField.class).setText("不存在的软件");
                capture(app, "empty-results");
                var busy = MainApp.class.getDeclaredField("busy");
                busy.setAccessible(true);
                busy.setBoolean(app, true);
                app.dispatchEvent(new WindowEvent(app, WindowEvent.WINDOW_CLOSING));
                var cancelled = MainApp.class.getDeclaredField("cancelled");
                cancelled.setAccessible(true);
                assertTrue(((AtomicBoolean) cancelled.get(app)).get());
                assertTrue(app.isDisplayable());
                assertFalse(find(app, "cancel", JButton.class).isEnabled());
                busy.setBoolean(app, false);
                app.dispatchEvent(new WindowEvent(app, WindowEvent.WINDOW_CLOSING));
                assertFalse(app.isDisplayable());
            } catch (Exception e) { throw new AssertionError(e); }
            finally { app.dispose(); }
        });
    }

    private static Catalog unusuallyLongCatalogue() {
        try {
            Catalog catalog = Catalog.load();
            var s = catalog.software().get(0);
            var longName = new Catalog.Software(s.id(), "用于布局验收的超长软件名称 Visual Studio Code Extended Name",
                    s.publisher(), s.aliases(), s.website(), s.downloadPage(), s.instructions(), s.identityEvidence(),
                    s.reviewed(), s.downloadPrefixes(), s.redirectHosts(), s.signerNames(),
                    "2026.12.02.123456789-preview-long-version", s.manifest(), s.installers());
            return new Catalog(catalog.generated(), catalog.upstreamCommit(), List.of(longName));
        } catch (Exception e) { throw new AssertionError(e); }
    }

    @Test @EnabledIfEnvironmentVariable(named="CLEAN_DOWNLOAD_NETWORK_TESTS", matches="true")
    void actualUiRejectsWrongHashAndPublisherWithoutLaunching() throws Exception {
        MainApp.configureAppearance();
        Catalog catalog = Catalog.load();
        var original = catalog.software().stream().filter(s -> s.id().equals("voidtools.Everything")).findFirst().orElseThrow();
        var installer = original.installers().stream().filter(i -> i.architecture().equals("x64") && i.type().equals("wix")).findFirst().orElseThrow();
        for (String scenario : List.of("cancelled", "network-failure", "wrong-hash", "wrong-publisher", "signed-success")) {
            var chosen = new Catalog.Installer(installer.architecture(), installer.scope(), installer.type(), scenario.equals("network-failure") ? "https://clean-download-test.invalid/sample.exe" : installer.url(),
                    scenario.equals("wrong-hash") ? "0".repeat(64) : installer.sha256(), installer.hashSource());
            var software = new Catalog.Software(original.id(), original.name(), original.publisher(), original.aliases(),
                    original.website(), original.downloadPage(), original.instructions(), original.identityEvidence(),
                    original.reviewed(), scenario.equals("network-failure") ? List.of("https://clean-download-test.invalid/") : original.downloadPrefixes(), original.redirectHosts(),
                    scenario.equals("wrong-publisher") ? List.of("Controlled Mismatch") : original.signerNames(),
                    original.version(), original.manifest(), List.of(chosen));
            AtomicReference<MainApp> frame = new AtomicReference<>();
            AtomicReference<Throwable> failure = new AtomicReference<>();
            try {
                SwingUtilities.invokeAndWait(() -> {
                    MainApp app = new MainApp(new Catalog(catalog.generated(), catalog.upstreamCommit(), List.of(software)));
                    frame.set(app);
                    app.setVisible(true);
                    find(app, "installer-choice", JComboBox.class).setSelectedIndex(0);
                    Timer choose = new Timer(300, e -> {
                        try {
                            for (Window owned : app.getOwnedWindows()) {
                                if (!(owned instanceof JDialog dialog)) continue;
                                JFileChooser chooser = find(dialog, null, JFileChooser.class);
                                if (chooser != null) {
                                    chooser.setSelectedFile(directory.toFile());
                                    chooser.approveSelection();
                                    return;
                                }
                            }
                            throw new AssertionError("Missing directory chooser");
                        } catch (Throwable t) {
                            failure.set(t);
                            for (Window owned : app.getOwnedWindows()) owned.dispose();
                        }
                    });
                    choose.setRepeats(false);
                    choose.start();
                    find(app, "download", JButton.class).doClick();
                    if (scenario.equals("cancelled")) find(app, "cancel", JButton.class).doClick();
                });
                if (failure.get() != null) throw new AssertionError(failure.get());
                AtomicBoolean finished = new AtomicBoolean();
                long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(120);
                do {
                    Thread.sleep(100);
                    SwingUtilities.invokeAndWait(() -> {
                        MainApp app = frame.get();
                        finished.set(!find(app, "cancel", JButton.class).isEnabled()
                                && find(app, "download", JButton.class).isEnabled());
                        try {
                            if (!finished.get()) {
                                String status = find(app, null, JProgressBar.class).getValue() == 100 ? "-verifying" : "-downloading";
                                capture(app, scenario + status);
                            }
                        } catch (Exception e) { failure.set(e); }
                    });
                } while (!finished.get() && System.nanoTime() < deadline);
                assertTrue(finished.get(), "Download timed out");
                SwingUtilities.invokeAndWait(() -> {
                    MainApp app = frame.get();
                    String result = find(app, "verification", JTextArea.class).getText();
                    if (scenario.equals("cancelled")) assertTrue(result.contains("取消"), result);
                    if (scenario.equals("network-failure")) assertTrue(result.contains("clean-download-test.invalid"), result);
                    if (scenario.equals("wrong-hash")) assertTrue(result.contains("SHA-256 不一致"), result);
                    if (scenario.equals("wrong-publisher")) assertTrue(result.contains("发布者不符"), result);
                    if (scenario.equals("signed-success")) assertTrue(result.contains("签名有效且发布者匹配"), result);
                    assertEquals(scenario.equals("signed-success"), find(app, "install", JButton.class).isEnabled());
                    try { capture(app, scenario); }
                    catch (Exception e) { throw new AssertionError(e); }
                });
                if (failure.get() != null) throw new AssertionError(failure.get());
            } finally {
                if (frame.get() != null) SwingUtilities.invokeAndWait(() -> frame.get().dispose());
            }
        }
    }
}
