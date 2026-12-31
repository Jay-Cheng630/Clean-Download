package com.cleanhub;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

import java.awt.*;
import java.awt.event.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MainApp extends JFrame {
    private final Catalog catalog;
    private final JTextField search = new JTextField();
    private final DefaultTableModel rows = new DefaultTableModel(new String[]{"软件", "发布者", "版本"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(rows);
    private final JComboBox<String> architecture = new JComboBox<>(new String[]{"x64", "arm64", "x86"});
    private final JComboBox<Catalog.Installer> choices = new JComboBox<>();
    private final JTextArea details = new JTextArea();
    private final JTextArea evidence = new JTextArea();
    private final JButton expand = new JButton("来源与校验详情");
    private final JButton website = new JButton("官网");
    private final JButton downloadPage = new JButton("官方下载页");
    private final JButton instructions = new JButton("安装说明");
    private final JButton manifest = new JButton("清单来源");
    private final JButton download = new JButton("下载安装包");
    private final JButton cancel = new JButton("取消");
    private final JButton install = new JButton("启动安装器…");
    private final JProgressBar progress = new JProgressBar(0, 100);
    private final JLabel selectedName = new JLabel();
    private final JLabel resultCount = new JLabel();
    private final JLabel status = new JLabel("请选择软件和安装包");
    private List<Catalog.Software> visible = List.of();
    private boolean busy;
    private AtomicBoolean cancelled = new AtomicBoolean();
    private record Ready(DownloadUtil.Downloaded file, WindowsVerifier.Signature signature,
                         Catalog.Software software, Catalog.Installer installer) { }
    private Ready ready;

    public MainApp(Catalog catalog) {
        super("Clean-Download " + Objects.toString(MainApp.class.getPackage().getImplementationVersion(), "开发版") + " · 软件搜索与下载");
        this.catalog = catalog;
        setIconImage(new ImageIcon(Objects.requireNonNull(MainApp.class.getResource("/icon.png"), "缺少应用图标")).getImage());
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(780, 580));
        setSize(1000, 720);
        setLocationRelativeTo(null);
        setContentPane(buildWorkspace());
        bindActions();
        filter();
    }

    private static boolean glassEnabled() {
        return !Boolean.getBoolean("cleanhub.nativeUI")
                && !Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("win.highContrast.on"));
    }

    private static final Color INK = new Color(0x1D1D1F);
    private static final Color MUTED = new Color(0x64646B);
    private static final Color PAPER = new Color(0xF5F5F7);
    private final JLabel publisher = new JLabel();
    private final JLabel version = new JLabel();
    private final JLabel symbol = new JLabel();

    private static JPanel panel(LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        return p;
    }

    private JPanel buildWorkspace() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Color.WHITE);
        JPanel library = buildLibrary();
        root.add(library, BorderLayout.WEST);
        JPanel inspector = buildInspector();
        root.add(inspector, BorderLayout.CENTER);
        root.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                int width = Math.max(262, Math.min(410, root.getWidth() / 3));
                library.setPreferredSize(new Dimension(width, 0));
                int gutter = Math.max(28, (root.getWidth()-width-780)/2);
                int extra = Math.max(0, (root.getHeight()-680)/2);
                inspector.setBorder(BorderFactory.createEmptyBorder(24+extra, gutter, 12+extra, gutter));
                root.revalidate();
            }
        });
        return root;
    }

    private JPanel buildLibrary() {
        JPanel library = new JPanel(new BorderLayout());
        library.setPreferredSize(new Dimension(320, 0));
        library.setBackground(PAPER);
        library.setBorder(BorderFactory.createMatteBorder(0,0,0,1,new Color(0xE3E3E6)));
        table.setName("software-list");
        table.setTableHeader(null);
        table.setRowHeight(62);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension());
        table.setBackground(PAPER);
        table.setSelectionBackground(new Color(0xDFEBFF));
        table.setSelectionForeground(INK);
        table.getAccessibleContext().setAccessibleName("软件列表");
        // Keep publisher and version in the model, with one two-line cell per product.
        while (table.getColumnCount() > 1) table.removeColumn(table.getColumnModel().getColumn(1));
        table.setDefaultRenderer(Object.class, new SoftwareRow());
        JPanel items = new JPanel(new BorderLayout());
        items.setBackground(PAPER);
        items.setBorder(BorderFactory.createEmptyBorder(68, 9, 8, 5));
        items.add(table);
        JScrollPane scroll = new JScrollPane(items);
        scroll.setBorder(null);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(31);
        scroll.getViewport().setBackground(PAPER);
        scroll.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);

        search.setName("search");
        search.registerKeyboardAction(e -> search.requestFocusInWindow(),
                KeyStroke.getKeyStroke("alt S"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        search.getAccessibleContext().setAccessibleName("搜索软件");
        search.putClientProperty("JTextField.placeholderText", "搜索软件、发布者或别名");
        search.putClientProperty("JTextField.showClearButton", true);
        search.setToolTipText("搜索名称、ID、发布者或别名  Alt+S");
        search.registerKeyboardAction(e -> {
            if (table.getRowCount() > 0) table.requestFocusInWindow();
        }, KeyStroke.getKeyStroke("DOWN"), JComponent.WHEN_FOCUSED);
        search.setOpaque(false);
        search.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
        JLabel icon = new JLabel(new Symbol("search", 18));
        icon.setForeground(MUTED);
        icon.setLabelFor(search);
        icon.setDisplayedMnemonic('S');
        LiquidGlass lens = new LiquidGlass(scroll, glassEnabled());
        lens.add(icon, BorderLayout.WEST);
        lens.add(search);
        scroll.getViewport().addChangeListener(e -> lens.invalidateSample());
        table.getSelectionModel().addListSelectionListener(e -> {
            lens.invalidateSample();
            int row = table.getSelectedRow();
            if (row >= 0 && !e.getValueIsAdjusting()) {
                Rectangle cell = table.getCellRect(row, 0, true);
                cell.y -= 68;
                cell.height += 68;
                table.scrollRectToVisible(cell);
            }
        });
        JLayeredPane layers = new JLayeredPane() {
            @Override public void doLayout() {
                scroll.setBounds(0, 0, getWidth(), getHeight());
                lens.setBounds(5, 4, getWidth()-10, 60);
            }
        };
        layers.add(scroll, JLayeredPane.DEFAULT_LAYER);
        layers.add(lens, JLayeredPane.PALETTE_LAYER);
        library.add(layers);
        resultCount.setForeground(MUTED);
        resultCount.setFont(resultCount.getFont().deriveFont(12f));
        resultCount.setBorder(BorderFactory.createEmptyBorder(9, 20, 12, 12));
        library.add(resultCount, BorderLayout.SOUTH);
        return library;
    }

    private final class SoftwareRow extends JPanel implements javax.swing.table.TableCellRenderer {
        private final JLabel name = new JLabel();
        private final JLabel maker = new JLabel();
        private final JLabel mark = new JLabel();
        private boolean active;

        SoftwareRow() {
            super(new BorderLayout(12, 0));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 9));
            JPanel text = panel(new GridLayout(2, 1, 0, 2));
            name.setFont(name.getFont().deriveFont(Font.BOLD, 14f));
            maker.setFont(maker.getFont().deriveFont(12f));
            maker.setForeground(MUTED);
            text.add(name);
            text.add(maker);
            add(mark, BorderLayout.WEST);
            add(text);
        }
        @Override public Component getTableCellRendererComponent(JTable owner, Object value, boolean selected,
                                                                  boolean focus, int row, int column) {
            var s = visible.get(row);
            name.setText(s.name());
            maker.setText(s.publisher());
            active = selected;
            mark.setIcon(new Symbol(s.id(), 34));
            setToolTipText(s.name() + "  ·  " + s.version() + "  ·  " + s.publisher());
            return this;
        }
        @Override protected void paintComponent(Graphics graphics) {
            if (active) {
                Graphics2D g = (Graphics2D)graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(table.getSelectionBackground());
                g.fillRoundRect(0, 2, getWidth(), getHeight()-4, 20, 20);
                g.dispose();
            }
        }
    }

    private JPanel buildInspector() {
        JPanel page = panel(new BorderLayout());
        page.setBorder(BorderFactory.createEmptyBorder(24, 28, 12, 28));
        JPanel upper = panel(new BorderLayout(0, 20));
        selectedName.setFont(selectedName.getFont().deriveFont(Font.BOLD, 23f));
        publisher.setForeground(MUTED);
        version.setForeground(MUTED);
        JPanel identity = panel(new BorderLayout(16, 0));
        JPanel title = panel(new BorderLayout(0, 4));
        title.add(selectedName, BorderLayout.CENTER);
        title.add(publisher, BorderLayout.SOUTH);
        identity.add(symbol, BorderLayout.WEST);
        identity.add(title);
        identity.add(version, BorderLayout.EAST);
        upper.add(identity, BorderLayout.NORTH);
        JPanel links = panel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        for (JButton link : List.of(website, downloadPage, instructions)) {
            link.putClientProperty("JButton.buttonType", "toolBarButton");
            link.setIcon(new Symbol("external", 15));
            link.setForeground(MUTED);
            links.add(link);
        }
        upper.add(links);

        choices.setName("installer-choice");
        architecture.setName("architecture");
        architecture.setToolTipText("x64：Intel/AMD 64 位电脑；ARM64：ARM 电脑；x86：32 位安装器");
        choices.setToolTipText("最终安装范围由厂商安装器决定");
        choices.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focused) {
                return super.getListCellRendererComponent(list,
                        value == null ? "选择安装范围和类型" : value, index, selected, focused);
            }
        });
        JPanel options = panel(new BorderLayout(14, 0));

        options.add(option("系统架构", architecture, 116), BorderLayout.WEST);
        options.add(option("安装包", choices, 220));
        upper.add(options, BorderLayout.SOUTH);
        upper.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0,0,1,0,new Color(0xE9E9ED)),
                BorderFactory.createEmptyBorder(0,0,18,0)));
        page.add(upper, BorderLayout.NORTH);

        JPanel verification = panel(new BorderLayout(0, 12));
        verification.setBorder(BorderFactory.createEmptyBorder(24, 0, 8, 0));
        JPanel line = panel(new BorderLayout());
        JLabel heading = new JLabel("来源与验证", new Symbol("shield", 19), SwingConstants.LEFT);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 15f));
        expand.setName("source-details");
        expand.setText("查看详情");
        expand.getAccessibleContext().setAccessibleName("来源与校验详情");
        expand.putClientProperty("JButton.buttonType", "toolBarButton");
        expand.setIcon(new Symbol("more", 15));
        expand.setHorizontalTextPosition(SwingConstants.LEFT);
        line.add(heading);
        line.add(expand, BorderLayout.EAST);
        verification.add(line, BorderLayout.NORTH);
        details.setName("verification");
        details.setForeground(MUTED);
        verification.add(readout(details));
        page.add(verification);
        evidence.setName("evidence");
        evidence.getAccessibleContext().setAccessibleName("来源与校验详情");
        JDialog sourceDialog = new JDialog(this, "来源与校验详情", false);
        sourceDialog.setSize(720, 440);
        sourceDialog.setMinimumSize(new Dimension(500, 280));
        JPanel technical = new JPanel(new BorderLayout(0, 16));
        technical.setBackground(Color.WHITE);
        technical.add(readout(evidence));
        evidence.setWrapStyleWord(false);
        technical.add(manifest, BorderLayout.SOUTH);
        technical.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        sourceDialog.setContentPane(technical);
        expand.addActionListener(e -> {
            sourceDialog.setLocationRelativeTo(this);
            sourceDialog.setVisible(true);
        });
        page.add(buildFooter(), BorderLayout.SOUTH);
        return page;
    }

    private static JPanel option(String text, JComboBox<?> box, int width) {
        JPanel group = panel(new BorderLayout(0, 8));
        JLabel label = new JLabel(text);
        label.setLabelFor(box);
        label.setForeground(MUTED);
        label.setFont(label.getFont().deriveFont(13f));
        box.setPreferredSize(new Dimension(width, 38));
        group.add(label, BorderLayout.NORTH);
        group.add(box);
        return group;
    }

    private static JScrollPane readout(JTextArea area) {
        area.setEditable(false);
        area.setBackground(Color.WHITE);
        area.setDisabledTextColor(MUTED);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(UIManager.getFont("Label.font"));
        area.setBorder(null);
        JScrollPane pane = new JScrollPane(area);
        pane.setBorder(null);
        return pane;
    }

    private final JPanel task = panel(new CardLayout());
    private final JLabel transferred = new JLabel();

    private JPanel buildFooter() {
        download.setName("download");
        cancel.setName("cancel");
        install.setName("install");
        download.setMnemonic('D');
        cancel.setMnemonic('C');
        install.setMnemonic('I');
        download.setIcon(new Symbol("download", 18));
        install.setIcon(new Symbol("open", 17));
        JPanel footer = panel(new BorderLayout(0, 6));
        status.setFont(status.getFont().deriveFont(13f));
        status.addPropertyChangeListener("text", e -> status.setToolTipText(status.getText()));
        status.setForeground(MUTED);
        progress.setPreferredSize(new Dimension(100, 5));
        progress.setBackground(new Color(0xEBEBEF));
        progress.setForeground(new Color(0x007AFF));
        progress.addPropertyChangeListener("string", e -> transferred.setText(progress.getString()));
        transferred.setFont(status.getFont());
        transferred.setForeground(MUTED);
        JPanel feedback = panel(new BorderLayout(8, 7));
        feedback.add(status);
        feedback.add(transferred, BorderLayout.EAST);
        feedback.add(progress, BorderLayout.SOUTH);
        footer.add(feedback, BorderLayout.NORTH);
        LiquidGlass dock = new LiquidGlass(null, glassEnabled());
        for (JButton button : List.of(download, cancel, install)) {
            button.setPreferredSize(new Dimension(144, 38));
            button.putClientProperty("JButton.buttonType", "toolBarButton");
            button.setContentAreaFilled(!glassEnabled());
            dock.animate(button);
        }
        JLabel caption = new JLabel("SHA-256 与数字签名校验", new Symbol("shield", 17), JLabel.LEFT);
        caption.setForeground(MUTED);
        caption.setFont(status.getFont());
        task.add(caption, "idle");
        task.add(cancel, "busy");
        task.add(install, "verified");
        task.setPreferredSize(new Dimension(219, 38));
        dock.add(task, BorderLayout.WEST);
        dock.add(download, BorderLayout.EAST);
        footer.add(dock);
        return footer;
    }


    private void bindActions() {
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filter(); }
            public void removeUpdate(DocumentEvent e) { filter(); }
            public void changedUpdate(DocumentEvent e) { filter(); }
        });
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) selectSoftware();
        });
        architecture.addActionListener(e -> selectSoftware());
        choices.addActionListener(e -> {
            clearDownload();
            showSelection();
            updateButtons();
        });
        website.addActionListener(e -> browse(selected().website()));
        downloadPage.addActionListener(e -> browse(selected().downloadPage()));
        instructions.addActionListener(e -> browse(selected().instructions()));
        manifest.addActionListener(e -> browse(selected().manifest()));
        download.addActionListener(e -> startDownload());
        cancel.addActionListener(e -> {
            cancelled.set(true);
            cancel.setEnabled(false);
            status.setText("正在取消，请等待当前操作结束…");
        });
        install.addActionListener(e -> startInstaller());
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                if (busy) {
                    cancelled.set(true);
                    cancel.setEnabled(false);
                    status.setText("正在结束任务，请完成后再关闭窗口");
                } else {
                    dispose();
                }
            }
        });
    }

    private Catalog.Software selected() {
        int row = table.getSelectedRow();
        return row >= 0 && row < visible.size() ? visible.get(row) : null;
    }

    private void filter() {
        String query = search.getText();
        visible = catalog.software().stream().filter(s -> s.matches(query)).toList();
        resultCount.setText(visible.size() + " 款软件");
        rows.setRowCount(0);
        for (var software : visible) {
            rows.addRow(new Object[]{software.name(), software.publisher(), software.version()});
        }
        if (!visible.isEmpty()) {
            table.setRowSelectionInterval(0, 0);
        } else {
            selectSoftware();
        }
    }

    private void clearDownload() {
        ready = null;
        if (!busy) {
            progress.setValue(0);
            progress.setString("");
        }
    }

    private void selectSoftware() {
        clearDownload();
        var model = new DefaultComboBoxModel<Catalog.Installer>();
        var software = selected();
        if (software != null) {
            model.addAll(Catalog.compatible(software, (String) architecture.getSelectedItem()));
        }
        // Swap models without ever selecting the first installer implicitly.
        choices.setModel(model);
        showSelection();
        updateButtons();
    }

    private void showSelection() {
        var software = selected();
        boolean empty = software == null;
        String title = empty ? (visible.isEmpty() ? "未找到相关软件" : "请选择软件") : software.name();
        selectedName.setText(title);
        selectedName.setToolTipText(title);
        publisher.setText(empty ? " " : software.publisher());
        publisher.setToolTipText(publisher.getText());
        version.setText(empty ? "" : software.version());
        version.setToolTipText(version.getText());
        version.setPreferredSize(new Dimension(Math.min(140,
                version.getFontMetrics(version.getFont()).stringWidth(version.getText())+4), 24));
        symbol.setIcon(new Symbol(empty ? "search" : software.id(), 56));
        if (empty) {
            details.setText(visible.isEmpty() ? "试试其他名称，或清空搜索框查看全部软件。" : "从左侧列表选择软件。");
            evidence.setText("");
            status.setText(title);
            return;
        }
        var installer = (Catalog.Installer) choices.getSelectedItem();
        boolean unavailable = choices.getItemCount() == 0;
        status.setText(unavailable ? "请切换架构或查看官方下载页" : installer == null ? "请选择安装包" : "已选择安装包，等待下载");
        details.setText("目录快照     " + catalog.generated() + "（非实时）"
                + "\n\n下载来源     " + (installer == null ? "选择安装包后显示" : URI.create(installer.url()).getHost())
                + "\n\n" + (unavailable ? "当前架构暂无可用安装包。" : "尚未下载，未进行文件验证。"));
        evidence.setText("身份映射审核：" + software.reviewed()
                + "\n官网：" + software.website() + "\n\n清单：Microsoft/winget-pkgs\n" + catalog.upstreamCommit()
                + "\n参考哈希来自 WinGet 社区清单，不是厂商安全认证。"
                + (installer == null ? "" : "\n\n下载地址\n" + installer.url() + "\n\n参考 SHA-256\n" + installer.sha256()
                + "\n\n参考值来源\n" + installer.hashSource()));
        evidence.setCaretPosition(0);
        details.setCaretPosition(0);
    }

    private void updateButtons() {
        var software = selected();
        boolean hasSelection = software != null;
        expand.setEnabled(hasSelection);
        website.setEnabled(hasSelection && !busy);
        downloadPage.setEnabled(hasSelection && !busy);
        manifest.setEnabled(hasSelection && !busy);
        instructions.setEnabled(hasSelection && !busy && !software.instructions().isBlank());
        instructions.setToolTipText(hasSelection && software.instructions().isBlank()
                ? "尚未确认独立安装说明，请参考官方下载页" : "打开厂商说明");
        download.setEnabled(!busy && choices.getSelectedItem() != null);
        cancel.setEnabled(busy && !cancelled.get());
        install.setEnabled(!busy && ready != null
                && WindowsVerifier.mayLaunch(true, ready.installer.sha256(), ready.file.sha256(), ready.signature));
        boolean primaryInstall = install.isEnabled();
        ((CardLayout) task.getLayout()).show(task, busy ? "busy" : primaryInstall ? "verified" : "idle");
        progress.setVisible(busy || ready != null);
        transferred.setVisible(progress.isVisible());
        status.setForeground(primaryInstall ? new Color(0x19653E)
                : ready != null && !busy ? new Color(0xA03222) : MUTED);
        for (JButton action : List.of(download, install)) {
            boolean primary = glassEnabled() && action.isEnabled() && (action == install) == primaryInstall;
            action.putClientProperty("primary", primary);
            action.setForeground(primary ? Color.WHITE : UIManager.getColor("Button.foreground"));
        }
        search.setEnabled(!busy);
        table.setEnabled(!busy);
        architecture.setEnabled(!busy && hasSelection);
        choices.setEnabled(!busy && choices.getItemCount() > 0);
    }

    private void browse(String url) {
        new SwingWorker<Void, Void>() {
            protected Void doInBackground() throws Exception {
                URI uri = URI.create(url);
                DownloadUtil.requireHttps(uri);
                Desktop.getDesktop().browse(uri);
                return null;
            }
            protected void done() {
                try {
                    get();
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(MainApp.this, "无法打开默认浏览器，请复制：\n" + url);
                }
            }
        }.execute();
    }

    private void startDownload() {
        var software = selected();
        var installer = (Catalog.Installer) choices.getSelectedItem();
        if (busy || software == null || installer == null) return;
        // Modal dialogs run a nested EDT event loop. Lock before entering it.
        busy = true;
        cancelled = new AtomicBoolean();
        updateButtons();
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择安装包保存目录");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            busy = false;
            updateButtons();
            return;
        }
        Path directory = chooser.getSelectedFile().toPath();
        clearDownload();
        showSelection();
        progress.setValue(0);
        progress.setIndeterminate(true);
        details.setText("下载来源    " + URI.create(installer.url()).getHost()
                + "\n\n下载完成后先核对 SHA-256，再检查数字签名和发布者。");
        status.setText("正在连接下载来源…");
        updateButtons();
        new SwingWorker<DownloadUtil.Downloaded, DownloadUtil.Progress>() {
            private WindowsVerifier.Signature checked;
            private volatile boolean verifying;
            protected DownloadUtil.Downloaded doInBackground() throws Exception {
                long[] last = {0};
                var result = DownloadUtil.download(software, installer, directory, cancelled::get, p -> {
                    if (System.nanoTime() - last[0] > 100_000_000L) {
                        publish(p);
                        last[0] = System.nanoTime();
                    }
                });
                if (cancelled.get()) throw new java.io.InterruptedIOException("已取消，已完成文件保留但不会允许安装");
                verifying = true;
                long bytes = Files.size(result.file());
                publish(new DownloadUtil.Progress(bytes, bytes));
                SwingUtilities.invokeLater(() -> {
                    if (!cancelled.get()) status.setText("正在验证 · 哈希匹配，检查附件与数字签名…");
                });
                checked = WindowsVerifier.inspect(result.file(), URI.create(installer.url()), software.signerNames(), cancelled::get);
                if (cancelled.get()) throw new java.io.InterruptedIOException("已取消验证");
                return result;
            }
            protected void process(List<DownloadUtil.Progress> chunks) {
                var p = chunks.get(chunks.size() - 1);
                if (!busy) return;
                if (!verifying && !cancelled.get()) status.setText("正在下载…");
                progress.setIndeterminate(p.total() <= 0);
                if (p.total() > 0) progress.setValue((int) Math.min(100, p.bytes() * 100 / p.total()));
                progress.setString(size(p.bytes()) + (p.total() > 0 ? " / " + size(p.total()) : " / 大小未知"));
            }
            protected void done() {
                busy = false;
                progress.setIndeterminate(false);
                try {
                    var downloaded = get();
                    ready = new Ready(downloaded, checked, software, installer);
                    progress.setValue(100);
                    details.setText("SHA-256：匹配\n数字签名：" + signatureText(checked)
                            + "\n发布者：" + checked.publisher()
                            + (checked.status() == WindowsVerifier.Status.UNSIGNED ? "\n文件未签名，无法通过证书确认发布者；启动前需单独确认风险。" : "")
                            + "\n哈希和签名不保证安装包没有恶意代码。");
                    details.setCaretPosition(0);
                    evidence.append("\n\n下载文件\n" + downloaded.file() + "\n\n实际 SHA-256\n" + downloaded.sha256()
                            + "\n\n数字签名：" + signatureText(checked)
                            + "\n实际发布者：" + checked.publisher() + "\n" + checked.detail()
                            + "\nInternet 来源标记在下载前写入；附件与签名检查结果见上。哈希和签名不保证没有恶意代码。");
                    status.setText(WindowsVerifier.mayLaunch(true, installer.sha256(), downloaded.sha256(), checked)
                            ? "下载完成，请查看验证结果后决定是否启动" : "验证失败或无法确认，已禁止启动安装器");
                } catch (Exception e) {
                    clearDownload();
                    details.append("\n\n下载或验证未完成：" + cause(e));
                    details.setCaretPosition(details.getDocument().getLength());
                    status.setText(cancelled.get() ? "已取消，可重新下载" : "下载或验证失败，可查看原因后重试");
                }
                updateButtons();
            }
        }.execute();
    }

    private void startInstaller() {
        if (busy || ready == null) return;
        var captured = ready;
        busy = true;
        cancelled = new AtomicBoolean();
        updateButtons();
        String prompt = "将启动厂商安装器，不代表安装成功。安装器可能包含推广选项，并可能由 Windows 请求 UAC。\n\n"
                + (captured.signature.status() == WindowsVerifier.Status.UNSIGNED ? "此文件未签名，无法通过证书确认发布者。虽与社区清单哈希一致，仍需单独承担此项不确定性。\n" : "")
                + "是否继续？";
        if (JOptionPane.showConfirmDialog(this, prompt, "确认启动安装器", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            busy = false;
            updateButtons();
            return;
        }
        status.setText("启动前重新检查文件和签名…");
        new SwingWorker<Void, Void>() {
            protected Void doInBackground() throws Exception {
                WindowsVerifier.checkBeforeLaunch(captured.file.file(), captured.software, captured.installer,
                        captured.signature.status() == WindowsVerifier.Status.UNSIGNED, cancelled::get);
                Desktop.getDesktop().open(captured.file.file().toFile());
                return null;
            }
            protected void done() {
                busy = false;
                try {
                    get();
                    clearDownload();
                    status.setText("已请求 Windows 启动厂商安装器；安装结果由安装器决定");
                } catch (Exception e) {
                    clearDownload();
                    status.setText("未启动：" + cause(e));
                }
                updateButtons();
            }
        }.execute();
    }

    static String signatureText(WindowsVerifier.Signature signature) {
        return switch (signature.status()) {
            case VALID -> "签名有效且发布者匹配";
            case UNSIGNED -> "未签名";
            case INVALID -> "签名无效或证书撤销";
            case PUBLISHER_MISMATCH -> "发布者不符";
            case UNKNOWN -> "无法完成验证";
        };
    }

    private static String cause(Exception e) {
        Throwable t = e;
        while ((t instanceof java.util.concurrent.ExecutionException || t instanceof java.util.concurrent.CompletionException)
                && t.getCause() != null) {
            t = t.getCause();
        }
        return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
    }

    private static String size(long bytes) {
        return String.format(Locale.ROOT, "%.1f MiB", bytes / 1048576.0);
    }

    static void configureAppearance() throws Exception {
        if (glassEnabled()) {
            com.formdev.flatlaf.FlatLightLaf.setup();
            UIManager.put("defaultFont", new javax.swing.plaf.FontUIResource("Microsoft YaHei UI", Font.PLAIN, 14));
            UIManager.put("Component.arc", 14);
            UIManager.put("Button.arc", 16);
            UIManager.put("Component.focusWidth", 1);
            UIManager.put("Component.focusColor", new Color(0x007AFF));
            UIManager.put("ScrollBar.width", 9);
            UIManager.put("ScrollBar.thumbArc", 9);
            UIManager.put("PopupMenu.borderCornerRadius", 12);
            UIManager.put("TitlePane.background", Color.WHITE);
            UIManager.put("TitlePane.showIcon", false);
            UIManager.put("Label.foreground", INK);
            UIManager.put("ProgressBar.arc", 12);
            return;
        }
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        var font = new javax.swing.plaf.FontUIResource("Microsoft YaHei UI", Font.PLAIN, 14);
        for (String key : List.of("Label.font", "Table.font", "TableHeader.font", "TextField.font", "TextArea.font",
                "ComboBox.font", "Button.font", "List.font", "OptionPane.messageFont", "OptionPane.buttonFont")) {
            UIManager.put(key, font);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                configureAppearance();
                new MainApp(Catalog.load()).setVisible(true);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, "无法启动 Clean-Download：" + e.getMessage());
            }
        });
    }
}
