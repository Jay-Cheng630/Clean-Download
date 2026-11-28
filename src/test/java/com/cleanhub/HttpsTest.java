package com.cleanhub;

import com.sun.net.httpserver.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import javax.net.ssl.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class HttpsTest {
    @TempDir Path directory;
    @Test void actualDownloadClientRejectsUntrustedHttpsCertificate() throws Exception {
        Path store = directory.resolve("test-only.p12");
        // A generated, ephemeral test credential. Never installed into any trust store or committed.
        String passphrase = "test-only-not-a-real-secret";
        String executable = System.getProperty("os.name").startsWith("Windows") ? "keytool.exe" : "keytool";
        Process keytool = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", executable).toString(),
                "-genkeypair", "-alias", "test", "-keyalg", "RSA", "-keysize", "2048", "-validity", "1",
                "-dname", "CN=localhost", "-storetype", "PKCS12", "-keystore", store.toString(), "-storepass", passphrase,
                "-noprompt").redirectErrorStream(true).redirectOutput(directory.resolve("keytool.log").toFile()).start();
        try { assertTrue(keytool.waitFor(20, TimeUnit.SECONDS)); assertEquals(0, keytool.exitValue()); }
        finally { if (keytool.isAlive()) keytool.destroyForcibly(); }
        KeyStore keys = KeyStore.getInstance("PKCS12");
        try (var input = Files.newInputStream(store)) { keys.load(input, passphrase.toCharArray()); }
        KeyManagerFactory factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()); factory.init(keys, passphrase.toCharArray());
        SSLContext context = SSLContext.getInstance("TLS"); context.init(factory.getKeyManagers(), null, null);
        HttpsServer server = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(context));
        server.createContext("/", exchange -> { exchange.sendResponseHeaders(200, -1); exchange.close(); });
        server.start();
        try {
            URI uri = URI.create("https://localhost:" + server.getAddress().getPort() + "/");
            assertThrows(SSLHandshakeException.class, () -> DownloadUtil.client().send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).GET().build(), HttpResponse.BodyHandlers.discarding()));
            assertEquals(HttpClient.Redirect.NEVER, DownloadUtil.client().followRedirects());
        } finally { server.stop(0); }
    }
}
