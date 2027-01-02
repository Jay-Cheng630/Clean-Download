package com.cleanhub;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.ByteArrayOutputStream;
import java.nio.file.*;
import java.security.*;
import java.time.Instant;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import static org.junit.jupiter.api.Assertions.*;
import static com.cleanhub.Inventory.State.*;

class DiscoveryTest {
    @Test void communityDownloadIsBoundToRepoAndNeverLaunches() throws Exception {
        String home="https://github.com/owner/project";
        String path="/releases/download/v1/setup.exe";
        var asset=new Catalog.Installer("x64","user","exe",home+path,"a".repeat(64),null);
        var valid=CatalogFeed.checkedAssets(home,List.of(asset),"manifest");
        assertEquals(1,valid.size());
        for (String url:List.of(home+"2"+path, home+path+"?url=bad", home+path.replace("v1",".."),
                home+path.replace("setup","%2fsetup"), home+path+".zip","http://github.com/owner/project"+path)) {
            var bad=new Catalog.Installer("x64","user","exe",url,asset.sha256(),null);
            assertTrue(CatalogFeed.checkedAssets(home,List.of(bad),"manifest").isEmpty());
        }
        var app=new Catalog.Software("owner.project","Project","Owner",List.of(),home,"","","","",
                List.of(),List.of(),List.of("Owner"),"1","manifest",valid);
        DownloadUtil.checkSource(java.net.URI.create(asset.url()),app,false);
        for (String target:List.of("https://127.0.0.1/a","https://github.com/other/project"+path,
                "https://release-assets.githubusercontent.com/other"))
            assertThrows(IllegalArgumentException.class,()->DownloadUtil.checkSource(java.net.URI.create(target),app,true));
        var error=assertThrows(java.io.IOException.class,()->WindowsVerifier.checkBeforeLaunch(
                Path.of("missing.exe"),app,valid.get(0),true,()->false));
        assertTrue(error.getMessage().contains("不提供启动权限"));
    }

    @Test void installedAliasNeedsMatchingPublisher() throws Exception {
        var idx=CatalogFeed.Index.fallback(Catalog.load());
        var app=idx.catalog().software().get(0);
        var real=new Inventory.App(app.name()+" 1.2.3-x64",app.publisher(),"1.2.3","","");
        var wrong=new Inventory.App(real.name(),"Different publisher","1.2.3","","");
        assertEquals(UPDATE,new Discovery(idx,List.of(real)).local(app).state());
        assertFalse(new Discovery(idx,List.of(wrong)).local(app).installed());
        assertEquals(app,new Discovery(idx,null).search("ＶＳＣｏｄｅ",Discovery.View.DIRECT).get(0));
    }

    @Test void conservativeVersionsAndIdentity() throws Exception {
        assertEquals(UPDATE, Inventory.compare("1.9", "1.10"));
        assertEquals(CURRENT, Inventory.compare("1.2.0", "1.2"));
        assertEquals(INSTALLED, Inventory.compare("2.1", "2.0"));
        for (String value : List.of("1.1-beta", "v2", "", "1..0", "1.0+2027"))
            assertEquals(UNKNOWN, Inventory.compare(value, "2.0"));
        var base = CatalogFeed.Index.fallback(Catalog.load());
        var s = base.catalog().software().get(0);
        var wrong = new Inventory.App(s.name(),"Other","1","","");
        var beta = new Inventory.App(s.name()+" Beta",s.publisher(),"1","","");
        var conflict = new Inventory.App(s.name(),s.publisher(),"1","","another.ID");
        var local = new Inventory.App(s.name(),s.publisher(),"1","","");
        assertTrue(new Discovery(base,List.of(wrong,beta,conflict)).search("",Discovery.View.INSTALLED).isEmpty());
        var discovery = new Discovery(base,List.of(local,local));
        assertEquals(List.of(s), discovery.search("",Discovery.View.UPDATES));
        assertEquals(s, discovery.search("VSCode",Discovery.View.ALL).get(0));
        assertEquals("Mozilla.Firefox", discovery.search("firefx",Discovery.View.ALL).get(0).id());
        var other = new Inventory.App(s.name(),s.publisher(),"2","","");
        assertEquals(UNKNOWN,new Discovery(base,List.of(local,other)).local(s).state());
    }

    @Test void signedCacheRejectsTamperingRollbackAndRecovers(@TempDir Path dir) throws Exception {
        var keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        var base = Catalog.load();
        var feed = new CatalogFeed(dir,base,keys.getPublic());
        var entries = new ArrayList<CatalogFeed.Item>();
        for (int i=0;i<5000;i++) {
            String id="Publisher.App"+i;
            entries.add(new CatalogFeed.Item(id,"App "+i,"Publisher","1",List.of(),"",
                    "p/Publisher/App"+i+"/1/"+id+".installer.yaml",List.of(),null,null));
        }
        long now = Instant.now().getEpochSecond();
        var old = sign(entries,now-1,keys);
        var current = sign(entries,now,keys);
        var previous = feed.accept(old,feed.cached(),"");
        var index = feed.accept(current,previous,"");
        assertEquals(now,feed.cached().issued());
        assertEquals(5020,index.catalog().software().size());
        assertTrue(index.catalog().software().get(100).installers().isEmpty());
        current[80] ^= 1;
        assertThrows(SignatureException.class,()->feed.accept(current,index,""));
        assertEquals(now,feed.cached().issued());
        Files.write(dir.resolve("current"),current);
        assertEquals(now-1,feed.cached().issued());
        assertThrows(java.io.IOException.class,()->feed.accept(old,feed.cached(),""));
        Files.write(dir.resolve("previous"),new byte[5]);
        assertEquals(0,feed.cached().issued());
    }

    private static byte[] sign(List<CatalogFeed.Item> entries,long at,KeyPair keys) throws Exception {
        var data = new CatalogFeed.Snapshot(1,at,"a".repeat(40),5000,5000,entries);
        var bytes = new ByteArrayOutputStream();
        try (var zip = new GZIPOutputStream(bytes)) {
            zip.write(new Gson().toJson(data).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        var sig = Signature.getInstance("Ed25519");
        sig.initSign(keys.getPrivate());
        sig.update(bytes.toByteArray());
        var out = new ByteArrayOutputStream();
        out.write(sig.sign());
        bytes.writeTo(out);
        return out.toByteArray();
    }
}
