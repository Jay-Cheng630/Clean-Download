package com.cleanhub;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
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
        if (!uri.normalize().equals(uri) || uri.getPath().contains("/../") || uri.getPath().contains("/./")
                || uri.getPath().contains("\\")) throw new IllegalArgumentException("下载路径含非法跳转");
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
                    || (bytes.length == 4 && (bytes[0] & 255) == 100 && (bytes[1] & 192) == 64))
                throw new IllegalArgumentException("下载目标不是公共网络地址");
        }
    }
    public static Downloaded download(Catalog.Software software, Catalog.Installer installer,
            Path directory, BooleanSupplier cancelled, Consumer<Progress> progress) throws Exception {
        if (installer.sha256() == null || !installer.sha256().matches("[a-fA-F0-9]{64}")) throw new IOException("缺少可信参考哈希");
        URI uri = URI.create(installer.url());
        HttpResponse<InputStream> response = null;
        for (int hop = 0; hop <= 5; hop++) {
            checkCancelled(cancelled);
            checkSource(uri, software, hop > 0);
            checkPublicAddress(uri);
            response = client().send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30))
                    .header("User-Agent", "Clean-Download/0.1").header("Accept-Encoding", "identity").GET().build(),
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
            Path result = temporary.resolveSibling(temporary.getFileName().toString().replace(".part", installer.extension()));
            stream(input, temporary, total, cancelled, progress);
            String hash = getHash(temporary);
            if (!hash.equalsIgnoreCase(installer.sha256())) throw new IOException("SHA-256 不一致：禁止启动安装器");
            Files.move(temporary, result); // No REPLACE_EXISTING; ignore all remote filenames.
            return new Downloaded(result, hash, uri);
        } finally { if (temporary != null) Files.deleteIfExists(temporary); }
    }
    static void stream(InputStream input, Path file, long total, BooleanSupplier cancelled, Consumer<Progress> progress) throws Exception {
        // HttpClient's InputStream has no read timeout: closing it unblocks stalled reads.
        ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "download-timeout"); t.setDaemon(true); return t;
        });
        AtomicLong lastRead = new AtomicLong(System.nanoTime());
        AtomicBoolean timedOut = new AtomicBoolean();
        var watcher = timer.scheduleAtFixedRate(() -> {
            if (System.nanoTime() - lastRead.get() > TimeUnit.SECONDS.toNanos(30)) timedOut.set(true);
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
    }
    private static void checkCancelled(BooleanSupplier cancelled) throws InterruptedIOException {
        if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) throw new InterruptedIOException("下载已取消");
    }
}
