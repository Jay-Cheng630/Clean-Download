package com.cleanhub;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.net.URI;
import java.nio.file.*;
import java.util.List;
import java.util.*;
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
    private final JButton website = new JButton("官网"), downloadPage = new JButton("官方下载页"), instructions = new JButton("安装说明"), manifest = new JButton("清单来源");
    private final JButton download = new JButton("下载安装包"), cancel = new JButton("取消"), install = new JButton("启动安装器…");
    private final JProgressBar progress = new JProgressBar(0, 100);
    private final JLabel status = new JLabel("就绪 · 安装包并非绝对安全，请查看验证结果");
    private List<Catalog.Software> visible = List.of();
    private boolean busy;
    private AtomicBoolean cancelled = new AtomicBoolean();
    private DownloadUtil.Downloaded downloaded;
    private WindowsVerifier.Signature signature;
    private Catalog.Software completedSoftware;
    private Catalog.Installer completedInstaller;

    public MainApp(Catalog catalog) {
        super("Clean-Download · 软件搜索与下载");
        this.catalog = catalog;
        search.setName("search"); table.setName("software-list"); choices.setName("installer-choice");
        download.setName("download"); install.setName("install");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(780, 580)); setSize(1000, 720); setLocationRelativeTo(null);
        JPanel content = new JPanel(new BorderLayout(12, 12)); content.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16)); setContentPane(content);
        JPanel top = new JPanel(new BorderLayout(8, 8));
        top.add(new JLabel("搜索软件"), BorderLayout.WEST); search.setToolTipText("支持中文、英文名称和常见别名"); top.add(search);
        content.add(top, BorderLayout.NORTH);
        table.setRowHeight(Math.max(30, table.getFontMetrics(table.getFont()).getHeight() + 10));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); table.getTableHeader().setReorderingAllowed(false);
        table.setFillsViewportHeight(true);
        details.setEditable(false); details.setLineWrap(true); details.setWrapStyleWord(true); details.setFont(UIManager.getFont("Label.font"));
        JPanel info = new JPanel(new BorderLayout(8, 8));
        JPanel links = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); links.add(website); links.add(downloadPage); links.add(instructions); links.add(manifest);
        info.add(links, BorderLayout.NORTH); info.add(new JScrollPane(details));
        JPanel select = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        select.add(new JLabel("架构")); select.add(architecture); select.add(new JLabel("范围 / 类型")); select.add(choices); info.add(select, BorderLayout.SOUTH);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(table), info); split.setResizeWeight(.48); content.add(split);
        JPanel footer = new JPanel(new BorderLayout(8, 8));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); actions.add(download); actions.add(cancel); actions.add(install);
        footer.add(actions, BorderLayout.NORTH); progress.setStringPainted(true); footer.add(progress); footer.add(status, BorderLayout.SOUTH); content.add(footer, BorderLayout.SOUTH);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filter(); } public void removeUpdate(DocumentEvent e) { filter(); } public void changedUpdate(DocumentEvent e) { filter(); }
        });
        table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) selectSoftware(); });
        architecture.addActionListener(e -> selectSoftware());
        choices.addActionListener(e -> { clearDownload(); showSelection(); updateButtons(); });
        website.addActionListener(e -> browse(selected().website())); downloadPage.addActionListener(e -> browse(selected().downloadPage()));
        instructions.addActionListener(e -> browse(selected().instructions()));
        manifest.addActionListener(e -> browse(selected().manifest()));
        download.addActionListener(e -> startDownload());
        cancel.addActionListener(e -> { cancelled.set(true); cancel.setEnabled(false); status.setText("正在取消，请等待当前操作结束…"); });
        install.addActionListener(e -> startInstaller());
        addWindowListener(new WindowAdapter() { @Override public void windowClosing(WindowEvent e) {
            if (busy) { cancelled.set(true); status.setText("正在结束任务，请完成后再关闭窗口"); } else dispose();
        }});
        filter();
    }
    private Catalog.Software selected() { int row = table.getSelectedRow(); return row >= 0 && row < visible.size() ? visible.get(row) : null; }
    private void filter() {
        visible = catalog.software().stream().filter(s -> s.matches(search.getText())).toList();
        rows.setRowCount(0); for (var s : visible) rows.addRow(new Object[]{s.name(), s.publisher(), s.version()});
        if (!visible.isEmpty()) table.setRowSelectionInterval(0, 0); else { details.setText("没有匹配的软件；未确认的来源不会自动收录。"); selectSoftware(); }
    }
    private void clearDownload() { downloaded = null; signature = null; completedSoftware = null; completedInstaller = null; }
    private void selectSoftware() {
        clearDownload(); choices.removeAllItems();
        var s = selected();
        if (s != null) {
            for (var i : Catalog.compatible(s, (String) architecture.getSelectedItem())) choices.addItem(i);
            // Explicit selection: never silently pick the first architecture/scope variant.
            choices.setSelectedIndex(-1);
        }
        showSelection();
        updateButtons();
    }
    private void showSelection() {
        var s = selected();
        if (s != null) {
            var choice = (Catalog.Installer) choices.getSelectedItem();
            details.setText(s.name() + " · " + s.publisher() + "\n版本：" + s.version()
                    + "\n来源：已配置官网及下载渠道身份映射（审核 " + s.reviewed() + "）"
                    + "\nWinGet 社区清单快照：" + catalog.generated() + "；不是实时最新版"
                    + "\n参考 SHA-256 来自社区清单，并非厂商安全认证。"
                    + "\n官网：" + s.website() + "\n清单：Microsoft/winget-pkgs · " + catalog.upstreamCommit().substring(0, 12)
                    + "\n请选择架构及范围。unspecified 表示上游未声明范围，不猜测为用户安装。"
                    + (choices.getItemCount() == 0 ? "\n当前架构没有可信的 EXE/MSI 安装器，请使用官方下载页。" : "")
                    + (choice == null ? "" : "\n下载渠道：" + choice.url() + "\n参考 SHA-256：" + choice.sha256()));
            details.setCaretPosition(0);
        } else details.setText("没有匹配的软件；未确认的来源不会自动收录。");
    }
    private void updateButtons() {
        boolean selected = selected() != null;
        website.setEnabled(selected && !busy); downloadPage.setEnabled(selected && !busy);
        manifest.setEnabled(selected && !busy);
        instructions.setEnabled(selected && !busy && !selected().instructions().isBlank());
        instructions.setToolTipText(selected && selected().instructions().isBlank() ? "尚未确认厂商提供独立安装说明；请参考官方下载页" : "打开厂商说明");
        download.setEnabled(!busy && choices.getSelectedItem() != null); cancel.setEnabled(busy && !cancelled.get());
        install.setEnabled(!busy && downloaded != null && signature != null
                && WindowsVerifier.mayLaunch(true, completedInstaller.sha256(), downloaded.sha256(), signature));
        search.setEnabled(!busy); table.setEnabled(!busy); architecture.setEnabled(!busy); choices.setEnabled(!busy);
    }
    private void browse(String url) {
        new SwingWorker<Void, Void>() {
            protected Void doInBackground() throws Exception { URI uri = URI.create(url); DownloadUtil.requireHttps(uri); Desktop.getDesktop().browse(uri); return null; }
            protected void done() { try { get(); } catch (Exception e) { JOptionPane.showMessageDialog(MainApp.this, "无法打开默认浏览器，请复制：\n" + url); } }
        }.execute();
    }
    private void startDownload() {
        var s = selected(); var i = (Catalog.Installer) choices.getSelectedItem(); if (busy || s == null || i == null) return;
        JFileChooser chooser = new JFileChooser(); chooser.setDialogTitle("选择安装包保存目录"); chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path directory = chooser.getSelectedFile().toPath();
        clearDownload(); busy = true; cancelled = new AtomicBoolean(); progress.setValue(0); progress.setIndeterminate(true); status.setText("连接已审核下载渠道…"); updateButtons();
        new SwingWorker<DownloadUtil.Downloaded, DownloadUtil.Progress>() {
            private WindowsVerifier.Signature checked;
            protected DownloadUtil.Downloaded doInBackground() throws Exception {
                long[] last = {0};
                var result = DownloadUtil.download(s, i, directory, cancelled::get, p -> {
                    if (System.nanoTime() - last[0] > 100_000_000L) { publish(p); last[0] = System.nanoTime(); }
                });
                if (cancelled.get()) throw new java.io.InterruptedIOException("已取消，已完成文件保留但不会允许安装");
                publish(new DownloadUtil.Progress(Files.size(result.file()), Files.size(result.file())));
                SwingUtilities.invokeLater(() -> status.setText("哈希匹配，正在进行 Windows 附件及签名检查…"));
                WindowsVerifier.markAttachment(result.file(), URI.create(i.url()));
                checked = WindowsVerifier.verify(result.file(), s.signerNames());
                if (cancelled.get()) throw new java.io.InterruptedIOException("已取消验证");
                return result;
            }
            protected void process(List<DownloadUtil.Progress> chunks) {
                var p = chunks.get(chunks.size() - 1); progress.setIndeterminate(p.total() <= 0);
                if (p.total() > 0) progress.setValue((int) Math.min(100, p.bytes() * 100 / p.total()));
                progress.setString(size(p.bytes()) + (p.total() > 0 ? " / " + size(p.total()) : " / 大小未知"));
            }
            protected void done() {
                busy = false; progress.setIndeterminate(false);
                try {
                    downloaded = get(); signature = checked; completedSoftware = s; completedInstaller = i;
                    details.append("\n\n下载文件：" + downloaded.file() + "\nSHA-256：匹配\n" + downloaded.sha256()
                            + "\n参考值来源：" + i.hashSource() + "\n数字签名：" + signatureText(checked)
                            + "\n实际发布者：" + checked.publisher() + "\n" + checked.detail()
                            + "\nWindows 附件检查及 Internet 来源标记已保留。哈希和签名不保证没有恶意代码。");
                    status.setText(WindowsVerifier.mayLaunch(true, i.sha256(), downloaded.sha256(), checked) ? "验证完成，请查看结果并自主决定是否启动安装器" : "验证未通过或状态未知：已禁止启动安装器");
                } catch (Exception e) {
                    clearDownload();
                    details.append("\n\n下载或验证未完成：" + cause(e));
                    status.setText(cancelled.get() ? "已取消；可重新下载" : "失败，可重试；详情见上方：" + cause(e));
                }
                updateButtons();
            }
        }.execute();
    }
    private void startInstaller() {
        if (busy || downloaded == null || signature == null) return;
        String prompt = "将启动厂商安装器，不代表安装成功。安装器可能包含推广选项，并可能由 Windows 请求 UAC。\n\n"
                + (signature.status() == WindowsVerifier.Status.UNSIGNED ? "此文件未签名，无法通过证书确认发布者。虽与社区清单哈希一致，仍需单独承担此项不确定性。\n" : "")
                + "是否继续？";
        if (JOptionPane.showConfirmDialog(this, prompt, "确认启动安装器", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) return;
        var result = downloaded; var s = completedSoftware; var i = completedInstaller;
        boolean unsignedConfirmed = signature.status() == WindowsVerifier.Status.UNSIGNED;
        busy = true; cancelled = new AtomicBoolean(); status.setText("启动前重新检查文件和签名…"); updateButtons();
        new SwingWorker<Void, Void>() {
            protected Void doInBackground() throws Exception {
                DownloadUtil.checkSource(URI.create(i.url()), s, false);
                String hash = DownloadUtil.getHash(result.file());
                var current = WindowsVerifier.verify(result.file(), s.signerNames());
                if (!WindowsVerifier.mayLaunch(true, i.sha256(), hash, current)
                        || (current.status() == WindowsVerifier.Status.UNSIGNED && !unsignedConfirmed)) throw new java.io.IOException("文件或验证状态发生变化，已阻止启动");
                WindowsVerifier.markAttachment(result.file(), URI.create(i.url()));
                if (cancelled.get() || !DownloadUtil.getHash(result.file()).equalsIgnoreCase(i.sha256())) throw new java.io.IOException("取消或文件已变化");
                Desktop.getDesktop().open(result.file().toFile());
                return null;
            }
            protected void done() {
                busy = false;
                try { get(); status.setText("已请求 Windows 启动厂商安装器；安装结果由安装器决定"); }
                catch (Exception e) { clearDownload(); status.setText("未启动：" + cause(e)); }
                updateButtons();
            }
        }.execute();
    }
    static String signatureText(WindowsVerifier.Signature s) {
        return switch (s.status()) { case VALID -> "签名有效且发布者匹配"; case UNSIGNED -> "未签名"; case INVALID -> "签名无效或证书撤销"; case PUBLISHER_MISMATCH -> "发布者不符"; case UNKNOWN -> "无法完成验证"; };
    }
    private static String cause(Exception e) {
        Throwable t = e;
        while ((t instanceof java.util.concurrent.ExecutionException || t instanceof java.util.concurrent.CompletionException) && t.getCause() != null) t = t.getCause();
        return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
    }
    private static String size(long bytes) { return String.format(Locale.ROOT, "%.1f MiB", bytes / 1048576.0); }
    static void configureAppearance() throws Exception {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        var font = new javax.swing.plaf.FontUIResource("Microsoft YaHei UI", Font.PLAIN, 14);
        for (String key : List.of("Label.font", "Table.font", "TableHeader.font", "TextField.font", "TextArea.font", "ComboBox.font", "Button.font", "List.font", "OptionPane.messageFont", "OptionPane.buttonFont")) UIManager.put(key, font);
    }
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                configureAppearance();
                new MainApp(Catalog.load()).setVisible(true);
            } catch (Exception e) { JOptionPane.showMessageDialog(null, "无法启动 Clean-Download：" + e.getMessage()); }
        });
    }
}
