package me.visoxd.customhandmodel.updater;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.visoxd.customhandmodel.CustomHandModel;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Silent background auto-updater that checks GitHub Releases for newer versions
 * matching the active Minecraft version, downloads the release jar, and applies
 * the swap immediately (directly on POSIX, or via an immediately-launched
 * pure-Java PID watcher on Windows — without JVM shutdown hooks).
 */
public final class AutoUpdater {
    /**
     * Placeholder GitHub repository in "owner/repo" format.
     * Replace this with the actual repository before distributing.
     */
    public static final String GITHUB_REPO = "j4top/chm";

    private static final String RELEASES_API_URL = "https://api.github.com/repos/%s/releases/latest";
    private static final AtomicBoolean STARTED = new AtomicBoolean(false);
    private static final AtomicBoolean SWAP_SCHEDULED = new AtomicBoolean(false);

    private AutoUpdater() {
    }

    /**
     * Starts the background update check on a daemon thread once per session.
     */
    public static void checkInBackground() {
        if (!STARTED.compareAndSet(false, true)) {
            return;
        }
        if (isPlaceholderRepo(GITHUB_REPO)) {
            return;
        }

        Thread worker = new Thread(AutoUpdater::runUpdateCheck, "CustomHandModel-AutoUpdater");
        worker.setDaemon(true);
        worker.setPriority(Thread.MIN_PRIORITY);
        worker.start();
    }

    private static boolean isPlaceholderRepo(String repo) {
        return repo == null || repo.isBlank() || "OWNER/REPO".equals(repo) || !repo.contains("/");
    }

    private static void runUpdateCheck() {
        try {
            Optional<ModContainer> modOpt = FabricLoader.getInstance().getModContainer(CustomHandModel.MOD_ID);
            if (modOpt.isEmpty()) {
                return;
            }

            ModContainer mod = modOpt.get();
            Path currentJar = resolveModJarPath(mod).orElse(null);
            if (currentJar == null) {
                // Running from exploded classes (e.g. IDE dev environment); skip self-update.
                return;
            }

            String currentVersion = mod.getMetadata().getVersion().getFriendlyString();
            String mcVersion = FabricLoader.getInstance()
                    .getModContainer("minecraft")
                    .map(mc -> mc.getMetadata().getVersion().getFriendlyString())
                    .orElse("");

            Path updatesDir = FabricLoader.getInstance().getConfigDir()
                    .resolve(CustomHandModel.MOD_ID)
                    .resolve("updates");

            // Check if a newer update jar was already staged (e.g., if the PC lost power before swapping),
            // and clean up any stale jars that are no longer newer than the running version.
            Path pendingStagedJar = cleanupAndFindPendingUpdate(updatesDir, currentVersion);

            Path stagedJar = tryDownloadLatestRelease(updatesDir, currentVersion, mcVersion);
            if (stagedJar == null) {
                stagedJar = pendingStagedJar;
            } else if (pendingStagedJar != null && !pendingStagedJar.equals(stagedJar)) {
                Files.deleteIfExists(pendingStagedJar);
            }

            if (stagedJar == null || !Files.exists(stagedJar)) {
                return;
            }

            Path targetJar = currentJar.getParent().resolve(stagedJar.getFileName().toString());
            applyUpdate(currentJar, stagedJar, targetJar);
        } catch (Exception e) {
            CustomHandModel.LOGGER.debug("Background update check failed", e);
        }
    }

