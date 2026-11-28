package com.cleanhub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.*;
import javax.swing.*;
import java.awt.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

@EnabledOnOs(OS.WINDOWS)
class SwingFlowTest {
    private static <T> T find(Container parent, String name, Class<T> type) {
        for (Component child : parent.getComponents()) {
            if (name.equals(child.getName())) return type.cast(child);
            if (child instanceof Container container) { T match = find(container, name, type); if (match != null) return match; }
        }
        return null;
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
                search.setText("不存在的软件"); assertEquals(0, table.getRowCount()); assertFalse(download.isEnabled()); assertFalse(install.isEnabled());
                search.setText("vscode"); assertEquals(1, table.getRowCount()); assertEquals("Visual Studio Code", table.getValueAt(0, 0));
                assertEquals(-1, choice.getSelectedIndex());
            });
        } finally { if (frame.get() != null) SwingUtilities.invokeAndWait(() -> frame.get().dispose()); }
    }
}
