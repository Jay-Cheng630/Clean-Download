package com.cleanhub;

import com.google.gson.Gson;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

public final class WindowsVerifier {
    private WindowsVerifier() { }
    public enum Status { VALID, UNSIGNED, INVALID, PUBLISHER_MISMATCH, UNKNOWN }
    public record Signature(Status status, String publisher, String detail) { }
    private record NativeResult(String status, String publisher, String detail) { }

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
    public static boolean mayLaunch(boolean sourceApproved, String expected, String actual, Signature signature) {
        return sourceApproved && expected != null && expected.matches("[a-fA-F0-9]{64}")
                && expected.equalsIgnoreCase(actual)
                && (signature.status == Status.VALID || signature.status == Status.UNSIGNED);
    }
    private static NativeResult call(String action, Path file, URI source) throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) throw new IOException("仅支持 Windows");
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) throw new IOException("安装包不存在或是符号链接");
        String script;
        try (InputStream input = WindowsVerifier.class.getResourceAsStream("/windows-security.ps1")) {
            if (input == null) throw new IOException("缺少 Windows 验证组件");
            script = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        String system = System.getenv("SystemRoot");
        if (system == null) throw new IOException("无法定位 Windows");
        Path output = Files.createTempFile("clean-download-security-", ".json");
        Process process = null;
        try {
            String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
            ProcessBuilder builder = new ProcessBuilder(Path.of(system, "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toString(),
                    "-NoLogo", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded);
            // A parent PowerShell 7 module path can make Windows PowerShell load incompatible assemblies.
            builder.environment().remove("PSModulePath");
            builder.environment().put("CLEAN_DOWNLOAD_ACTION", action);
            builder.environment().put("CLEAN_DOWNLOAD_FILE", file.toAbsolutePath().toString());
            builder.environment().put("CLEAN_DOWNLOAD_SOURCE", source == null ? "" : source.toASCIIString());
            builder.redirectErrorStream(true).redirectOutput(output.toFile());
            process = builder.start();
            if (!process.waitFor(60, TimeUnit.SECONDS)) throw new IOException("Windows 验证超时");
            if (process.exitValue() != 0 || Files.size(output) > 1024 * 1024) throw new IOException("Windows 验证进程失败");
            NativeResult result = new Gson().fromJson(Files.readString(output, StandardCharsets.UTF_8), NativeResult.class);
            if (result == null) throw new IOException("Windows 验证未返回结果");
            return result;
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
            Files.deleteIfExists(output);
        }
    }
}