    private static Path tryDownloadLatestRelease(Path updatesDir, String currentVersion, String mcVersion) {
        try {
            HttpClient client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(String.format(Locale.ROOT, RELEASES_API_URL, GITHUB_REPO)))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "CustomHandModel-AutoUpdater")
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return null;
            }

            JsonObject release = JsonParser.parseString(response.body()).getAsJsonObject();
            if (release.has("draft") && release.get("draft").getAsBoolean()) {
                return null;
            }

            String tagName = release.has("tag_name") ? release.get("tag_name").getAsString() : "";
            if (!isNewerVersion(tagName, currentVersion)) {
                return null;
            }

            JsonArray assets = release.has("assets") && release.get("assets").isJsonArray()
                    ? release.getAsJsonArray("assets")
                    : null;
            if (assets == null) {
                return null;
            }

            ReleaseAsset asset = findMatchingAsset(assets, mcVersion);
            if (asset == null) {
                return null;
            }

            Files.createDirectories(updatesDir);
            Path stagedJar = updatesDir.resolve(asset.name());
            Path partFile = updatesDir.resolve(asset.name() + ".part");

            if (!downloadAndVerifyJar(client, asset.downloadUrl(), partFile, stagedJar)) {
                Files.deleteIfExists(partFile);
                Files.deleteIfExists(stagedJar);
                return null;
            }

            return stagedJar;
        } catch (Exception e) {
            CustomHandModel.LOGGER.debug("Failed to fetch latest GitHub release", e);
            return null;
        }
    }

    private static Optional<Path> resolveModJarPath(ModContainer mod) {
        ModOrigin origin = mod.getOrigin();
        if (origin.getKind() != ModOrigin.Kind.PATH) {
            return Optional.empty();
        }
        for (Path path : origin.getPaths()) {
            if (Files.isRegularFile(path) && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")) {
                return Optional.of(path.toAbsolutePath());
            }
        }
        return Optional.empty();
    }

    private static ReleaseAsset findMatchingAsset(JsonArray assets, String mcVersion) {
        Pattern mcPattern = mcVersion.isEmpty()
                ? null
                : Pattern.compile("(^|[^0-9])" + Pattern.quote(mcVersion) + "([^0-9]|$)");

        for (JsonElement element : assets) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject obj = element.getAsJsonObject();
            if (!obj.has("name") || !obj.has("browser_download_url")) {
                continue;
            }
            String name = obj.get("name").getAsString();
            String lower = name.toLowerCase(Locale.ROOT);
            if (!lower.endsWith(".jar")
                    || lower.endsWith("-sources.jar")
                    || lower.endsWith("-dev.jar")
                    || lower.endsWith("-javadoc.jar")) {
                continue;
            }

            if (mcPattern == null || mcPattern.matcher(name).find()) {
                return new ReleaseAsset(name, obj.get("browser_download_url").getAsString());
            }
        }
        return null;
    }

    private static boolean downloadAndVerifyJar(HttpClient client, String url, Path partFile, Path stagedJar)
            throws IOException, InterruptedException {
        HttpRequest downloadReq = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .header("User-Agent", "CustomHandModel-AutoUpdater")
                .GET()
                .build();

        HttpResponse<InputStream> response = client.send(downloadReq, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) {
            return false;
        }

        try (InputStream in = response.body()) {
            Files.copy(in, partFile, StandardCopyOption.REPLACE_EXISTING);
        }

        if (Files.size(partFile) == 0 || !isValidUpdateJar(partFile)) {
            return false;
        }

        Files.move(partFile, stagedJar, StandardCopyOption.REPLACE_EXISTING);
        return true;
    }

    private static boolean isValidUpdateJar(Path jarPath) {
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            return zip.getEntry("fabric.mod.json") != null
                    && zip.getEntry("me/visoxd/customhandmodel/updater/ModJarSwapper.class") != null;
        } catch (IOException e) {
            return false;
        }
    }

    private static String readJarModVersion(Path jarPath) {
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            ZipEntry entry = zip.getEntry("fabric.mod.json");
            if (entry == null) {
                return null;
            }
            try (InputStreamReader reader = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
                JsonObject meta = JsonParser.parseReader(reader).getAsJsonObject();
                return meta.has("version") ? meta.get("version").getAsString() : null;
            }
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Removes stale files in {@code updatesDir} and returns the newest valid staged jar
     * if one is still newer than {@code currentVersion}.
     */
    private static Path cleanupAndFindPendingUpdate(Path updatesDir, String currentVersion) {
        if (!Files.isDirectory(updatesDir)) {
            return null;
        }
        Path bestJar = null;
        String bestVersion = currentVersion;

        try (Stream<Path> files = Files.list(updatesDir)) {
            for (Path path : files.toList()) {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                if (!Files.isRegularFile(path) || !name.endsWith(".jar") || !isValidUpdateJar(path)) {
                    Files.deleteIfExists(path);
                    continue;
                }
                String jarVersion = readJarModVersion(path);
                if (isNewerVersion(jarVersion, bestVersion)) {
                    if (bestJar != null) {
                        Files.deleteIfExists(bestJar);
                    }
                    bestJar = path;
                    bestVersion = jarVersion;
                } else {
                    Files.deleteIfExists(path);
                }
            }
        } catch (IOException ignored) {
        }
        return bestJar;
    }

    /**
     * Applies the update without relying on JVM shutdown hooks:
     * 1. Attempts direct replacement immediately (succeeds directly on Linux/macOS).
     * 2. If the OS holds a file lock on the active jar (Windows), immediately launches
     *    the lightweight pure-Java {@link ModJarSwapper} watcher on the current PID so
     *    the swap runs as soon as the game process terminates (even on crash or force-kill).
     */
    private static void applyUpdate(Path currentJar, Path stagedJar, Path targetJar) {
        if (!SWAP_SCHEDULED.compareAndSet(false, true)) {
            return;
        }

        // Fast path: POSIX allows unlinking an open jar directly while the JVM continues using the open fd.
        try {
            Files.delete(currentJar);
            Files.move(stagedJar, targetJar, StandardCopyOption.REPLACE_EXISTING);
            return;
        } catch (IOException ignored) {
            // Expected on Windows where open jars are locked by the JVM.
        }

        // Windows path: launch the lightweight pure-Java watcher immediately (no shutdown hook).
        try {
            String javaBin = resolveJavaExecutable();
            if (javaBin == null) {
                return;
            }
            long pid = ProcessHandle.current().pid();
            new ProcessBuilder(
                    javaBin,
                    "-Xms4m",
                    "-Xmx16m",
                    "-XX:TieredStopAtLevel=1",
                    "-cp", stagedJar.toAbsolutePath().toString(),
                    ModJarSwapper.class.getName(),
                    String.valueOf(pid),
                    currentJar.toAbsolutePath().toString(),
                    stagedJar.toAbsolutePath().toString(),
                    targetJar.toAbsolutePath().toString()
            )
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
        } catch (Exception e) {
            CustomHandModel.LOGGER.debug("Failed to launch mod swapper watcher", e);
        }
    }

    private static String resolveJavaExecutable() {
        String javaHome = System.getProperty("java.home");
        if (javaHome == null || javaHome.isBlank()) {
            return null;
        }
        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        Path bin = Path.of(javaHome, "bin");
        if (windows) {
            Path javaw = bin.resolve("javaw.exe");
            if (Files.isExecutable(javaw)) {
                return javaw.toAbsolutePath().toString();
            }
            Path java = bin.resolve("java.exe");
            return Files.isExecutable(java) ? java.toAbsolutePath().toString() : null;
        }
        Path java = bin.resolve("java");
        return Files.isExecutable(java) ? java.toAbsolutePath().toString() : null;
    }

    static boolean isNewerVersion(String latestRaw, String currentRaw) {
        if (latestRaw == null || latestRaw.isBlank() || currentRaw == null || currentRaw.isBlank()) {
            return false;
        }
        String latest = normalizeVersion(latestRaw);
        String current = normalizeVersion(currentRaw);
        if (latest.isEmpty() || current.isEmpty()) {
            return false;
        }

        String[] latestParts = latest.split("\\.");
        String[] currentParts = current.split("\\.");
        int max = Math.max(latestParts.length, currentParts.length);

        for (int i = 0; i < max; i++) {
            int l = i < latestParts.length ? parseNumericPrefix(latestParts[i]) : 0;
            int c = i < currentParts.length ? parseNumericPrefix(currentParts[i]) : 0;
            if (l != c) {
                return l > c;
            }
        }
        return false;
    }

    private static String normalizeVersion(String version) {
        String v = version.trim();
        if (v.startsWith("v") || v.startsWith("V")) {
            v = v.substring(1);
        }
        int plusIdx = v.indexOf('+');
        if (plusIdx >= 0) {
            v = v.substring(0, plusIdx);
        }
        int dashIdx = v.indexOf('-');
        if (dashIdx >= 0) {
            v = v.substring(0, dashIdx);
        }
        return v;
    }

    private static int parseNumericPrefix(String part) {
        int i = 0;
        while (i < part.length() && Character.isDigit(part.charAt(i))) {
            i++;
        }
        if (i == 0) {
            return 0;
        }
        try {
            return Integer.parseInt(part.substring(0, i));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private record ReleaseAsset(String name, String downloadUrl) {
    }
}
