package com.cleanhub;

import com.google.gson.Gson;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

public final class WindowsVerifier {
    private WindowsVerifier() { }
    public enum Status { VALID, UNSIGNED, INVALID, PUBLISHER_MISMATCH, UNKNOWN }
    public record Signature(Status status, String publisher, String detail) { }
    private record NativeResult(String status, String publisher, String detail) { }
    private static final Gson JSON = new Gson();

    static Signature classify(String state, String publisher, String detail, List<String> expected) {
        Status status;
        try { status = Status.valueOf(state); } catch (Exception e) { status = Status.UNKNOWN; }
        if (status == Status.VALID) {
            if (publisher == null || publisher.isBlank() || expected.isEmpty()) status = Status.UNKNOWN;
            else if (expected.stream().noneMatch(publisher::equals)) status = Status.PUBLISHER_MISMATCH;
        }
        return new Signature(status, publisher == null ? "" : publisher, detail == null ? "" : detail);
    }
    public static Signature verify(Path file, List<String> expected) {
        try {
            NativeResult result = call("verify", file, null);
            return classify(result.status, result.publisher, result.detail, expected);
        } catch (Exception e) { return new Signature(Status.UNKNOWN, "", "无法完成 Windows 验证：" + e.getMessage()); }
    }
    public static void markAttachment(Path file, URI source) throws Exception {
        DownloadUtil.requireHttps(source);
        NativeResult result = call("mark", file, source);
        if (!"MARKED".equals(result.status)) throw new IOException("Windows 附件安全检查未通过：" + result.detail);
    }
    public static Signature inspect(Path file, URI source, List<String> expected) {
        return inspect(file, source, expected, () -> false);
    }
    static Signature inspect(Path file, URI source, List<String> expected, BooleanSupplier cancelled) {
        try {
            DownloadUtil.requireHttps(source);
            NativeResult result = call("inspect", file, source, cancelled);
            return classify(result.status, result.publisher, result.detail, expected);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Signature(Status.UNKNOWN, "", "Windows 验证已中断");
        } catch (Exception e) { return new Signature(Status.UNKNOWN, "", "无法完成 Windows 附件及签名检查：" + e.getMessage()); }
    }
    public static boolean mayLaunch(boolean sourceApproved, String expected, String actual, Signature signature) {
        return sourceApproved && expected != null && expected.matches("[a-fA-F0-9]{64}")
                && expected.equalsIgnoreCase(actual)
                && signature != null && (signature.status == Status.VALID || signature.status == Status.UNSIGNED);
    }
    /** Production gate, deliberately separate from Desktop.open so it can be tested without execution. */
    static void checkBeforeLaunch(Path file, Catalog.Software software, Catalog.Installer installer,
                                  boolean unsignedConfirmed, BooleanSupplier cancelled) throws Exception {
        if (software.manifestOnly()) throw new IOException("社区清单下载不提供启动权限");
        DownloadUtil.checkSource(URI.create(installer.url()), software, false);
        if (cancelled.getAsBoolean() || !DownloadUtil.getHash(file).equalsIgnoreCase(installer.sha256()))
            throw new IOException("取消或文件已变化");
        Signature current = inspect(file, URI.create(installer.url()), software.signerNames(), cancelled);
        if (!mayLaunch(true, installer.sha256(), DownloadUtil.getHash(file), current)
                || (current.status == Status.UNSIGNED && !unsignedConfirmed) || cancelled.getAsBoolean())
            throw new IOException("文件或验证状态发生变化，已阻止启动：" + current.status);
    }
    private static NativeResult call(String action, Path file, URI source) throws Exception {
        return call(action, file, source, () -> false);
    }
    private static NativeResult call(String action, Path file, URI source, BooleanSupplier cancelled) throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) throw new IOException("仅支持 Windows");
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) throw new IOException("安装包不存在或是符号链接");
        String script;
        try (InputStream input = WindowsVerifier.class.getResourceAsStream("/windows-security.ps1")) {
            if (input == null) throw new IOException("缺少 Windows 验证组件");
            script = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        String system = System.getenv("SystemRoot");
        if (system == null) throw new IOException("无法定位 Windows");
        Process process = null;
        try {
            String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
            ProcessBuilder builder = new ProcessBuilder(Path.of(system, "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toString(),
                    "-NoLogo", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-EncodedCommand", encoded);
            // A parent PowerShell 7 module path can make Windows PowerShell load incompatible assemblies.
            builder.environment().remove("PSModulePath");
            builder.environment().put("CLEAN_DOWNLOAD_ACTION", action);
            builder.environment().put("CLEAN_DOWNLOAD_FILE", file.toAbsolutePath().toString());
            builder.environment().put("CLEAN_DOWNLOAD_SOURCE", source == null ? "" : source.toASCIIString());
            process = builder.redirectError(ProcessBuilder.Redirect.DISCARD).start();
            // Drain the pipe while PowerShell runs. No result file can be locked or replaced.
            InputStream output = process.getInputStream();
            int limit = 1024 * 1024;
            var reader = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                try (output) { return output.readNBytes(limit + 1); }
                catch (IOException e) { throw new UncheckedIOException(e); }
            });
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
            while (!process.waitFor(200, TimeUnit.MILLISECONDS)) {
                if (cancelled.getAsBoolean()) throw new InterruptedIOException("Windows 验证已取消");
                if (System.nanoTime() >= deadline) throw new IOException("Windows 验证超时");
            }
            byte[] resultBytes = reader.get(5, TimeUnit.SECONDS);
            if (process.exitValue() != 0 || resultBytes.length > limit) throw new IOException("Windows 验证进程失败");
            NativeResult result = JSON.fromJson(new String(resultBytes, StandardCharsets.UTF_8), NativeResult.class);
            if (result == null) throw new IOException("Windows 验证未返回结果");
            return result;
        } finally {
            if (process != null && process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
            }
        }
    }
}
