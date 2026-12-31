package com.cleanhub;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.List;

/** Small, locally sampled optical surfaces. Child controls stay at native resolution. */
final class LiquidGlass extends JPanel {
    private final JComponent backdrop;
    private final boolean enabled;
    private BufferedImage sample;
    private final List<JButton> buttons = new java.util.ArrayList<>();
    private int light = -1;
    private final MouseAdapter follow = new MouseAdapter() {
        @Override public void mouseMoved(MouseEvent e) {
            light = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), LiquidGlass.this).x;
            repaint();
        }
        @Override public void mouseExited(MouseEvent e) {
            if (!contains(SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), LiquidGlass.this))) {
                light = -1;
                repaint();
            }
        }
    };

    LiquidGlass(JComponent backdrop, boolean enabled) {
        super(new BorderLayout(4,0));
        this.backdrop = backdrop;
        this.enabled = enabled;
        setOpaque(false);
        setBorder(backdrop == null ? new EmptyBorder(17,18,19,18) : new EmptyBorder(12,22,14,22));
        if (enabled) watch(this);
    }

    private void watch(Component c) {
        c.addMouseListener(follow);
        c.addMouseMotionListener(follow);
    }

    @Override protected void addImpl(Component child, Object constraints, int index) {
        super.addImpl(child, constraints, index);
        if (enabled && !(child instanceof JButton)) watch(child);
    }

    void invalidateSample() {
        sample = null;
        repaint();
    }

    void animate(JButton button) {
        if (!enabled) return;
        buttons.add(button);
        if (button.getParent() != this) watch(button);
        // Compress the moving surface, never the button's hit target.
        Timer spring = new Timer(16, new ActionListener() {
            float displacement, velocity;
            public void actionPerformed(ActionEvent e) {
                var m = button.getModel();
                float goal = m.isPressed() && m.isArmed() ? 2 : m.isRollover() ? -1 : 0;
                velocity = velocity * .56f + (goal-displacement)*.27f;
                displacement += velocity;
                if (Math.abs(goal-displacement)+Math.abs(velocity) < .015f) {
                    displacement = goal;
                    ((Timer)e.getSource()).stop();
                }
                button.putClientProperty("lift", displacement);
                repaint();
            }
        });
        button.addChangeListener(e -> { if (button.isShowing()) spring.start(); });
    }

    private BufferedImage sample(int w, int h) {
        // Only read the strip underneath the floating search field, never the full list.
        BufferedImage src = new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g = src.createGraphics();
        g.translate(-getX(),-getY());
        backdrop.printAll(g);
        g.dispose();
        float[] weights = new float[15];
        java.util.Arrays.fill(weights, 1f/weights.length);
        BufferedImage soft = src;
        for (int n : new int[]{15,1}) {
            soft = new ConvolveOp(new Kernel(n,15/n,weights),ConvolveOp.EDGE_NO_OP,null).filter(soft,null);
        }
        // Bend the sharp sample inward along the two long edges, fading into frost.
        for (int i=0;i<5;i++) {
            int y = 8+i;
            int offset = (5-i)*(5-i)/2;
            for (int x=8;x<w-8;x++) {
                soft.setRGB(x,y,src.getRGB(x,y+offset));
                soft.setRGB(x,h-y-2,src.getRGB(x,h-y-2-offset));
            }
        }
        return soft;
    }

    @Override protected void paintComponent(Graphics graphics) {
        int w = getWidth(), h = getHeight();
        if (w < 40 || h < 30) return;
        Graphics2D g = (Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        int arc = backdrop == null ? 32 : 28;
        var surface = new RoundRectangle2D.Float(8,8,w-16,h-18,arc,arc);
        if (!enabled) {
            g.setColor(UIManager.getColor("TextField.background"));
            g.fill(surface);
            g.setColor(UIManager.getColor("Label.foreground"));
            g.draw(surface);
            g.dispose();
            return;
        }
        for (int i=7;i>=0;i--) {
            g.setColor(new Color(15,18,26, i<2 ? 9 : 3));
            g.fillRoundRect(8-i,10-i,w-16+2*i,h-18+2*i,arc+2*i,arc+2*i);
        }
        Graphics2D lens = (Graphics2D)g.create();
        lens.clip(surface);
        if (backdrop != null) {
            if (sample == null || sample.getWidth()!=w || sample.getHeight()!=h) sample = sample(w,h);
            lens.drawImage(sample,0,0,null);
        }
        lens.setPaint(new LinearGradientPaint(0,8,0,h-10,new float[]{0,.08f,.55f,.94f,1},
                new Color[]{new Color(255,255,255,240), new Color(255,255,255,178),
                        new Color(245,246,248,165),new Color(248,248,250,214),new Color(190,193,199,160)}));
        lens.fill(surface);
        if (light >= 0) {
            lens.setPaint(new RadialGradientPaint(light,9,92,new float[]{0,1},
                    new Color[]{new Color(255,255,255,190),new Color(255,255,255,0)}));
            lens.fill(surface);
        }
        // Catch light on the upper lip, with a darker return along the bottom.
        float center = light < 0 ? w*.25f : light;
        lens.setStroke(new BasicStroke(3.5f));
        lens.setPaint(new RadialGradientPaint(center, 8, w*.42f, new float[]{0,1},
                new Color[]{Color.WHITE,new Color(255,255,255,0)}));
        lens.draw(new RoundRectangle2D.Float(9,9,w-18,h-20,arc,arc));
        lens.dispose();
        g.setPaint(new GradientPaint(0,8,Color.WHITE,0,h-10,new Color(255,255,255,95)));
        g.draw(surface);
        for (JButton button : buttons) highlight(g, button);
        g.dispose();
    }

    private void highlight(Graphics2D g, JButton b) {
        if (!b.isEnabled() || !b.isVisible()) return;
        boolean primary = Boolean.TRUE.equals(b.getClientProperty("primary"));
        Float lift = (Float)b.getClientProperty("lift");
        float d = lift == null ? 0 : lift;
        if (!primary && Math.abs(d)<.01) return;
        Rectangle r = SwingUtilities.convertRectangle(b.getParent(),b.getBounds(),this);
        Shape shape = new RoundRectangle2D.Float(r.x+d,r.y+d,r.width-2*d,r.height-2*d,19,19);
        g.setColor(primary ? new Color(0x066AD6) : new Color(0,0,0,17));
        g.fill(shape);
        if (primary && light >= 0) {
            g.setPaint(new RadialGradientPaint(light,r.y,62,new float[]{0,1},
                    new Color[]{new Color(255,255,255,55),new Color(255,255,255,0)}));
            g.fill(shape);
        }
    }
}
