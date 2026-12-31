package com.cleanhub;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/** Monochrome category glyphs, not third-party brand assets. */
record Symbol(String key, int size) implements Icon {
    public int getIconHeight() { return size; }
    public int getIconWidth() { return size; }

    @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D)graphics.create();
        g.translate(x,y);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(size/24., size/24.);
        if (size >= 32) {
            g.setColor(new Color(0x13000000, true));
            g.fillRoundRect(0,0,24,24,7,7);
            g.setColor(new Color(0xFAFAFB));
            g.fill(new RoundRectangle2D.Double(.45,.45,23.1,22.8,6.5,6.5));
            g.translate(4,4);
            g.scale(2./3,2./3);
        }
        g.setColor(c.getForeground());
        g.setStroke(new BasicStroke(1.75f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        switch (key) {
            case "search", "voidtools.Everything" -> { g.drawOval(3,3,14,14); g.drawLine(15,15,21,21); }
            case "external" -> { path(g,6,18,18,6,8,6); g.drawLine(18,6,18,16); }
            case "more" -> path(g,9,5,16,12,9,19);
            case "download" -> { path(g,5,16,5,20,19,20,19,16); path(g,7,10,12,15,17,10); g.drawLine(12,3,12,15); }
            case "shield" -> { path(g,12,2,20,5,19,15,16,19,12,22,8,19,5,15,4,5,12,2); path(g,9,12,11,14,15,10); }
            case "open", "VideoLAN.VLC" -> path(g,6,4,20,12,6,20,6,4);
            case "Microsoft.VisualStudioCode", "OpenJS.NodeJS.LTS", "Python.Python.3.14" -> {
                path(g,7,6,1,12,7,18); path(g,17,6,23,12,17,18); g.drawLine(14,3,10,21);
            }
            case "Git.Git" -> {
                g.drawOval(4,2,5,5); g.drawOval(4,17,5,5); g.drawOval(15,5,5,5);
                path(g,6,7,6,17,17,10);
            }
            case "Google.Chrome", "Mozilla.Firefox" -> {
                g.drawOval(2,2,20,20); g.drawOval(8,2,8,20); g.drawLine(2,12,22,12);
            }
            case "Notepad++.Notepad++", "TheDocumentFoundation.LibreOffice", "SumatraPDF.SumatraPDF" -> {
                g.drawRoundRect(5,2,14,20,3,3); g.drawLine(8,8,16,8); g.drawLine(8,12,14,12);
            }
            case "OBSProject.OBSStudio", "ShareX.ShareX" -> {
                g.drawRoundRect(2,5,20,15,4,4); g.drawOval(8,9,7,7);
            }
            case "KeePassXCTeam.KeePassXC" -> { g.drawArc(7,2,10,14,0,180); g.drawRoundRect(4,9,16,12,4,4); }
            case "Audacity.Audacity" -> { for (int i=0;i<5;i++) g.drawLine(4+i*4,3+Math.abs(i-2)*3,4+i*4,21-Math.abs(i-2)*3); }
            case "PuTTY.PuTTY" -> { path(g,3,5,10,12,3,19); g.drawLine(12,19,21,19); }
            default -> { path(g,12,2,21,7,21,17,12,22,3,17,3,7,12,2); path(g,3,7,12,12,21,7); g.drawLine(12,12,12,22); }
        }
        g.dispose();
    }

    private static void path(Graphics2D g, int... points) {
        Path2D path = new Path2D.Float();
        path.moveTo(points[0],points[1]);
        for (int i=2;i<points.length;i+=2) path.lineTo(points[i],points[i+1]);
        g.draw(path);
    }
}
