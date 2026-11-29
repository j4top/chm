package me.visoxd.customhandmodel.updater;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Standalone pure-Java watcher invoked immediately after an update is downloaded
 * via {@code javaw -cp <stagedJar>}.
 * <p>
 * Blocks on the OS process handle of the running game JVM ({@link ProcessHandle#onExit()})
 * with zero polling and no shutdown-hook dependency, so the swap succeeds whether the game
 * closes normally, crashes, or is force-killed.
 * <p>
 * Must only depend on standard JDK classes.
 */
public final class ModJarSwapper {
    private ModJarSwapper() {
    }

    public static void main(String[] args) {
        if (args.length < 4) {
            return;
        }

        long pid;
        try {
            pid = Long.parseLong(args[0]);
        } catch (NumberFormatException e) {
            return;
        }

        Path oldJar = Path.of(args[1]);
        Path stagedJar = Path.of(args[2]);
        Path targetJar = Path.of(args[3]);

        // Block on the OS process handle until the game JVM terminates (normal exit, crash, or kill).
        ProcessHandle.of(pid).ifPresent(handle -> {
            try {
                handle.onExit().join();
            } catch (Exception ignored) {
            }
        });

        // Retry briefly in case Windows takes a few milliseconds to release the file handle after exit.
        for (int attempt = 0; attempt < 40; attempt++) {
            try {
                Files.deleteIfExists(oldJar);
                if (!Files.exists(oldJar)) {
                    break;
                }
            } catch (Exception ignored) {
            }
            try {
                Thread.sleep(250);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }

        if (Files.exists(oldJar) || !Files.exists(stagedJar)) {
            return;
        }

        try {
            Files.copy(stagedJar, targetJar, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ignored) {
        }
    }
}
