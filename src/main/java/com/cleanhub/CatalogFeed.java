package com.cleanhub;

import com.google.gson.Gson;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.GZIPInputStream;

/** Only the built-in catalog owns download policies. The feed can supply new releases, never authorities. */
final class CatalogFeed {
    static final URI ENDPOINT = URI.create("https://api.github.com/repos/Jay-Cheng630/Clean-Download/contents/index.bin?ref=catalog-v1");
    private static final URI RAW = URI.create("https://raw.githubusercontent.com/Jay-Cheng630/Clean-Download/catalog-v1/index.bin");
    private static final int LIMIT = 8_000_064;
    private static final long FIRST = 1798743706L;
    private final Path dir;
    private final PublicKey key;
    private final Catalog offline;

    record Item(String id, String name, String publisher, String version, List<String> aliases,
                String home, String path, List<String> codes, List<Catalog.Installer> installers, List<Catalog.Installer> assets) {}
    record Snapshot(int schema, long issued, String commit, int raw, int unique, List<Item> entries) {}
    record Index(Catalog catalog, long issued, Map<String,Catalog.Software> previous,
                 Map<String,List<String>> codes) {
        static Index fallback(Catalog catalog) { return new Index(catalog, 0, Map.of(), Map.of()); }
        boolean stale() { return issued > 0 && issued < Instant.now().minus(Duration.ofDays(8)).getEpochSecond(); }
    }

    CatalogFeed(Path dir, Catalog offline, PublicKey key) {
        this.dir = dir;
        this.offline = offline;
        this.key = key;
    }

