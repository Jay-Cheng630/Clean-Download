package com.cleanhub;

import java.util.*;

final class Discovery {
    enum View { ALL, DIRECT, INSTALLED, UPDATES }
    private static final Map<String,String> ALIASES = Map.of(
            "Tencent.WeChat","微信 weixin", "Tencent.QQ","腾讯QQ", "Tencent.QQMusic","QQ音乐",
            "Baidu.BaiduNetdisk","百度网盘", "NetEase.CloudMusic","网易云音乐",
            "ByteDance.Feishu","飞书", "Bilibili.Bilibili","哔哩哔哩 B站",
            "Tencent.TencentMeeting","腾讯会议", "ByteDance.JianyingPro","剪映 剪映专业版",
            "Kingsoft.WPSOffice.CN","wps 金山办公");
    private record Entry(Catalog.Software app, String name, String id, String aliases, String text) {
        int rank(String q, String[] terms) {
            if (q.isEmpty() || name.equals(q) || id.equals(q) || aliases.contains("\n"+q+"\n")) return 0;
            if (name.startsWith(q)) return 1;
            for (String term : terms) {
                if (!text.contains(term))
                    return terms.length == 1 && q.length() >= 4 && q.length() <= 48 && near(name,q) ? 3 : -1;
            }
            return 2;
        }
    }
    final CatalogFeed.Index index;
    final boolean scanned;
    private final List<Entry> entries;
    private final Map<String,Inventory.Match> matches;

    Discovery(CatalogFeed.Index index, List<Inventory.App> apps) {
        this.index = index;
        scanned = apps != null;
        matches = scanned ? Inventory.match(index,apps) : Map.of();
        entries = index.catalog().software().stream().map(s -> {
            String name = lower(s.name()), id = lower(s.id());
            String aliases = lower("\n"+String.join("\n",s.aliases())+"\n"+
                    ALIASES.getOrDefault(s.id(),"").replace(' ','\n')+"\n");
            return new Entry(s,name,id,aliases,name+" "+id+" "+lower(s.publisher())+aliases+" "+compact(name)+" "+compact(id));
        }).toList();
    }

    private static String lower(String value) { return java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC)
            .toLowerCase(Locale.ROOT); }

    private static final java.util.regex.Pattern SPACING = java.util.regex.Pattern.compile("[ ._-]+");
    private static String compact(String text) {
        return SPACING.matcher(text).replaceAll("");
    }

    Inventory.Match local(Catalog.Software app) {
        return matches.getOrDefault(app.id(), new Inventory.Match(scanned ? Inventory.State.ABSENT : Inventory.State.UNKNOWN,null));
    }

    List<Catalog.Software> search(String query, View view) {
        if (query.isBlank() && view == View.ALL) return index.catalog().software();
        String q = lower(query.strip());
        String joined = compact(q);
        String[] terms = q.split("\\s+");
        var buckets = List.of(new ArrayList<Catalog.Software>(),new ArrayList<Catalog.Software>(),
                new ArrayList<Catalog.Software>(),new ArrayList<Catalog.Software>());
        for (var entry : entries) {
            if (Thread.currentThread().isInterrupted()) return List.of();
            if (view == View.DIRECT && entry.app.installers().isEmpty()) continue;
            if (view == View.INSTALLED && !local(entry.app).installed()) continue;
            if (view == View.UPDATES && local(entry.app).state()!=Inventory.State.UPDATE) continue;
            int rank = entry.rank(q,terms);
            if (rank < 0 && joined.length()>=2 && !joined.equals(q) && entry.text.contains(joined)) rank = 2;
            if (rank >= 0) buckets.get(rank).add(entry.app);
        }
        return buckets.stream().flatMap(List::stream).toList();
    }

    // One insertion, deletion, substitution or adjacent transposition in the display name.
    private static boolean near(String a, String b) {
        int delta = a.length()-b.length();
        if (Math.abs(delta)>1) return false;
        int i=0, n=Math.min(a.length(),b.length());
        while (i<n && a.charAt(i)==b.charAt(i)) i++;
        if (i==n) return true;
        if (delta==0 && i+1<n && a.charAt(i)==b.charAt(i+1) && a.charAt(i+1)==b.charAt(i))
            return a.regionMatches(i+2,b,i+2,n-i-2);
        return a.regionMatches(i+(delta>=0?1:0),b,i+(delta<=0?1:0),n-i-(delta==0?1:0));
    }
}
