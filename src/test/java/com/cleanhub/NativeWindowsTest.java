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
        Path corrupted = directory.resolve("corrupted.exe");
        byte[] bytes = Files.readAllBytes(signed); bytes[4096] ^= 1; Files.write(corrupted, bytes);
        var rejected = WindowsVerifier.verify(corrupted, List.of(observed.publisher()));
        assertEquals(WindowsVerifier.Status.INVALID, rejected.status(), rejected.detail());
        // Controlled unsigned PE: remove only the signature-directory entry from our JDK copy.
        byte[] unsigned = Files.readAllBytes(signed);
        var header = java.nio.ByteBuffer.wrap(unsigned).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        int optional = header.getInt(0x3c) + 24;
        int directories = optional + (header.getShort(optional) == 0x20b ? 112 : 96);
        Arrays.fill(unsigned, directories + 32, directories + 40, (byte) 0);
        Path noSignature = directory.resolve("unsigned.exe"); Files.write(noSignature, unsigned);
        var unverified = WindowsVerifier.verify(noSignature, List.of());
        assertEquals(WindowsVerifier.Status.UNSIGNED, unverified.status(), unverified.detail());
    }
    @Test void attachmentServicesAndUnsignedStatus() throws Exception {
        Path file = directory.resolve("controlled-sample.txt"); Files.writeString(file, "Controlled test data, never an installer.");
        WindowsVerifier.markAttachment(file, URI.create("https://www.7-zip.org/download.html"));
        var signature = WindowsVerifier.verify(file, List.of());
        assertEquals(WindowsVerifier.Status.UNKNOWN, signature.status(), signature.detail());
    }
}
