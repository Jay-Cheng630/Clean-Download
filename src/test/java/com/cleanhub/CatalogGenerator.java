package com.cleanhub;

import com.google.gson.*;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.math.BigInteger;

/** Build-time tool only; SnakeYAML is never shipped in the desktop application. */
public final class CatalogGenerator {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final class Client {
        static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(20)).build();
    }
    private static String get(String url) throws Exception {
        if (url.contains("/contents/") && url.contains("?ref=")) {
            String[] parts = url.substring(url.indexOf("/contents/") + 10).split("\\?ref=");
            Path supplied = Path.of("target/catalog-inputs", parts[1], parts[0].replace('/', '_') + ".json");
            if (Files.exists(supplied)) return Files.readString(supplied);
        }
        Path cache = Path.of("target/catalog-cache", java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(url.getBytes(java.nio.charset.StandardCharsets.UTF_8))) + ".json");
        if (!url.endsWith("commits/master") && Files.exists(cache)) return Files.readString(cache);
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).header("User-Agent", "Clean-Download-Catalog");
        String token = System.getenv("GITHUB_TOKEN");
        if (token != null && !token.isBlank()) request.header("Authorization", "Bearer " + token);
        var r = Client.HTTP.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode() + " " + url);
        if (!url.endsWith("commits/master")) { Files.createDirectories(cache.getParent()); Files.writeString(cache, r.body()); }
        return r.body();
    }
    static int compareVersions(String a, String b) {
        String[] x = a.split("[._-]"), y = b.split("[._-]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int c = new BigInteger(i < x.length ? x[i] : "0").compareTo(new BigInteger(i < y.length ? y[i] : "0"));
            if (c != 0) return c;
        }
        return a.compareTo(b);
    }
    private static String value(Map<?, ?> child, Map<?, ?> root, String key, String fallback) {
        Object v = child.containsKey(key) ? child.get(key) : root.get(key);
        return v == null ? fallback : v.toString();
    }
    static void validateManifest(Map<?, ?> yaml, String id, String version) {
        if (!id.equals(yaml.get("PackageIdentifier")) || !version.equals(String.valueOf(yaml.get("PackageVersion")))
                || !"installer".equals(yaml.get("ManifestType")) || !(yaml.get("Installers") instanceof List<?>))
            throw new IllegalArgumentException("清单身份、版本或类型与请求不一致");
    }
    public static void main(String[] args) throws Exception {
        JsonArray identities = JsonParser.parseString(Files.readString(Path.of("tools/identities.json"))).getAsJsonArray();
        String commit = args.length > 0 ? args[0] : JsonParser.parseString(get("https://api.github.com/repos/microsoft/winget-pkgs/commits/master")).getAsJsonObject().get("sha").getAsString();
        if (!commit.matches("[a-f0-9]{40}")) throw new IllegalArgumentException("必须指定完整 WinGet 提交 SHA");
        Files.createDirectories(Path.of("target")); Files.writeString(Path.of("target/catalog-upstream.txt"), commit);
        JsonArray items = new JsonArray();
        List<String> failures = new ArrayList<>();
        int examined = 0;
        for (JsonElement identity : identities) {
            if (args.length > 1 && Integer.parseInt(args[1]) > 0 && examined++ >= Integer.parseInt(args[1])) break;
            JsonObject item = identity.getAsJsonObject().deepCopy();
            String id = item.get("id").getAsString();
            String path = "manifests/" + id.substring(0, 1).toLowerCase(Locale.ROOT) + "/" + id.replace('.', '/');
            try {
                JsonArray listing = JsonParser.parseString(get("https://api.github.com/repos/microsoft/winget-pkgs/contents/" + path + "?ref=" + commit)).getAsJsonArray();
                List<String> versions = new ArrayList<>();
                for (JsonElement e : listing) { String v = e.getAsJsonObject().get("name").getAsString(); if (v.matches("[0-9]+([._-][0-9]+)*")) versions.add(v); }
                String version = versions.stream().max(CatalogGenerator::compareVersions).orElseThrow();
                String manifestPath = path + "/" + version + "/" + id + ".installer.yaml";
                String source = "https://github.com/microsoft/winget-pkgs/blob/" + commit + "/" + manifestPath;
                LoaderOptions options = new LoaderOptions(); options.setAllowDuplicateKeys(false); options.setMaxAliasesForCollections(0); options.setCodePointLimit(1_000_000);
                String document = get("https://api.github.com/repos/microsoft/winget-pkgs/contents/" + manifestPath + "?ref=" + commit);
                String yamlText = document.stripLeading().startsWith("{")
                        ? new String(Base64.getMimeDecoder().decode(JsonParser.parseString(document).getAsJsonObject().get("content").getAsString()), java.nio.charset.StandardCharsets.UTF_8)
                        : document;
                Files.writeString(Path.of("target", id + ".installer.yaml"), yamlText);
                Map<?, ?> yaml = new Yaml(new SafeConstructor(options)).load(yamlText);
                validateManifest(yaml, id, version);
                JsonArray installers = new JsonArray();
                for (Object raw : (List<?>) yaml.get("Installers")) {
                    Map<?, ?> child = (Map<?, ?>) raw;
                    if (!List.of("x64", "arm64", "x86", "neutral").contains(value(child, yaml, "Architecture", ""))) continue;
                    if (item.has("disabledArchitectures") && item.getAsJsonArray("disabledArchitectures").asList()
                            .contains(new JsonPrimitive(value(child, yaml, "Architecture", "")))) continue;
                    String type = value(child, yaml, "InstallerType", "");
                    if (!List.of("exe", "msi", "wix", "inno", "nullsoft", "burn").contains(type)) continue;
                    String locale = value(child, yaml, "InstallerLocale", "en-US");
                    if (!locale.equals("en-US") && !locale.equals("zh-CN")) continue;
                    JsonObject i = new JsonObject();
                    i.addProperty("architecture", value(child, yaml, "Architecture", ""));
                    i.addProperty("scope", value(child, yaml, "Scope", "unspecified"));
                    i.addProperty("type", type);
                    i.addProperty("url", value(child, yaml, "InstallerUrl", ""));
                    i.addProperty("sha256", value(child, yaml, "InstallerSha256", "").toLowerCase(Locale.ROOT));
                    i.addProperty("hashSource", source);
                    if (!installers.asList().contains(i)) installers.add(i);
                }
                item.remove("disabledArchitectures"); item.remove("reviewNote");
                item.addProperty("version", version); item.addProperty("manifest", source); item.add("installers", installers);
                Catalog.Software s = JSON.fromJson(item, Catalog.Software.class);
                new Catalog(LocalDate.now(ZoneOffset.UTC).toString(), commit, List.of(s)).validate();
                if (s.installers().isEmpty()) throw new IllegalArgumentException("没有受支持的 EXE/MSI");
                items.add(item); System.out.println(id + " " + version + " " + installers.size());
            } catch (Exception e) {
                failures.add(id + ": " + e.getMessage());
                if (e.getMessage() != null && (e.getMessage().startsWith("HTTP 403") || e.getMessage().startsWith("HTTP 429"))) break;
            }
        }
        if (!failures.isEmpty()) {
            Files.createDirectories(Path.of("target"));
            Files.writeString(Path.of("target/catalog-errors.txt"), String.join("\n", failures));
            failures.forEach(System.err::println);
            throw new IllegalStateException("目录未写入，请审核来源映射或上游变化；不自动扩大信任范围");
        }
        JsonObject result = new JsonObject(); result.addProperty("generated", LocalDate.now(ZoneOffset.UTC).toString());
        result.addProperty("upstreamCommit", commit); result.add("software", items);
        Path output = args.length > 2 ? Path.of(args[2]) : Path.of("src/main/resources/catalog.json");
        Files.createDirectories(output.toAbsolutePath().getParent());
        Path temporary = Files.createTempFile(output.toAbsolutePath().getParent(), "catalog-", ".tmp");
        try {
            Files.writeString(temporary, JSON.toJson(result) + "\n");
            Files.move(temporary, output, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temporary); }
    }
}
