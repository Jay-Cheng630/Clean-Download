package com.cleanhub;

import java.nio.file.*;
import java.util.*;

/** Explicit opt-in integration tool. Downloads and verifies, NEVER starts an installer. */
public final class DownloadProbe {
    public static void main(String[] args) throws Exception {
        if (args.length > 3 && args[3].equals("ui")) {
            MainApp.main(new String[0]);
            javax.swing.SwingUtilities.invokeAndWait(() -> { });
        }
        try { run(args); }
        finally { javax.swing.SwingUtilities.invokeAndWait(() -> { for (java.awt.Frame frame : java.awt.Frame.getFrames()) frame.dispose(); }); }
    }
    private static void run(String[] args) throws Exception {
        Catalog catalog = Catalog.load();
        var s = catalog.software().stream().filter(v -> v.id().equals(args[0])).findFirst().orElseThrow();
        var matches = s.installers().stream().filter(i -> i.architecture().equals("x64") && i.scope().equals(args[1]) && i.type().equals(args[2])).toList();
        if (matches.size() != 1) throw new IllegalArgumentException("Explicit installer choice is not unique");
        var installer = matches.get(0);
        long[] last = {0}, memory = {0};
        var result = DownloadUtil.download(s, installer, Path.of("target/download-tests"), () -> false, p -> {
            memory[0] = Math.max(memory[0], Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory());
            if (System.nanoTime() - last[0] > 1_000_000_000L) { System.out.println(p.bytes() + "/" + p.total()); last[0] = System.nanoTime(); }
        });
        WindowsVerifier.markAttachment(result.file(), java.net.URI.create(installer.url()));
        var signature = WindowsVerifier.verify(result.file(), s.signerNames());
        System.out.println("FILE=" + result.file() + "\nHASH=" + result.sha256() + "\nSIGNATURE=" + signature + "\nPEAK_JAVA_HEAP_BYTES=" + memory[0]);
        System.out.println("INSTALLER WAS NOT EXECUTED");
    }
}
