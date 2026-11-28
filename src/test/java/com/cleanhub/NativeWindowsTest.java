package com.cleanhub;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.net.URI;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledOnOs(OS.WINDOWS)
class NativeWindowsTest {
    @TempDir Path directory;
    @Test void verifySignedFileAndCorruptedCopyWithoutExecutingIt() throws Exception {
        Path signed = Path.of(System.getProperty("java.home"), "bin", "java.exe");
        var observed = WindowsVerifier.verify(signed, List.of());
        assertFalse(observed.publisher().isEmpty(), observed.detail());
        var verified = WindowsVerifier.verify(signed, List.of(observed.publisher()));
        assertEquals(WindowsVerifier.Status.VALID, verified.status(), verified.detail());
        Path controlled = directory.resolve("controlled.exe"); Files.copy(signed, controlled);
        var software = new Catalog.Software("Test.App", "Test", "Test", List.of(), "https://example.com/", "https://example.com/", "", "https://example.com/", "2026-11-28", List.of("https://example.com/"), List.of(), List.of(observed.publisher()), "1", "", List.of());
        var installer = new Catalog.Installer("x64", "user", "exe", "https://example.com/sample.exe", DownloadUtil.getHash(controlled), "test");
        WindowsVerifier.checkBeforeLaunch(controlled, software, installer, false, () -> false);
        assertThrows(java.io.IOException.class, () -> WindowsVerifier.checkBeforeLaunch(controlled, software, installer, false, () -> true));
        Path corrupted = directory.resolve("corrupted.exe");
        byte[] bytes = Files.readAllBytes(signed); bytes[4096] ^= 1; Files.write(corrupted, bytes);
        var rejected = WindowsVerifier.verify(corrupted, List.of(observed.publisher()));
        assertEquals(WindowsVerifier.Status.INVALID, rejected.status(), rejected.detail());
        var corruptedReference = new Catalog.Installer("x64", "user", "exe", installer.url(), DownloadUtil.getHash(corrupted), "test");
        assertThrows(java.io.IOException.class, () -> WindowsVerifier.checkBeforeLaunch(corrupted, software, corruptedReference, false, () -> false));
        Files.writeString(controlled, "replaced after validation");
        assertThrows(java.io.IOException.class, () -> WindowsVerifier.checkBeforeLaunch(controlled, software, installer, false, () -> false));
        // Controlled unsigned PE: remove only the signature-directory entry from our JDK copy.
        byte[] unsigned = Files.readAllBytes(signed);
        var header = java.nio.ByteBuffer.wrap(unsigned).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        int optional = header.getInt(0x3c) + 24;
        int directories = optional + (header.getShort(optional) == 0x20b ? 112 : 96);
        Arrays.fill(unsigned, directories + 32, directories + 40, (byte) 0);
        Path noSignature = directory.resolve("unsigned.exe"); Files.write(noSignature, unsigned);
        var unverified = WindowsVerifier.verify(noSignature, List.of());
        assertEquals(WindowsVerifier.Status.UNSIGNED, unverified.status(), unverified.detail());
        var unsignedReference = new Catalog.Installer("x64", "user", "exe", installer.url(), DownloadUtil.getHash(noSignature), "test");
        assertThrows(java.io.IOException.class, () -> WindowsVerifier.checkBeforeLaunch(noSignature, software, unsignedReference, false, () -> false));
        WindowsVerifier.checkBeforeLaunch(noSignature, software, unsignedReference, true, () -> false);
    }
    @Test void attachmentServicesAndUnsignedStatus() throws Exception {
        Path file = directory.resolve("controlled-sample.txt"); Files.writeString(file, "Controlled test data, never an installer.");
        DownloadUtil.markOrigin(file, URI.create("https://example.com/sample"));
        Path renamed = directory.resolve("renamed.txt"); Files.move(file, renamed); file = renamed;
        var ads = Files.getFileAttributeView(file, java.nio.file.attribute.UserDefinedFileAttributeView.class);
        var buffer = java.nio.ByteBuffer.allocate(ads.size("Zone.Identifier")); ads.read("Zone.Identifier", buffer);
        assertTrue(new String(buffer.array(), java.nio.charset.StandardCharsets.UTF_8).contains("ZoneId=3"));
        WindowsVerifier.markAttachment(file, URI.create("https://www.7-zip.org/download.html"));
        var signature = WindowsVerifier.verify(file, List.of());
        assertEquals(WindowsVerifier.Status.UNKNOWN, signature.status(), signature.detail());
    }
}
