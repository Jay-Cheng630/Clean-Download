package com.cleanhub;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.*;

/** One application-local backdrop. Text and controls always paint at the device scale. */
final class LiquidGlass extends JPanel {
    private BufferedImage scene, frost;
    private final JPanel[] surfaces;
    private Point light;
    private final java.util.List<JButton> buttons = new java.util.ArrayList<>();

    LiquidGlass(JPanel... surfaces) {
        super(new BorderLayout(0, 10));
        this.surfaces = surfaces;
        MouseAdapter follow = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                moveLight(SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), LiquidGlass.this));
            }
            @Override public void mouseExited(MouseEvent e) {
                Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), LiquidGlass.this);
                if (!contains(p)) moveLight(null);
            }
        };
        for (JPanel panel : surfaces) {
            panel.setBorder(BorderFactory.createEmptyBorder(9, 14, 10, 14));
            prepare(panel, follow);
        }
        addMouseMotionListener(follow);
        addMouseListener(follow);
    }

    private void moveLight(Point p) {
        if (light != null) repaint(light.x - 165, light.y - 165, 330, 330);
        light = p;
        if (p != null) repaint(p.x - 165, p.y - 165, 330, 330);
    }

    private void prepare(Component c, MouseAdapter follow) {
        c.addMouseMotionListener(follow);
        c.addMouseListener(follow);
        if (c instanceof JPanel || c instanceof JScrollPane || c instanceof JViewport
                || c instanceof JTable || c instanceof JTextArea) {
            ((JComponent)c).setOpaque(false);
        }
        if (c instanceof JScrollPane pane) {
            pane.setBorder(BorderFactory.createEmptyBorder());
            pane.setViewportBorder(null);
            pane.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        }
        if (c instanceof JTable table) {
            table.setForeground(new Color(0x102D40));
            table.setSelectionBackground(new Color(0x096970));
            table.setSelectionForeground(Color.WHITE);
        }
        if (c instanceof JButton button) {
            buttons.add(button);
            button.setContentAreaFilled(false);
            button.setOpaque(false);
            button.setRolloverEnabled(true);
            button.setBorder(new javax.swing.border.EmptyBorder(6, 13, 6, 13) {
                @Override public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
                    Graphics2D pen = (Graphics2D)g.create();
                    smooth(pen);
                    ButtonModel model = button.getModel();
                    pen.setColor(button.isFocusOwner() ? new Color(0x00556B)
                            : new Color(255,255,255,model.isRollover() ? 255 : 175));
                    pen.setStroke(new BasicStroke(button.isFocusOwner() ? 2f : 1f));
                    pen.drawRoundRect(1,1,w-3,h-3,h-3,h-3);
                    pen.dispose();
                }
            });
            button.setForeground(new Color(0x083E52));
        }
        if (c instanceof JPanel || c instanceof JScrollPane || c instanceof JViewport) {
            for (Component child : ((Container)c).getComponents()) prepare(child, follow);
        }
    }

    private static void smooth(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    private void backdrop(int w, int h) {
        // Quarter-resolution blur, regenerated only on resize.
        if (scene != null && scene.getWidth() == w && scene.getHeight() == h) return;
        scene = new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scene.createGraphics();
        smooth(g);
        g.setPaint(new GradientPaint(0,0,new Color(0x99E4DA),w,h,new Color(0x7E98DE)));
        g.fillRect(0,0,w,h);
        g.scale(w/1000.0,h/720.0);
        for (int i=0; i<4; i++) {
            int y = 80 + i*195;
            CubicCurve2D wave = new CubicCurve2D.Float(-100,y+120,300,y-390,570,y+310,1100,y-120);
            g.setStroke(new BasicStroke(135));
            g.setPaint(new GradientPaint(90,y-65,new Color(0x228FAD),175,y+70,
                    new Color(0xB5FFF0),true));
            g.draw(wave);
            g.setStroke(new BasicStroke(3));
            g.setColor(new Color(255,255,255,150));
            g.draw(wave);
        }
        g.dispose();
        BufferedImage small = new BufferedImage(Math.max(9,w/4), Math.max(9,h/4), BufferedImage.TYPE_INT_RGB);
        g = small.createGraphics();
        smooth(g);
        g.drawImage(scene,0,0,small.getWidth(),small.getHeight(),null);
        g.dispose();
        float[] kernel = new float[9];
        java.util.Arrays.fill(kernel,1f/9);
        frost = small;
        for (int width : new int[]{9,1}) {
            frost = new ConvolveOp(new Kernel(width,9/width,kernel),
                    ConvolveOp.EDGE_NO_OP,null).filter(frost,null);
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        int w=getWidth(), h=getHeight();
        if (w<=0 || h<=0) return;
        backdrop(w,h);
        Graphics2D g=(Graphics2D)graphics.create();
        smooth(g);
        g.drawImage(scene,0,0,null);
        for (JPanel panel : surfaces) {
            Rectangle r=panel.getBounds();
            if (r.isEmpty()) continue;
            int x=r.x, y=r.y, a=r.width, b=r.height;
            g.setColor(new Color(8,49,83,42));
            g.fillRoundRect(x,y+4,a,b,36,36);
            Graphics2D lens=(Graphics2D)g.create();
            // Successive inset clips sample progressively less displaced background.
            for (int inset : new int[]{0,2,4,7}) {
                int arc=36-2*inset;
                lens.clip(new RoundRectangle2D.Float(x+inset,y+inset,a-2*inset,b-2*inset,arc,arc));
                int offset=2*(7-inset);
                lens.drawImage(inset==7 ? frost : scene,x-offset,y-offset,x+a+offset,y+b+offset,
                        inset==7 ? x/4 : x, inset==7 ? y/4 : y,
                        inset==7 ? (x+a)/4 : x+a,inset==7 ? (y+b)/4 : y+b,null);
            }
            lens.dispose();
            Shape edge=new RoundRectangle2D.Float(x+.5f,y+.5f,a-1,b-1,36,36);
            g.setPaint(new GradientPaint(x,y,new Color(255,255,255,201),x,y+b,new Color(240,252,255,155)));
            g.fill(edge);
            if (light != null && r.intersects(light.x-160,light.y-160,320,320)) {
                g.setPaint(new RadialGradientPaint(light,160,new float[]{0,1},
                        new Color[]{new Color(255,255,255,145),new Color(255,255,255,0)}));
                g.fill(edge);
            }
            g.setPaint(new GradientPaint(x,y,Color.WHITE,x,y+b,new Color(255,255,255,115)));
            g.draw(edge);
        }
        for (JButton button : buttons) {
            Rectangle r = SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), this);
            if (r.isEmpty()) continue;
            ButtonModel model = button.getModel();
            boolean primary = "download".equals(button.getName()) && model.isEnabled();
            Color tint = primary ? new Color(0x63E4D3) : new Color(255,255,255,125);
            if (model.isPressed()) tint = new Color(0x69C6CE);
            else if (model.isRollover()) tint = primary ? new Color(0x32DBCB) : Color.WHITE;
            g.setPaint(new GradientPaint(r.x,r.y,new Color(255,255,255,205),r.x,r.y+r.height,tint));
            g.fillRoundRect(r.x,r.y,r.width,r.height,r.height,r.height);
        }
        g.dispose();
    }
}
