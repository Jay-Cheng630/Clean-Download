package com.cleanhub;

import com.google.gson.Gson;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

/** Shipped metadata is data only: never scripts or installation switches. */
public record Catalog(String generated, String upstreamCommit, List<Software> software) {
    public record Software(String id, String name, String publisher, List<String> aliases,
                           String website, String downloadPage, String instructions,
                           String identityEvidence, String reviewed,
                           List<String> downloadPrefixes, List<String> redirectHosts,
                           List<String> signerNames, String version, String manifest,
                           List<Installer> installers) {
        boolean manifestOnly() { return reviewed.isEmpty(); }
        public boolean matches(String query) {
            String text = (name + " " + publisher + " " + id + " " + String.join(" ", aliases)).toLowerCase(Locale.ROOT);
            return Arrays.stream(query.toLowerCase(Locale.ROOT).strip().split("\\s+" )).allMatch(text::contains);
        }
    }
    public record Installer(String architecture, String scope, String type, String url, String sha256, String hashSource) {
        public String extension() { return type.equals("msi") || type.equals("wix") ? ".msi" : ".exe"; }
        @Override public String toString() {
            String label = switch (scope) { case "user" -> "当前用户"; case "machine" -> "所有用户"; default -> "范围未声明"; };
            return architecture + " · " + label + " · " + extension().substring(1).toUpperCase(Locale.ROOT);
        }
    }
    public static Catalog load() throws IOException {
        try (InputStream stream = Catalog.class.getResourceAsStream("/catalog.json")) {
            if (stream == null) throw new IOException("缺少随包软件目录");
            Catalog catalog = new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), Catalog.class);
            catalog.validate();
            return catalog;
        } catch (RuntimeException e) { throw new IOException("软件目录无效", e); }
    }
    public void validate() {
        LocalDate.parse(generated);
        if (upstreamCommit == null || !upstreamCommit.matches("[a-f0-9]{40}")) throw new IllegalArgumentException("缺少清单提交标识");
        Set<String> ids = new HashSet<>();
        for (Software s : software) {
            if (!ids.add(s.id)) throw new IllegalArgumentException("软件 ID 重复");
            for (String url : List.of(s.website, s.downloadPage, s.identityEvidence)) DownloadUtil.requireHttps(URI.create(url));
            if (!s.instructions.isBlank()) DownloadUtil.requireHttps(URI.create(s.instructions));
            LocalDate.parse(s.reviewed);
            if (s.downloadPrefixes.isEmpty() || s.signerNames == null) throw new IllegalArgumentException("缺少身份映射");
            Set<String> choices = new HashSet<>();
            for (Installer i : s.installers) {
                if (!List.of("x64", "arm64", "x86", "neutral").contains(i.architecture)
                        || !List.of("user", "machine", "unspecified").contains(i.scope)
                        || !List.of("exe", "msi", "wix", "inno", "nullsoft", "burn").contains(i.type)) throw new IllegalArgumentException("不支持的安装器");
                if (!choices.add(i.architecture + "/" + i.scope + "/" + i.extension())) throw new IllegalArgumentException("安装器选项有歧义: " + s.id);
                if (i.sha256 == null || !i.sha256.matches("[a-fA-F0-9]{64}")) throw new IllegalArgumentException("缺少参考哈希: " + s.id);
                DownloadUtil.checkSource(URI.create(i.url), s, false);
                if (!i.hashSource.equals(s.manifest) || !i.hashSource.startsWith("https://github.com/microsoft/winget-pkgs/blob/" + upstreamCommit + "/manifests/")) throw new IllegalArgumentException("参考哈希不属于固定清单提交");
            }
        }
    }
    public static List<Installer> compatible(Software s, String architecture) {
        return s.installers.stream().filter(i -> i.architecture.equals(architecture) || i.architecture.equals("neutral")).toList();
    }
}
