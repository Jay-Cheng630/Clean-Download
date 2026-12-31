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
        JPanel top = buildSearch();
        JPanel workspace = buildWorkspace();
        JPanel footer = buildFooter();
        JPanel content = glassEnabled()
                ? new LiquidGlass(top, workspace, footer)
                : new JPanel(new BorderLayout(0, 16));
        content.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        setContentPane(content);
        content.add(top, BorderLayout.NORTH);
        content.add(workspace, BorderLayout.CENTER);
        content.add(footer, BorderLayout.SOUTH);
        bindActions();
        filter();
    }
    private static boolean glassEnabled() {
        return !Boolean.getBoolean("cleanhub.nativeUI")
                && !Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("win.highContrast.on"));
    }

    private JPanel buildSearch() {
        search.setName("search");
        search.setToolTipText("中文、英文名称或别名（Alt+S）");
        JLabel label = new JLabel("搜索软件");
        label.setLabelFor(search);
        label.setDisplayedMnemonic('S');
        JPanel field = new JPanel(new BorderLayout(12, 0));
        field.add(label, BorderLayout.WEST);
        field.add(search, BorderLayout.CENTER);
        field.add(resultCount, BorderLayout.EAST);
        field.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        JLabel name = new JLabel("Clean-Download");
        name.setFont(name.getFont().deriveFont(Font.BOLD, 18f));
        name.setForeground(new Color(0x176B68));
        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.add(name, BorderLayout.NORTH);
        top.add(field, BorderLayout.CENTER);
        return top;
    }
    private JPanel buildWorkspace() {
        table.setName("software-list");
        table.setRowHeight(Math.max(34, table.getFontMetrics(table.getFont()).getHeight() + 12));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.setFillsViewportHeight(true);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.getColumnModel().getColumn(0).setPreferredWidth(380);
        table.getColumnModel().getColumn(1).setPreferredWidth(280);
        table.getColumnModel().getColumn(2).setPreferredWidth(160);
        table.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable owner, Object value,
                    boolean selected, boolean focused, int row, int column) {
                super.getTableCellRendererComponent(owner, value, selected, focused, row, column);
                setBorder(BorderFactory.createCompoundBorder(getBorder(), BorderFactory.createEmptyBorder(0, 8, 0, 8)));
                setToolTipText(Objects.toString(value, ""));
                setOpaque(selected || owner.isOpaque());
                return this;
            }
        });
        JPanel workspace = new JPanel(new BorderLayout(0, 8));
        workspace.add(new JScrollPane(table), BorderLayout.CENTER);
        workspace.add(buildSelection(), BorderLayout.SOUTH);
        return workspace;
    }

    private JPanel buildSelection() {
        choices.setName("installer-choice");
        architecture.setName("architecture");
        download.setName("download");
        cancel.setName("cancel");
        install.setName("install");
        expand.setName("source-details");
        download.setMnemonic('D');
        cancel.setMnemonic('C');
        install.setMnemonic('I');
        selectedName.setFont(selectedName.getFont().deriveFont(Font.BOLD, 16f));
        selectedName.setBorder(BorderFactory.createEmptyBorder(8, 0, 4, 0));
        JPanel links = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        links.add(website);
        links.add(downloadPage);
        links.add(instructions);
        links.add(expand);
        JPanel heading = new JPanel(new BorderLayout(0, 8));
        heading.add(selectedName, BorderLayout.NORTH);
        heading.add(links, BorderLayout.CENTER);
        architecture.setToolTipText("x64：Intel/AMD 64 位电脑；ARM64：ARM 电脑；x86：32 位安装器");
        choices.setToolTipText("选择安装范围和类型；最终安装范围由厂商安装器决定");
        choices.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focused) {
                return super.getListCellRendererComponent(list,
                        value == null ? "选择安装包…" : value, index, selected, focused);
            }
        });
        JPanel options = new JPanel(new BorderLayout(12, 0));
        JPanel system = new JPanel(new BorderLayout(8, 0));
        JLabel architectureLabel = new JLabel("架构");
        architectureLabel.setLabelFor(architecture);
        system.add(architectureLabel, BorderLayout.WEST);
        system.add(architecture, BorderLayout.CENTER);
        options.add(system, BorderLayout.WEST);
        options.add(choices, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.add(download);
        actions.add(cancel);
        options.add(actions, BorderLayout.EAST);
        heading.add(options, BorderLayout.SOUTH);
        for (JComponent control : List.of(search, architecture, choices, download, cancel, install)) {
            control.setPreferredSize(new Dimension(control.getPreferredSize().width, 32));
        }
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setFont(UIManager.getFont("Label.font"));
        details.setName("verification");
        details.setRows(5);
        details.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        evidence.setEditable(false);
        evidence.setLineWrap(true);
        evidence.setWrapStyleWord(true);
        evidence.setFont(details.getFont());
        evidence.setName("evidence");
        JDialog sourceDialog = new JDialog(this, "来源与校验详情", false);
        sourceDialog.setSize(760, 420);
        sourceDialog.setMinimumSize(new Dimension(540, 280));
        JPanel technical = new JPanel(new BorderLayout(8, 8));
        technical.add(new JScrollPane(evidence), BorderLayout.CENTER);
        technical.add(manifest, BorderLayout.SOUTH);
        technical.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        sourceDialog.setContentPane(technical);
        expand.addActionListener(e -> {
            sourceDialog.setLocationRelativeTo(this);
            sourceDialog.setVisible(true);
        });
        JPanel info = new JPanel(new BorderLayout(0, 12));
        info.add(heading, BorderLayout.NORTH);
        info.add(new JScrollPane(details), BorderLayout.CENTER);
        return info;
    }
    private JPanel buildFooter() {
        progress.setStringPainted(true);
        JPanel feedback = new JPanel(new BorderLayout(0, 6));
        feedback.add(progress, BorderLayout.NORTH);
        feedback.add(status, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout(16, 0));
        footer.add(feedback, BorderLayout.CENTER);
        footer.add(install, BorderLayout.EAST);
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
        visible = catalog.software().stream().filter(s -> s.matches(search.getText())).toList();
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
            status.setText("等待下载 · 请选择安装包");
        }
    }

    private void selectSoftware() {
        clearDownload();
        choices.removeAllItems();
        var software = selected();
        if (software != null) {
            for (var installer : Catalog.compatible(software, (String) architecture.getSelectedItem())) {
                choices.addItem(installer);
            }
            // Scope and package type must be chosen explicitly, including after an architecture change.
            choices.setSelectedIndex(-1);
        }
        showSelection();
        updateButtons();
    }

    private void showSelection() {
        var software = selected();
        selectedName.setText(software == null ? "未找到相关软件" : software.name() + "  ·  " + software.version());
        selectedName.setToolTipText(selectedName.getText());
        if (software == null) {
            details.setText("未找到相关软件");
            evidence.setText("");
            return;
        }
        var installer = (Catalog.Installer) choices.getSelectedItem();
        details.setText("目录快照：" + catalog.generated() + "（非实时）"
                + "\n下载来源：" + (installer == null ? "选择安装包后显示" : URI.create(installer.url()).getHost())
                + "\n" + (choices.getItemCount() == 0 ? "当前架构暂无可用安装包，请打开官方下载页。" : "尚未下载，未进行文件验证。"));
        evidence.setText("身份映射审核：" + software.reviewed()
                + "\n官网：" + software.website() + "\n清单：Microsoft/winget-pkgs · " + catalog.upstreamCommit()
                + "\n参考哈希来自 WinGet 社区清单，不是厂商安全认证。"
                + (installer == null ? "" : "\n下载地址：" + installer.url() + "\n参考 SHA-256：" + installer.sha256()
                + "\n参考值来源：" + installer.hashSource()));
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
        search.setEnabled(!busy);
        table.setEnabled(!busy);
        architecture.setEnabled(!busy);
        choices.setEnabled(!busy);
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
                if (busy && !verifying && !cancelled.get()) status.setText("正在下载…");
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
                    evidence.append("\n\n下载文件：" + downloaded.file() + "\n实际 SHA-256：" + downloaded.sha256()
                            + "\n参考值来源：" + installer.hashSource() + "\n数字签名：" + signatureText(checked)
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
