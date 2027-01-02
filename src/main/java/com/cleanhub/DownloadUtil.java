package com.cleanhub;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.attribute.UserDefinedFileAttributeView;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.*;

public final class DownloadUtil {
    private DownloadUtil() { }
    private static final class Client {
        static final HttpClient INSTANCE = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }
    private static final long MAX_BYTES = 4L * 1024 * 1024 * 1024;
    static HttpClient client() { return Client.INSTANCE; }
    public record Progress(long bytes, long total) { }
    public record Downloaded(Path file, String sha256, URI finalUrl) { }
    public static String getHash(Path file) throws IOException {
        MessageDigest digest = digest();
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buffer = new byte[64 * 1024];
            for (int count; (count = in.read(buffer)) != -1;) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("已取消");
                digest.update(buffer, 0, count);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }
    private static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
    public static void requireHttps(URI uri) {
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getRawUserInfo() != null || uri.getFragment() != null
                || (uri.getPort() != -1 && uri.getPort() != 443)) throw new IllegalArgumentException("仅允许标准 HTTPS 地址");
    }
    public static void checkSource(URI uri, Catalog.Software software, boolean redirect) {
        requireHttps(uri);
        String raw = uri.getRawPath().toLowerCase(Locale.ROOT);
        // Reject encoded separators and nested escapes before comparing repository/path prefixes.
        if (!uri.normalize().equals(uri) || raw.matches(".*%(25|2f|5c).*" )
                || Arrays.stream(uri.getPath().split("/", -1)).anyMatch(p -> p.equals(".") || p.equals(".."))
                || uri.getPath().contains("\\")) throw new IllegalArgumentException("下载路径含非法跳转");
        if (software.manifestOnly()) {
            boolean allowed = redirect
                    ? "release-assets.githubusercontent.com".equalsIgnoreCase(uri.getHost())
                        && raw.matches("/github-production-release-asset/[0-9]+/[a-f0-9-]+")
                    : software.installers().stream().anyMatch(i -> i.url().equals(uri.toASCIIString()));
            if (!allowed) throw new IllegalArgumentException("清单下载地址或跳转目标未获允许");
            return;
        }
        boolean approved = software.downloadPrefixes().stream().anyMatch(prefix -> {
            URI base = URI.create(prefix);
            requireHttps(base);
            return base.getHost().equalsIgnoreCase(uri.getHost()) && uri.getRawPath().startsWith(base.getRawPath());
        });
        if (!approved && !(redirect && software.redirectHosts().stream().anyMatch(uri.getHost()::equalsIgnoreCase)))
            throw new IllegalArgumentException("下载地址不属于已审核渠道: " + uri.getHost());
    }
    public static void checkPublicAddress(URI uri) throws UnknownHostException {
        for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
            byte[] bytes = address.getAddress();
            if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                    || address.isSiteLocalAddress() || address.isMulticastAddress()
                    || (bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc)
                    || (bytes.length == 4 && ((bytes[0] & 255) == 0 || (bytes[0] & 255) >= 240))
                    || (bytes.length == 4 && (bytes[0] & 255) == 100 && (bytes[1] & 192) == 64))
                throw new IllegalArgumentException("下载目标不是公共网络地址");
        }
    }
    public static Downloaded download(Catalog.Software software, Catalog.Installer installer,
            Path directory, BooleanSupplier cancelled, Consumer<Progress> progress) throws Exception {
        if (installer.sha256() == null || !installer.sha256().matches("[a-fA-F0-9]{64}")) throw new IOException("缺少可信参考哈希");
        if (software.manifestOnly() && !software.installers().contains(installer))
            throw new IOException("安装包与目录不符");
        for (int attempt = 0;; attempt++) {
            try { return transfer(software, installer, directory, cancelled, progress); }
            catch (java.net.http.HttpTimeoutException | java.net.SocketException | javax.net.ssl.SSLHandshakeException e) {
                if (attempt != 0 || e instanceof javax.net.ssl.SSLHandshakeException
                        && !"Remote host terminated the handshake".equals(e.getMessage())) throw e;
                for (int step=0;step<8;step++) {
                    checkCancelled(cancelled);
                    Thread.sleep(100);
                }
            }
        }
    }

    private static Downloaded transfer(Catalog.Software software, Catalog.Installer installer,
            Path directory, BooleanSupplier cancelled, Consumer<Progress> progress) throws Exception {
        URI uri = URI.create(installer.url());
        HttpResponse<InputStream> response = null;
        for (int hop = 0; hop <= 5; hop++) {
            checkCancelled(cancelled);
            checkSource(uri, software, hop > 0);
            checkPublicAddress(uri);
            response = client().send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30))
                    .header("User-Agent", "Clean-Download/0.3.1").header("Accept-Encoding", "identity").GET().build(),
                    HttpResponse.BodyHandlers.ofInputStream());
            int status = response.statusCode();
            if (List.of(301, 302, 303, 307, 308).contains(status)) {
                response.body().close();
                if (hop == 5) throw new IOException("重定向次数过多");
                uri = uri.resolve(response.headers().firstValue("Location").orElseThrow(() -> new IOException("重定向缺少目标")));
                continue;
            }
            if (status != 200) {
                response.body().close();
                throw new IOException("HTTP " + status + (status == 429 ? "：请求受限，请稍后重试" : "：服务器未提供安装包"));
            }
            break;
        }
        if (response == null) throw new IOException("未收到响应");
        Path temporary = null;
        try (InputStream input = response.body()) {
            long total = response.headers().firstValueAsLong("Content-Length").orElse(-1);
            if (total > MAX_BYTES) throw new IOException("安装包超过 4 GiB 限制");
            Files.createDirectories(directory);
            if (total > 0 && Files.getFileStore(directory).getUsableSpace() < total + 16 * 1024 * 1024) throw new IOException("目标磁盘空间不足");
            temporary = Files.createTempFile(directory, "clean-download-", ".part");
            // Mark the empty file before writing bytes; renaming on the same volume retains the ADS.
            markOrigin(temporary, uri);
            Path result = temporary.resolveSibling(temporary.getFileName().toString().replace(".part", installer.extension()));
            String hash = stream(input, temporary, total, cancelled, progress);
            if (!hash.equalsIgnoreCase(installer.sha256())) throw new IOException("SHA-256 不一致：禁止启动安装器");
            checkCancelled(cancelled);
            Files.move(temporary, result); // No REPLACE_EXISTING; ignore all remote filenames.
            return new Downloaded(result, hash, uri);
        } finally { if (temporary != null) Files.deleteIfExists(temporary); }
    }
    static void markOrigin(Path file, URI source) throws IOException {
        requireHttps(source);
        var view = Files.getFileAttributeView(file, UserDefinedFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
        if (view == null) throw new IOException("保存位置不支持 Internet 来源标记，请选择支持 NTFS 数据流的磁盘");
        byte[] zone = ("[ZoneTransfer]\r\nZoneId=3\r\nHostUrl=" + source.toASCIIString() + "\r\n").getBytes(StandardCharsets.UTF_8);
        view.write("Zone.Identifier", ByteBuffer.wrap(zone));
        ByteBuffer actual = ByteBuffer.allocate(view.size("Zone.Identifier"));
        view.read("Zone.Identifier", actual);
        if (!Arrays.equals(zone, actual.array())) throw new IOException("无法保留 Internet 来源标记");
    }
    static String stream(InputStream input, Path file, long total, BooleanSupplier cancelled, Consumer<Progress> progress) throws Exception {
        return stream(input, file, total, cancelled, progress, Duration.ofSeconds(30));
    }
    static String stream(InputStream input, Path file, long total, BooleanSupplier cancelled, Consumer<Progress> progress, Duration timeout) throws Exception {
        MessageDigest digest = digest();
        // HttpClient's InputStream has no read timeout: closing it unblocks stalled reads.
        ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "download-timeout"); t.setDaemon(true); return t;
        });
        AtomicLong lastRead = new AtomicLong(System.nanoTime());
        AtomicBoolean timedOut = new AtomicBoolean();
        var watcher = timer.scheduleAtFixedRate(() -> {
            if (System.nanoTime() - lastRead.get() > timeout.toNanos()) timedOut.set(true);
            if (cancelled.getAsBoolean() || timedOut.get()) {
                try { input.close(); } catch (IOException ignored) { }
            }
        }, 200, 200, TimeUnit.MILLISECONDS);
        try (OutputStream output = Files.newOutputStream(file)) {
            byte[] buffer = new byte[64 * 1024];
            long received = 0;
            for (int count; (count = input.read(buffer)) != -1;) {
                checkCancelled(cancelled);
                lastRead.set(System.nanoTime());
                received += count;
                if (received > MAX_BYTES || (total >= 0 && received > total)) throw new IOException("响应长度异常");
                output.write(buffer, 0, count);
                digest.update(buffer, 0, count);
                progress.accept(new Progress(received, total));
            }
            checkCancelled(cancelled);
            if (timedOut.get()) throw new IOException("下载超过 30 秒无进展，请检查网络或代理后重试");
            if (total >= 0 && received != total) throw new IOException("下载不完整");
        } catch (IOException e) {
            checkCancelled(cancelled);
            if (timedOut.get()) throw new IOException("下载超过 30 秒无进展，请检查网络或代理后重试", e);
            throw e;
        } finally { watcher.cancel(true); timer.shutdownNow(); }
        return HexFormat.of().formatHex(digest.digest());
    }
    private static void checkCancelled(BooleanSupplier cancelled) throws InterruptedIOException {
        if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) throw new InterruptedIOException("下载已取消");
    }
}
