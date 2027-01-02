package com.cleanhub;

import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

final class Inventory {
    enum State {
        ABSENT("未安装"), INSTALLED("已安装"), UPDATE("有可用更新"), CURRENT("已是最新版本"), UNKNOWN("无法判断");
        final String label;
        State(String label) { this.label = label; }
    }
    record App(String name, String publisher, String version, String product, String packageId) {}
    record Match(State state, String version) {
        boolean installed() { return version != null; }
    }
    private static final Pattern NUMBER = Pattern.compile("[0-9]{1,10}(\\.[0-9]{1,10}){0,7}");
    private static final Pattern SUFFIX = Pattern.compile("(?i)\\s*(?:\\((?:x64|x86|64-bit|32-bit|user|system)\\))$");
    static State compare(String local, String remote) {
        if (!NUMBER.matcher(local).matches() || !NUMBER.matcher(remote).matches()) return State.UNKNOWN;
        String[] a=local.split("\\."), b=remote.split("\\.");
        for (int i=0;i<Math.max(a.length,b.length);i++) {
            long x=i<a.length?Long.parseLong(a[i]):0, y=i<b.length?Long.parseLong(b[i]):0;
            if (x!=y) return x<y ? State.UPDATE : State.INSTALLED;
        }
        return State.CURRENT;
    }

    private static String clean(String label) {
        return java.text.Normalizer.normalize(label, java.text.Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).strip().replaceAll("\\s+"," ");
    }
    private static String name(String value) {
        return clean(SUFFIX.matcher(value).replaceFirst(""));
    }

    private static String vendor(String value) {
        String full=clean(value);
        String shortName=full.replaceFirst("(?:,? (?:inc|corporation|corp|ltd|limited)[.]?|有限责任公司|有限公司)$","");
        return shortName.length()>=4 ? shortName : full;
    }

    static Map<String,Match> match(CatalogFeed.Index index, List<App> apps) {
        Map<String,List<Catalog.Software>> names=new HashMap<>();
        Map<String,Catalog.Software> ids=new HashMap<>();
        Map<String,Set<Catalog.Software>> products=new HashMap<>();
        for (var s : index.catalog().software()) {
            names.computeIfAbsent(name(s.name()),k->new ArrayList<>()).add(s);
            for (String alias : s.aliases()) {
                if (alias.codePoints().noneMatch(c -> Character.UnicodeScript.of(c)==Character.UnicodeScript.HAN)) continue;
                if (!name(alias).equals(name(s.name()))) names.computeIfAbsent(name(alias),k->new ArrayList<>()).add(s);
            }
            ids.put(clean(s.id()),s);
            for (String code : index.codes().getOrDefault(s.id(),List.of()))
                products.computeIfAbsent(code,k->new HashSet<>()).add(s);
        }
        Map<String,Match> matches=new HashMap<>();
        for (App app : apps) {
            String label=name(app.name);
            String version=app.version.strip();
            if (!names.containsKey(label) && NUMBER.matcher(version).matches()) {
                String plain=label.replaceFirst("[- ](?:x64|x86|arm64)$","");
                String stem=plain.replaceFirst("[- ](?:version |v)?"+Pattern.quote(version)+"$","");
                if (!stem.equals(plain)) label=stem;
                // JetBrains registers the build number, but displays the release number in the title.
                if (vendor(app.publisher).startsWith("jetbrains") && label.matches("(intellij idea|pycharm) 20[0-9]{2}[.][1-3]([.][0-9]+)?")) {
                    int split=label.lastIndexOf(' ');
                    String release=label.substring(split+1);
                    if (version.startsWith(release.substring(2,4)+release.charAt(5)+".")) {
                        version=release;
                        label=label.substring(0,split);
                    }
                }
            }
            var candidates=names.getOrDefault(label,List.of());
            var product=products.getOrDefault(app.product.toUpperCase(Locale.ROOT),Set.of());
            var pkg=ids.get(clean(app.packageId));
            for (var s : candidates) matches.putIfAbsent(s.id(), new Match(State.UNKNOWN,null));
            var reliable = candidates.stream().filter(s -> !app.publisher.isBlank()
                    && (vendor(app.publisher).equals(vendor(s.publisher()))
                    || s.signerNames().stream().anyMatch(p -> clean(p).equals(clean(app.publisher))))).toList();
            Catalog.Software selected;
            if (!app.packageId.isBlank()) {
                if (pkg==null || (!product.isEmpty() && !product.contains(pkg))) continue;
                selected=pkg;
            } else if (product.size()==1) {
                selected=product.iterator().next();
            } else if (product.isEmpty() && reliable.size()==1) {
                selected=reliable.get(0);
            } else continue;
            boolean exact = reliable.contains(selected);
            if (!exact && !app.publisher.isBlank()) {
                matches.putIfAbsent(selected.id(),new Match(State.UNKNOWN,null));
                continue;
            }
            if (!exact && !candidates.contains(selected)) continue;
            if (version.contains("<") || version.length()>60) version="";
            var value=new Match(exact ? compare(version,selected.version()) : State.UNKNOWN,version);
            matches.merge(selected.id(),value,(a,b) -> !a.installed() || a.equals(b) ? b : new Match(State.UNKNOWN,"多个版本"));
        }
        return matches;
    }

    static List<App> read() throws Exception {
        String command;
        try (var in=Inventory.class.getResourceAsStream("/installed.ps1")) {
            command=new String(Objects.requireNonNull(in).readAllBytes(),StandardCharsets.UTF_8);
        }
        String ps=Path.of(System.getenv("SystemRoot"),"System32","WindowsPowerShell","v1.0","powershell.exe").toString();
        Process proc = new ProcessBuilder(ps,"-NoProfile","-NonInteractive","-EncodedCommand",
                Base64.getEncoder().encodeToString(command.getBytes(StandardCharsets.UTF_16LE)))
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try (var in=proc.getInputStream()) {
            var reader=java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                try { return in.readNBytes(4_000_000); }
                catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
            });
            if (!proc.waitFor(20,TimeUnit.SECONDS) || proc.exitValue()!=0) throw new java.io.IOException("读取安装记录失败");
            return List.of(new Gson().fromJson(new String(reader.get(),StandardCharsets.UTF_8),App[].class));
        } finally { proc.destroyForcibly(); }
    }
}
