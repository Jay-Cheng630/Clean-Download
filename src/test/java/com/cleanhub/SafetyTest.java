package com.cleanhub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

class SafetyTest {
    @TempDir Path temp;
    private Catalog.Software source() {
        return new Catalog.Software("Test.App", "Test", "Publisher", List.of("中文别名"), "https://example.com/", "https://example.com/", "https://example.com/", "https://example.com/", "2026-11-28", List.of("https://github.com/official/project/releases/download/"), List.of("release-assets.githubusercontent.com"), List.of("Expected Publisher"), "1", "", List.of());
    }
    @Test void sourceCannotDowngradeOrEscapeIdentity() {
        for (String url : List.of("http://github.com/official/project/releases/download/a.exe", "https://github.com/attacker/project/releases/download/a.exe", "https://github.com.evil.test/official/project/releases/download/a.exe", "https://user@github.com/official/project/releases/download/a.exe", "file:///C:/a.exe", "https://github.com:444/official/project/releases/download/a.exe", "https://github.com/official/project/releases/download/../../evil.exe", "https://github.com/official/project/releases/download/%2e%2e/evil.exe"))
            assertThrows(IllegalArgumentException.class, () -> DownloadUtil.checkSource(URI.create(url), source(), true));
        assertDoesNotThrow(() -> DownloadUtil.checkSource(URI.create("https://github.com/official/project/releases/download/v1/app.exe"), source(), false));
        assertThrows(IllegalArgumentException.class, () -> DownloadUtil.checkSource(URI.create("https://release-assets.githubusercontent.com/file.exe"), source(), false));
        assertDoesNotThrow(() -> DownloadUtil.checkSource(URI.create("https://release-assets.githubusercontent.com/file.exe"), source(), true));
        assertThrows(IllegalArgumentException.class, () -> DownloadUtil.checkPublicAddress(URI.create("https://127.0.0.1/a")));
        assertThrows(IllegalArgumentException.class, () -> DownloadUtil.checkPublicAddress(URI.create("https://[::1]/a")));
        for (String suffix : List.of("%252e%252e/a.exe", "%2e%2e", "a%2fb.exe", "a%5cb.exe"))
            assertThrows(IllegalArgumentException.class, () -> DownloadUtil.checkSource(URI.create("https://github.com/official/project/releases/download/" + suffix), source(), false));
    }
    @Test void hashesAreComparedAgainstReferenceNotThemselves() throws Exception {
        Path file = temp.resolve("sample"); Files.writeString(file, "abc");
        String hash = DownloadUtil.getHash(file);
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hash);
        var valid = new WindowsVerifier.Signature(WindowsVerifier.Status.VALID, "Publisher", "");
        assertTrue(WindowsVerifier.mayLaunch(true, hash, hash, valid));
        assertFalse(WindowsVerifier.mayLaunch(true, "0".repeat(64), hash, valid));
        assertFalse(WindowsVerifier.mayLaunch(true, null, hash, valid));
        assertFalse(WindowsVerifier.mayLaunch(false, hash, hash, valid));
        Files.writeString(file, "changed"); assertNotEquals(hash, DownloadUtil.getHash(file));
    }
    @Test void signatureStatesNeverDefaultToSuccess() {
        var valid = WindowsVerifier.classify("VALID", "Expected Publisher", "", source().signerNames());
        assertEquals(WindowsVerifier.Status.VALID, valid.status());
        var mismatch = WindowsVerifier.classify("VALID", "Another Publisher", "", source().signerNames());
        assertEquals(WindowsVerifier.Status.PUBLISHER_MISMATCH, mismatch.status());
        for (String state : List.of("INVALID", "UNKNOWN", "unexpected")) {
            var result = WindowsVerifier.classify(state, "Expected Publisher", "", source().signerNames());
            assertFalse(WindowsVerifier.mayLaunch(true, "a".repeat(64), "a".repeat(64), result));
        }
        assertFalse(WindowsVerifier.mayLaunch(true, "a".repeat(64), "a".repeat(64), mismatch));
        assertEquals(WindowsVerifier.Status.UNKNOWN, WindowsVerifier.classify("VALID", "Publisher", "", List.of()).status());
        assertEquals(WindowsVerifier.Status.UNSIGNED, WindowsVerifier.classify("UNSIGNED", "", "", List.of()).status());
    }
    @Test void streamRejectsTruncationAndCancellationThenAllowsRetry() throws Exception {
        Path file = temp.resolve("download.part");
        assertThrows(IOException.class, () -> DownloadUtil.stream(new ByteArrayInputStream(new byte[3]), file, 4, () -> false, p -> {}));
        AtomicBoolean cancelled = new AtomicBoolean();
        assertThrows(IOException.class, () -> DownloadUtil.stream(new ByteArrayInputStream(new byte[200000]), file, 200000,
                cancelled::get, p -> cancelled.set(true)));
        DownloadUtil.stream(new ByteArrayInputStream(new byte[8192]), file, 8192, () -> false, p -> {});
        assertEquals(8192, Files.size(file));
        assertEquals(DownloadUtil.getHash(file), DownloadUtil.stream(new ByteArrayInputStream(new byte[8192]), file, 8192, () -> false, p -> {}));
    }
    @Test void stalledReadIsClosedByTheProductionWatchdog() throws Exception {
        InputStream stalled = new InputStream() {
            boolean closed;
            @Override public synchronized int read() throws IOException {
                while (!closed) try { wait(); } catch (InterruptedException e) { throw new InterruptedIOException(); }
                throw new IOException("closed");
            }
            @Override public synchronized void close() { closed = true; notifyAll(); }
        };
        assertTimeoutPreemptively(java.time.Duration.ofSeconds(5), () -> {
            IOException e = assertThrows(IOException.class, () -> DownloadUtil.stream(stalled, temp.resolve("stall.part"), -1, () -> false, p -> {}, java.time.Duration.ofMillis(100)));
            assertTrue(e.getMessage().contains("无进展"));
        });
    }
    @Test void catalogueHasUniqueExplicitChoicesAndChineseSearch() throws Exception {
        Catalog c = Catalog.load(); assertTrue(c.software().size() >= 3);
        assertTrue(c.software().stream().anyMatch(s -> s.matches("压缩")));
        for (var s : c.software()) for (var i : Catalog.compatible(s, "x64")) assertTrue(List.of("x64", "neutral").contains(i.architecture()));
        assertTrue(source().matches("中文别名"));
        assertTrue(CatalogGenerator.compareVersions("10.0", "9.99") > 0);
        assertThrows(IllegalArgumentException.class, () -> CatalogGenerator.validateManifest(Map.of("PackageIdentifier", "Other.App", "PackageVersion", "1", "ManifestType", "installer", "Installers", List.of()), "Test.App", "1"));
        assertDoesNotThrow(() -> CatalogGenerator.validateManifest(Map.of("PackageIdentifier", "Test.App", "PackageVersion", "1", "ManifestType", "installer", "Installers", List.of()), "Test.App", "1"));
        var inkscape = c.software().stream().filter(s -> s.id().equals("Inkscape.Inkscape")).findFirst().orElseThrow();
        assertTrue(Catalog.compatible(inkscape, "arm64").isEmpty(), "Ambiguous upstream architecture remains quarantined");
    }
}
