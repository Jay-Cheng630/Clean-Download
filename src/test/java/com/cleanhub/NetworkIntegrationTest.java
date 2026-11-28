package com.cleanhub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

/** Opt-in public network test; never starts the downloaded file. */
@EnabledIfEnvironmentVariable(named="CLEAN_DOWNLOAD_NETWORK_TESTS", matches="true")
class NetworkIntegrationTest {
    @TempDir Path directory;
    @Test void cancelledAndWrongHashDownloadsLeaveNoLaunchableFileThenRetrySucceeds() throws Exception {
        var software = Catalog.load().software().stream().filter(s -> s.id().equals("7zip.7zip")).findFirst().orElseThrow();
        var installer = software.installers().stream().filter(i -> i.architecture().equals("x64") && i.type().equals("exe")).findFirst().orElseThrow();
        AtomicBoolean cancel = new AtomicBoolean();
        assertThrows(IOException.class, () -> DownloadUtil.download(software, installer, directory, cancel::get, p -> cancel.set(true)));
        try (var files = Files.list(directory)) { assertEquals(0, files.count()); }
        var wrong = new Catalog.Installer(installer.architecture(), installer.scope(), installer.type(), installer.url(), "0".repeat(64), installer.hashSource());
        IOException error = assertThrows(IOException.class, () -> DownloadUtil.download(software, wrong, directory, () -> false, p -> {}));
        assertTrue(error.getMessage().contains("SHA-256"));
        try (var files = Files.list(directory)) { assertEquals(0, files.count()); }
        var result = DownloadUtil.download(software, installer, directory, () -> false, p -> {});
        assertEquals(installer.sha256(), result.sha256());
        assertTrue(result.file().getFileName().toString().startsWith("clean-download-"));
        assertFalse(result.file().getFileName().toString().contains("7z2606"));
    }
}