    static CatalogFeed open(Catalog offline) throws Exception {
        try (var stream = CatalogFeed.class.getResourceAsStream("/catalog.pub")) {
            byte[] der = Base64.getMimeDecoder().decode(Objects.requireNonNull(stream).readAllBytes());
            Path root = Path.of(System.getenv().getOrDefault("LOCALAPPDATA", System.getProperty("user.home")));
            return new CatalogFeed(root.resolve("Clean-Download/catalog-v1"), offline,
                    KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(der)));
        }
    }

    Index verify(byte[] bytes, long floor) throws Exception {
        if (bytes.length <= 64 || bytes.length > LIMIT) throw new IOException("目录大小异常");
        Signature signature = Signature.getInstance("Ed25519");
        signature.initVerify(key);
        signature.update(bytes,64,bytes.length-64);
        if (!signature.verify(bytes,0,64)) throw new SignatureException("目录签名不符");
        Snapshot data;
        try (var input = new GZIPInputStream(new ByteArrayInputStream(bytes,64,bytes.length-64))) {
            byte[] json = input.readNBytes(32_000_001);
            if (json.length > 32_000_000) throw new IOException("目录解压超限");
            data = new Gson().fromJson(new InputStreamReader(new ByteArrayInputStream(json), StandardCharsets.UTF_8), Snapshot.class);
        }
        if (data.schema != 1 || data.issued < Math.max(FIRST,floor)
                || data.issued > Instant.now().getEpochSecond()+900 || !data.commit.matches("[a-f0-9]{40}")
                || data.entries.size() < 5000 || data.entries.size() > 50000)
            throw new IOException("目录版本或数据异常");
        return merge(data);
    }

    private Index merge(Snapshot feed) throws IOException {
        Map<String,Catalog.Software> result = new LinkedHashMap<>();
        Map<String,Catalog.Software> previous = new HashMap<>();
        Map<String,List<String>> codes = new HashMap<>();
        for (var s : offline.software()) result.put(s.id(),s);
        for (Item item : feed.entries) {
            if (codes.put(item.id,item.codes) != null || !item.id.matches("[A-Za-z0-9_.-]+")
                    || !item.path.matches("[A-Za-z0-9_./-]+") || item.path.contains("..")
                    || !item.path.endsWith("/"+item.version+"/"+item.id+".installer.yaml")
                    || item.name.isBlank() || item.name.contains("<") || item.publisher.contains("<"))
                throw new IOException("目录条目异常");
            String manifest = "https://github.com/microsoft/winget-pkgs/blob/"+feed.commit+"/manifests/"+item.path;
            var known = result.get(item.id);
            if (known == null) {
                String home = item.home;
                try { if (!home.isEmpty()) DownloadUtil.requireHttps(URI.create(home)); }
                catch (IllegalArgumentException invalid) { home = ""; }
                var assets = checkedAssets(home, item.assets, manifest);
                result.put(item.id,new Catalog.Software(item.id,item.name,item.publisher,item.aliases,
                        home,"","","","",List.of(),List.of(),List.of(item.publisher),item.version,manifest,assets));
            } else if (item.installers != null && !item.installers.isEmpty()
                    && Inventory.compare(known.version(), item.version) == Inventory.State.UPDATE
                    && !Set.of("Inkscape.Inkscape","Audacity.Audacity").contains(item.id)) {
                var installers = item.installers.stream().filter(i -> known.installers().stream().anyMatch(old ->
                        old.architecture().equals(i.architecture()) && old.scope().equals(i.scope()) && old.type().equals(i.type())))
                        .map(i -> new Catalog.Installer(i.architecture(),i.scope(),i.type(),i.url(),i.sha256(),manifest)).toList();
                if (installers.isEmpty()) continue;
                var next = new Catalog.Software(known.id(),known.name(),known.publisher(),known.aliases(),
                        known.website(),known.downloadPage(),known.instructions(),known.identityEvidence(),known.reviewed(),
                        known.downloadPrefixes(),known.redirectHosts(),known.signerNames(),item.version,manifest,installers);
                new Catalog(offline.generated(), feed.commit, List.of(next)).validate();
                previous.put(item.id,known);
                result.put(item.id,next);
            }
        }
        String date = Instant.ofEpochSecond(feed.issued).atZone(ZoneOffset.UTC).toLocalDate().toString();
        return new Index(new Catalog(date,feed.commit,List.copyOf(result.values())),feed.issued,previous,codes);
    }

    static List<Catalog.Installer> checkedAssets(String home, List<Catalog.Installer> assets, String manifest) {
        if (assets == null || assets.size() > 24 || !home.matches("https://github[.]com/[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+/?")
                || home.contains("..") || home.endsWith("/.") || home.endsWith("/./")) return List.of();
        String prefix = home.replaceFirst("/$", "") + "/releases/download/";
        List<Catalog.Installer> result = new ArrayList<>();
        Set<String> variants = new HashSet<>();
        for (var i : assets) {
            if (!Set.of("x64","arm64","x86","neutral").contains(i.architecture())
                    || !Set.of("machine","user","unspecified").contains(i.scope())
                    || !Set.of("msi","wix","exe","burn","inno","nullsoft").contains(i.type())
                    || !i.sha256().matches("[a-fA-F0-9]{64}") || !i.url().startsWith(prefix)
                    || !i.url().substring(prefix.length()).matches("[A-Za-z0-9_+.-]+/[A-Za-z0-9_+.-]+[.](?i:exe|msi)")
                    || i.url().contains("..") || i.url().contains("/./")
                    || !i.url().toLowerCase(Locale.ROOT).endsWith(i.extension())
                    || !variants.add(i.architecture()+"/"+i.scope()+i.extension())) continue;
            result.add(new Catalog.Installer(i.architecture(),i.scope(),i.type(),i.url(),i.sha256(),manifest));
        }
        return List.copyOf(result);
    }

    private long floor() throws IOException {
        Path mark = dir.resolve("revision");
        return Files.exists(mark) ? Long.parseLong(Files.readString(mark).trim()) : FIRST;
    }

    Index cached() {
        for (String file : List.of("current","previous")) {
            try {
                Path p = dir.resolve(file);
                if (Files.size(p) <= LIMIT)
                    return verify(Files.readAllBytes(p), file.equals("current") ? floor() : FIRST);
            } catch (Exception ignored) { /* Try the last verified copy, then the shipped list. */ }
        }
        return Index.fallback(offline);
    }

    private void write(String name, byte[] data) throws IOException {
        Path temp = Files.createTempFile(dir,"sync-",".tmp");
        try {
            Files.write(temp,data);
            Files.move(temp,dir.resolve(name),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }

    Index accept(byte[] data, Index current, String etag) throws Exception {
        Files.createDirectories(dir);
        try (var channel = java.nio.channels.FileChannel.open(dir.resolve("lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE); var lock = channel.lock()) {
            Index next = verify(data,Math.max(current.issued,floor()));
            if (next.issued == current.issued && !next.catalog.upstreamCommit().equals(current.catalog.upstreamCommit()))
                throw new IOException("目录序号冲突");
            Path last = dir.resolve("current");
            if (current.issued > 0 && Files.exists(last) && Files.size(last) <= LIMIT) {
                byte[] old = Files.readAllBytes(last);
                try {
                    if (verify(old,FIRST).issued < next.issued) write("previous",old);
                } catch (Exception ignored) { /* A corrupted current must not overwrite the backup. */ }
            }
            write("revision",Long.toString(next.issued).getBytes(StandardCharsets.US_ASCII));
            Files.deleteIfExists(dir.resolve("etag"));
            write("current",data);
            if (!Files.exists(dir.resolve("previous"))) write("previous",data);
            if (etag.matches("(W/)?\"[a-fA-F0-9]{32,80}\"")) write("etag",etag.getBytes(StandardCharsets.US_ASCII));
            return next;
        }
    }

    Index refresh(Index current) throws Exception {
        var request = HttpRequest.newBuilder(ENDPOINT).timeout(Duration.ofSeconds(35))
                .header("Accept","application/vnd.github.raw+json").header("User-Agent","Clean-Download/0.3.1");
        Path etag = dir.resolve("etag");
        if (current.issued > 0 && current.issued == floor() && Files.exists(etag) && Files.exists(dir.resolve("current"))) {
            String tag = Files.readString(etag);
            if (tag.matches("(W/)?\"[a-fA-F0-9]{32,80}\"")) request.header("If-None-Match",tag);
        }
        byte[] bytes;
        String tag;
        for (int attempt=0;;attempt++) {
            try {
                var response = DownloadUtil.client().send(request.build(),HttpResponse.BodyHandlers.ofInputStream());
                try (InputStream in = response.body()) {
                    if (response.statusCode()==304 && current.issued>0) return current;
                    if (response.statusCode()!=200) throw new IOException("HTTP "+response.statusCode());
                    tag = response.headers().firstValue("etag").orElse("");
                    var timer = Executors.newSingleThreadScheduledExecutor();
                    try {
                        timer.schedule(() -> { try { in.close(); } catch (IOException ignored) {} },60,TimeUnit.SECONDS);
                        bytes = in.readNBytes(LIMIT+1);
                    } finally { timer.shutdownNow(); }
                }
                break;
            } catch (IOException e) {
                if (attempt != 0) throw e;
                // The public API quota is shared by clients behind one address.
                // Both paths must pass the same signature and revision checks.
                request.uri(RAW);
                Thread.sleep(1200);
            }
        }
        return accept(bytes,current,tag);
    }
}
