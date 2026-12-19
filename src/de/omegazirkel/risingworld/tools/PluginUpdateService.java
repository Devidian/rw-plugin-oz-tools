package de.omegazirkel.risingworld.tools;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.jar.JarFile;
import java.util.Map;
import java.util.Set;
import java.sql.Connection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import de.omegazirkel.risingworld.OZTools;
import net.risingworld.api.Plugin;

/** Bounded public-GitHub release checks. Package installation deliberately uses
 * the same allow-list decision as checking and is only exposed to admins. */
public final class PluginUpdateService implements AutoCloseable {
    public static final String TOOLS_NAME = "OZ - Tools";
    public enum State { UNKNOWN, CURRENT, UPDATE_AVAILABLE, NOT_INSTALLED, INSTALLING, UNINSTALLING, ERROR }
    public record Result(String installedVersion, String latestVersion, String releaseUrl, String releaseNotes,
            State state, long checkedAtEpochMillis) { }
    /** Runtime metadata for installed plugins, including plugins not built on OZ Tools. */
    public record InstalledPlugin(String name, String version, boolean external, boolean hasGitHubReleaseWebsite) { }
    private record ReleaseInfo(String version, String url, String notes) { }
    record CatalogEntry(String repository, String directory, String archive, String jar) {
        boolean external() { return archive != null; }
    }

    private static final String GITHUB_API_PREFIX = "https://api.github.com/repos/";
    private static final URI REMOTE_CATALOG_URI = URI.create(
            "https://raw.githubusercontent.com/Devidian/rw-plugin-oz-tools/main/src/main/resources/plugin-catalog.json");
    private static final int MAX_CATALOG_BYTES = 64 * 1024;
    private static volatile Map<String, CatalogEntry> catalog = Map.of();
    private static volatile String bundledCatalogError;
    private static final String GITHUB_RATE_LIMIT_RESET_HEADER = "X-RateLimit-Reset";
    private static final String GITHUB_RATE_LIMIT_REMAINING_HEADER = "X-RateLimit-Remaining";
    private final OZTools tools;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(new DiagnosticThreadFactory(
            "OZ Tools", "public GitHub plugin release checks", "OZ-Plugin-Updates", true,
            message -> OZTools.logger().debug(message)));
    private volatile Map<String, Result> results = Map.of();
    private final AtomicBoolean checkQueued = new AtomicBoolean();
    private final PluginUpdateStore store;
    private volatile long githubRateLimitResetEpochMillis;

    public PluginUpdateService(OZTools tools, Connection connection) {
        this.tools = tools;
        if (!ensureBundledCatalog()) {
            OZTools.logger().error("Could not load bundled trusted plugin catalogue; remote checks remain available: "
                    + bundledCatalogError);
        }
        this.store = new PluginUpdateStore(connection);
        var cached = store.load();
        for (Plugin plugin : tools.getAllPlugins()) {
            cached.computeIfPresent(plugin.getDescription("name"),
                    (name, result) -> reconcileInstalled(result, plugin.getDescription("version")));
        }
        this.results = Collections.unmodifiableMap(cached);
        try {
            catalog = startupCatalog(store, bundledDocument(), message -> OZTools.logger().warn(message));
        } catch (IOException ex) {
            OZTools.logger().warn("Ignoring invalid plugin catalogue cache: " + ex.getMessage());
        }
    }

    static Result reconcileInstalled(Result cached, String version) {
        if (version == null || version.isBlank() || cached.latestVersion().isBlank()
                || cached.state() == State.ERROR || cached.state() == State.UNKNOWN) return cached;
        State state;
        try {
            state = compare(cached.latestVersion(), version) > 0 ? State.UPDATE_AVAILABLE : State.CURRENT;
        } catch (NumberFormatException invalidComponent) {
            // A third-party version must never prevent Tools from starting.
            return cached;
        }
        return new Result(version, cached.latestVersion(), cached.releaseUrl(), cached.releaseNotes(),
                state, cached.checkedAtEpochMillis());
    }

    public Map<String, Result> results() { return results; }

    /** True while GitHub has instructed this server to wait before another API request. */
    public boolean isGitHubRateLimited() {
        return githubRateLimitResetEpochMillis > System.currentTimeMillis();
    }

    public long githubRateLimitResetEpochMillis() { return githubRateLimitResetEpochMillis; }

    /**
     * Returns runtime descriptors keyed by exact plugin name. A registered
     * settings panel does not determine catalogue membership or update trust.
     */
    public Map<String, InstalledPlugin> installedPlugins(Set<String> registeredPluginNames) {
        ensureBundledCatalog();
        Map<String, InstalledPlugin> installed = new LinkedHashMap<>();
        for (Plugin plugin : tools.getAllPlugins()) {
            String name = plugin.getDescription("name");
            if (name == null || name.isBlank()) continue;
            String version = plugin.getDescription("version");
            CatalogEntry entry = catalog.get(name);
            boolean external = entry == null || entry.external();
            installed.put(name, new InstalledPlugin(name, version == null ? "" : version, external,
                    entry != null || repositoryFrom(plugin.getDescription("website")) != null));
        }
        return Collections.unmodifiableMap(installed);
    }

    /** Records a successfully staged package as current before its plugin reload starts. */
    public void markInstalledLatest(String pluginName) {
        Result result = results.get(pluginName);
        if (result == null) return;
        updateResult(pluginName, new Result(result.latestVersion(), result.latestVersion(), result.releaseUrl(),
                result.releaseNotes(), State.CURRENT, result.checkedAtEpochMillis()));
    }

    public void checkAsync() { checkAsync(null, null, null); }

    public void checkAsync(Consumer<String> checkedPlugin, Consumer<String> resultUpdated, Consumer<Boolean> completed) {
        if (!checkQueued.compareAndSet(false, true)) return;
        executor.execute(() -> {
            try {
                if (isGitHubRateLimited()) {
                    if (completed != null) completed.accept(false);
                    return;
                }
                checkInstalled(checkedPlugin, resultUpdated, completed);
            } finally {
                checkQueued.set(false);
            }
        });
    }

    /** Detects the server operating system, independently of the player client. */
    public static boolean isInstallationSupported(boolean alreadyInstalled) {
        return isInstallationSupported(System.getProperty("os.name", ""), alreadyInstalled,
                PluginSettings.getInstance().allowWindowsUpdate);
    }

    static boolean isInstallationSupported(String osName, boolean alreadyInstalled) {
        return isInstallationSupported(osName, alreadyInstalled, false);
    }

    static boolean isInstallationSupported(String osName, boolean alreadyInstalled, boolean allowWindowsUpdate) {
        return !alreadyInstalled || allowWindowsUpdate
                || !osName.toLowerCase(java.util.Locale.ROOT).startsWith("windows");
    }

    /** Called only after an administrator has confirmed the UI action. */
    public void installLatestAsync(String pluginName, Runnable onSuccess, Consumer<String> onFailure) {
        if (pluginName == null || pluginName.isBlank()) return;
        boolean alreadyInstalled = tools.getAllPlugins().stream()
                .anyMatch(plugin -> pluginName.equals(plugin.getDescription("name")));
        if (!isInstallationSupported(alreadyInstalled)) {
            if (onFailure != null) onFailure.accept("unsupported-windows");
            return;
        }
        Result previous = results.get(pluginName);
        if (previous != null) {
            updateResult(pluginName, new Result(previous.installedVersion(), previous.latestVersion(), previous.releaseUrl(),
                    previous.releaseNotes(), State.INSTALLING, previous.checkedAtEpochMillis()));
        }
        executor.execute(() -> installLatest(pluginName, onSuccess, onFailure, previous));
    }

    /** Reinstalls the checked public release using the same data-preserving
     * replacement path as an update. */
    public void reinstallLatestAsync(String pluginName, Runnable onSuccess, Consumer<String> onFailure) {
        installLatestAsync(pluginName, onSuccess, onFailure);
    }

    /** Moves a compatible installed plugin to a hidden rollback directory;
     * the caller reloads plugins only after this operation succeeds. */
    public void uninstallAsync(String pluginName, Runnable onSuccess, Consumer<String> onFailure) {
        if (pluginName == null || pluginName.isBlank()) return;
        Result previous = results.get(pluginName);
        if (previous != null) {
            updateResult(pluginName, new Result(previous.installedVersion(), previous.latestVersion(), previous.releaseUrl(),
                    previous.releaseNotes(), State.UNINSTALLING, previous.checkedAtEpochMillis()));
        }
        executor.execute(() -> uninstall(pluginName, onSuccess, onFailure, previous));
    }

    private void installLatest(String pluginName, Runnable onSuccess, Consumer<String> onFailure, Result previous) {
        refreshCatalog();
        Plugin plugin = null;
        for (Plugin candidate : tools.getAllPlugins()) {
            if (pluginName.equals(candidate.getDescription("name"))) { plugin = candidate; break; }
        }
        CatalogEntry catalogEntry = catalog.get(pluginName);
        if (plugin == null && catalogEntry == null) {
            failInstallation(pluginName, previous, onFailure, "unknown-plugin");
            return;
        }
        String repository = catalogEntry != null ? catalogEntry.repository()
                : repositoryFrom(plugin.getDescription("website"));
        if (!isTrustedRepository(pluginName, repository)) {
            failInstallation(pluginName, previous, onFailure, "untrusted-release-source");
            return;
        }
        try {
            Path target = plugin == null ? Path.of(tools.getPath()).toAbsolutePath().normalize().getParent()
                    .resolve(catalogEntry.directory())
                    : Path.of(plugin.getPath()).toAbsolutePath().normalize();
            if (!isInstallationSupported(plugin != null || Files.exists(target))) {
                failInstallation(pluginName, previous, onFailure, "unsupported-windows");
                return;
            }
            JsonObject release = releaseJson(repository);
            String assetUrl = selectZipAsset(release, catalogEntry == null ? null : catalogEntry.archive());
            Path parent = target.getParent();
            if (parent == null || !Files.isDirectory(parent)) throw new IOException("Invalid plugin path: " + target);
            Path staging = Files.createTempDirectory(parent, ".oz-update-");
            Path backup = staging.resolve("backup");
            boolean committed = false;
            try {
                Path archive = staging.resolve("release.zip");
                download(assetUrl, archive);
                PluginUpdateFiles files = new PluginUpdateFiles();
                List<Path> installed = Files.notExists(target, java.nio.file.LinkOption.NOFOLLOW_LINKS)
                        ? List.of() : files.scan(target, true);
                Path extracted = staging.resolve("content");
                Path source = files.extract(archive, extracted, catalogEntry != null && catalogEntry.external());
                Files.delete(archive);
                if (TOOLS_NAME.equals(pluginName)) {
                    String version = release.get("tag_name").getAsString().replaceFirst("^[vV]", "");
                    if (previous != null && previous.state() == State.UPDATE_AVAILABLE
                            && !version.equals(previous.latestVersion())) {
                        throw new IOException("Tools release changed since update check");
                    }
                    validateDescriptor(source.resolve("OZTools.jar"), pluginName, version);
                }
                if (catalogEntry != null && catalogEntry.external()) {
                    validateExternalPackage(extracted, source, catalogEntry, pluginName, release.get("tag_name").getAsString());
                }
                try (var paths = Files.walk(source)) {
                    if (paths.filter(Files::isRegularFile).noneMatch(path -> path.getFileName().toString().endsWith(".jar"))) {
                        throw new IOException("Release contains no plugin JAR");
                    }
                }
                files.prepareParents(source);
                preserveLocalFiles(target, source, installed);
                if (usesWindowsInPlaceUpdate(target)) {
                    replaceInPlace(target, source, backup, files);
                } else {
                    files.replaceAtomically(target, source, backup);
                }
                committed = true;
                if (onSuccess != null) onSuccess.run();
            } finally {
                try {
                    // A failed rollback may leave the only copy of local data in staging.
                    if (committed || Files.notExists(backup)) deleteTree(staging);
                    else OZTools.logger().error("Plugin update recovery data retained at " + staging);
                } catch (IOException cleanupFailure) {
                    OZTools.logger().warn("Could not clean plugin update staging directory " + staging + ": "
                            + cleanupFailure.getMessage());
                }
            }
        } catch (Exception ex) {
            if (previous != null) updateResult(pluginName, previous);
            OZTools.logger().error("Plugin installation failed for " + pluginName + ": " + ex.getMessage());
            if (onFailure != null) onFailure.accept(ex.getMessage());
        }
    }

    private void failInstallation(String pluginName, Result previous, Consumer<String> onFailure, String reason) {
        if (previous != null) updateResult(pluginName, previous);
        OZTools.logger().warn("Plugin installation rejected: " + reason + " for " + pluginName);
        if (onFailure != null) onFailure.accept(reason);
    }

    private void uninstall(String pluginName, Runnable onSuccess, Consumer<String> onFailure, Result previous) {
        refreshCatalog();
        Plugin plugin = tools.getAllPlugins().stream()
                .filter(candidate -> pluginName.equals(candidate.getDescription("name"))).findFirst().orElse(null);
        if (plugin == null) {
            failInstallation(pluginName, previous, onFailure, "unknown-plugin");
            return;
        }
        CatalogEntry catalogEntry = catalog.get(pluginName);
        String repository = catalogEntry != null ? catalogEntry.repository()
                : repositoryFrom(plugin.getDescription("website"));
        if (!isTrustedRepository(pluginName, repository)) {
            failInstallation(pluginName, previous, onFailure, "untrusted-release-source");
            return;
        }
        try {
            Path target = Path.of(plugin.getPath()).toAbsolutePath().normalize();
            if (!isInstallationSupported(true)) {
                failInstallation(pluginName, previous, onFailure, "unsupported-windows");
                return;
            }
            Path parent = target.getParent();
            if (parent == null || !Files.isDirectory(parent)) throw new IOException("Invalid plugin path: " + target);
            moveToUninstalled(target, parent.resolve(".oz-uninstalled"));
            if (previous != null) {
                updateResult(pluginName, new Result("N/A", previous.latestVersion(), previous.releaseUrl(),
                        previous.releaseNotes(), State.NOT_INSTALLED, previous.checkedAtEpochMillis()));
            }
            if (onSuccess != null) onSuccess.run();
        } catch (Exception ex) {
            if (previous != null) updateResult(pluginName, previous);
            OZTools.logger().error("Plugin uninstall failed for " + pluginName + ": " + ex.getMessage());
            if (onFailure != null) onFailure.accept(ex.getMessage());
        }
    }

    static Path moveToUninstalled(Path target, Path rollbackRoot) throws IOException {
        Path installed = target.toAbsolutePath().normalize();
        Path parent = installed.getParent();
        Path rollback = rollbackRoot.toAbsolutePath().normalize();
        if (parent == null || !Files.isDirectory(installed) || !rollback.getParent().equals(parent)) {
            throw new IOException("Invalid plugin uninstall path: " + target);
        }
        Files.createDirectories(rollback);
        String directoryName = installed.getFileName().toString();
        Path destination = rollback.resolve(directoryName + "-" + System.currentTimeMillis()).normalize();
        if (!destination.startsWith(rollback)) throw new IOException("Invalid uninstall rollback path");
        try {
            return Files.move(installed, destination, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
            return Files.move(installed, destination);
        }
    }

    static void preserveLocalFiles(Path installedPlugin, Path replacementPlugin) throws IOException {
        preserveLocalFiles(installedPlugin, replacementPlugin, new PluginUpdateFiles().scan(installedPlugin, true));
    }

    private static void preserveLocalFiles(Path installedPlugin, Path replacementPlugin, List<Path> entries)
            throws IOException {
        boolean toolsPackage = Files.isRegularFile(replacementPlugin.resolve("OZTools.jar"));
        for (Path file : entries) {
            if (!Files.isRegularFile(file, java.nio.file.LinkOption.NOFOLLOW_LINKS)) continue;
            Path relative = installedPlugin.relativize(file);
            // The release owns lib/*.jar. Mixing dependency versions can abort plugin loading.
            if (toolsPackage && relative.getNameCount() == 2 && relative.startsWith("lib")
                    && relative.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar")) continue;
            Path destination = replacementPlugin.resolve(relative);
            if (!isPersistentPluginFile(relative) && Files.exists(destination)) continue;
            Files.createDirectories(destination.getParent());
            Files.copy(file, destination, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
        }
    }

    private static boolean isPersistentPluginFile(Path relative) {
        // Translation catalogues are package resources. Preserving them would
        // silently retain stale player-facing text after a plugin update.
        if (relative.getNameCount() > 1) {
            String directory = relative.getName(0).toString();
            if ("i18n".equals(directory)) return false;
            if ("themes".equals(directory)) return true;
        }
        String name = relative.getFileName().toString();
        return (name.endsWith(".json") && !name.endsWith(".default.json"))
                || name.endsWith(".db") || name.endsWith(".db-wal") || name.endsWith(".db-shm");
    }

    /**
     * Windows does not reliably allow a directory containing loaded plugin
     * files to be renamed. The opt-in path therefore backs up and replaces
     * individual files instead. A failed copy restores the original tree
     * before reporting the installation failure.
     */
    static void replaceInPlace(Path target, Path source, Path backup) throws IOException {
        PluginUpdateFiles files = new PluginUpdateFiles();
        files.scan(target, true);
        replaceInPlace(target, source, backup, files);
    }

    private static void replaceInPlace(Path target, Path source, Path backup, PluginUpdateFiles files) throws IOException {
        copyTree(target, backup, true, files);
        try {
            copyTree(source, target, true, files);
            deleteFilesMissingFrom(target, source, true, files);
        } catch (IOException updateFailure) {
            try {
                copyTree(backup, target, false, files);
                deleteFilesMissingFrom(target, backup, true, files);
            } catch (IOException rollbackFailure) {
                updateFailure.addSuppressed(rollbackFailure);
            }
            throw updateFailure;
        }
        try {
            deleteTree(backup);
        } catch (IOException cleanupFailure) {
            OZTools.logger().warn("Plugin update completed but could not remove Windows backup " + backup + ": "
                    + cleanupFailure.getMessage());
        }
    }

    private static boolean usesWindowsInPlaceUpdate(Path target) {
        return Files.exists(target) && PluginSettings.getInstance().allowWindowsUpdate
                && System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows");
    }

    private static void copyTree(Path source, Path target, boolean skipPersistentFiles, PluginUpdateFiles files) throws IOException {
        for (Path entry : files.scan(source, false)) {
            Path relative = source.relativize(entry);
            if (skipPersistentFiles && Files.isRegularFile(entry) && isPersistentPluginFile(relative)) continue;
            Path destination = target.resolve(relative);
            if (Files.isDirectory(entry)) Files.createDirectories(destination);
            else {
                Files.createDirectories(destination.getParent());
                Files.copy(entry, destination, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.COPY_ATTRIBUTES);
            }
        }
    }

    private static void deleteFilesMissingFrom(Path target, Path reference, boolean skipPersistentFiles, PluginUpdateFiles files) throws IOException {
        for (Path entry : files.scan(target, false).reversed()) {
            if (entry.equals(target)) continue;
            Path relative = target.relativize(entry);
            if (skipPersistentFiles && Files.isRegularFile(entry) && isPersistentPluginFile(relative)) continue;
            if (Files.exists(reference.resolve(relative))) continue;
            if (Files.isDirectory(entry)) {
                try {
                    Files.delete(entry);
                } catch (java.nio.file.DirectoryNotEmptyException ignored) {
                    // The directory contains preserved data and must remain.
                }
            } else {
                Files.delete(entry);
            }
        }
    }

    static String selectZipAsset(JsonObject release) throws IOException {
        return selectZipAsset(release, null);
    }

    static String selectZipAsset(JsonObject release, String archive) throws IOException {
        if (release == null || !release.has("assets") || !release.get("assets").isJsonArray()) {
            throw new IOException("Release contains no assets");
        }
        return release.getAsJsonArray("assets").asList().stream()
                .filter(element -> element.isJsonObject())
                .map(element -> element.getAsJsonObject())
                .filter(asset -> asset.has("name") && asset.has("browser_download_url")
                        && (archive == null ? asset.get("name").getAsString().endsWith(".zip")
                                : archive.equals(asset.get("name").getAsString())))
                .map(asset -> asset.get("browser_download_url").getAsString())
                .findFirst().orElseThrow(() -> new IOException("No ZIP release asset"));
    }

    private void updateResult(String pluginName, Result result) {
        Map<String, Result> updated = new LinkedHashMap<>(results);
        updated.put(pluginName, result);
        results = Collections.unmodifiableMap(updated);
        store.save(pluginName, result);
    }

    private ReleaseInfo release(String repository) throws Exception {
        HttpResponse<String> response = githubApiRequest(GITHUB_API_PREFIX + repository + "/releases/latest");
        JsonObject release = JsonParser.parseString(response.body()).getAsJsonObject();
        if (!release.has("tag_name") || !release.has("html_url")) throw new IOException("Incomplete GitHub release metadata");
        return new ReleaseInfo(release.get("tag_name").getAsString().replaceFirst("^[vV]", ""),
                release.get("html_url").getAsString(), release.has("body") && !release.get("body").isJsonNull()
                        ? release.get("body").getAsString() : "");
    }

    private void download(String url, Path file) throws Exception {
        HttpResponse<InputStream> response = client.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30)).GET().build(), HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) throw new IOException("Asset HTTP " + response.statusCode());
        try (InputStream body = response.body()) { Files.copy(body, file, StandardCopyOption.REPLACE_EXISTING); }
    }

    // External packages opt into this verified layout explicitly. Refuse an upstream
    // packaging change before copying any local data or replacing the installation.
    static void validateExternalPackage(Path extracted, Path source, CatalogEntry entry,
            String name, String releaseTag) throws IOException {
        if (!source.equals(extracted.resolve(entry.directory()))) throw new IOException("Unexpected plugin package directory");
        Path jarPath = source.resolve(entry.jar());
        try (var files = Files.walk(source)) {
            if (files.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .anyMatch(path -> !path.equals(jarPath))) throw new IOException("Unexpected additional plugin JAR");
        }
        validateDescriptor(jarPath, name, releaseTag.replaceFirst("^[vV]", ""));
    }

    static void validateDescriptor(Path jarPath, String name, String version) throws IOException {
        try (JarFile jar = new JarFile(jarPath.toFile(), false)) {
            var descriptor = jar.getJarEntry("resources/plugin.yml");
            if (descriptor == null) throw new IOException("Missing plugin descriptor");
            try (InputStream input = jar.getInputStream(descriptor)) {
                String text = readBounded(input);
                if (!hasDescriptorValue(text, "name", name)
                        || !hasDescriptorValue(text, "version", version)) {
                    throw new IOException("Plugin descriptor differs from the selected release");
                }
            }
        }
    }

    private static boolean hasDescriptorValue(String descriptor, String key, String expected) {
        var values = descriptor.lines().filter(line -> line.startsWith(key + ":"))
                .map(line -> line.substring(key.length() + 1).trim()).toList();
        return values.size() == 1 && (values.getFirst().equals(expected)
                || values.getFirst().equals("\"" + expected + "\"") || values.getFirst().equals("'" + expected + "'"));
    }

    static void deleteTree(Path path) throws IOException {
        if (path == null || !Files.exists(path)) return;
        try (var paths = Files.walk(path)) {
            for (Path entry : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(entry);
            }
        }
    }

    public void checkPluginAsync(String pluginName, Consumer<Result> completed) {
        if (pluginName == null || pluginName.isBlank()) return;
        executor.execute(() -> {
            if (isGitHubRateLimited()) {
                if (completed != null) completed.accept(results.get(pluginName));
                return;
            }
            refreshCatalog();
            Map<String, Result> checked = new LinkedHashMap<>(results);
            CheckSource source = checkSource(pluginName);
            if (source == null || !isTrustedRepository(pluginName, source.repository())) {
                if (completed != null) completed.accept(results.get(pluginName));
                return;
            }
            checkRepository(pluginName, source.repository(), source.installedVersion(), source.notInstalled(), checked,
                    null, name -> { if (completed != null) completed.accept(results.get(name)); }, true);
        });
    }

    private void checkInstalled(Consumer<String> checkedPlugin, Consumer<String> resultUpdated, Consumer<Boolean> completed) {
        refreshCatalog();
        Map<String, CatalogEntry> catalogSnapshot = catalog;
        Map<String, Result> checked = new LinkedHashMap<>(results);
        Map<String, Plugin> installed = new LinkedHashMap<>();
        for (Plugin plugin : tools.getAllPlugins()) installed.put(plugin.getDescription("name"), plugin);
        boolean firstRequest = true;
        for (Map.Entry<String, CatalogEntry> catalogEntry : catalogSnapshot.entrySet()) {
            String name = catalogEntry.getKey();
            Plugin plugin = installed.remove(name);
            String repository = catalogEntry.getValue().repository();
            String installedVersion = plugin == null ? "N/A" : plugin.getDescription("version");
            firstRequest = checkRepository(name, repository, installedVersion, plugin == null, checked, checkedPlugin, resultUpdated, firstRequest);
            if (isGitHubRateLimited()) break;
        }
        for (Plugin plugin : installed.values()) {
            if (isGitHubRateLimited()) break;
            String repository = repositoryFrom(plugin.getDescription("website"));
            if (!isTrustedRepository(plugin.getDescription("name"), repository)) continue;
            firstRequest = checkRepository(plugin.getDescription("name"), repository, plugin.getDescription("version"), false,
                    checked, checkedPlugin, resultUpdated, firstRequest);
        }
        results = Collections.unmodifiableMap(checked);
        if (completed != null) completed.accept(checked.values().stream()
                .anyMatch(result -> result.state() == State.UPDATE_AVAILABLE));
    }

    private boolean checkRepository(String name, String repository, String installedVersion, boolean notInstalled,
            Map<String, Result> checked, Consumer<String> checkedPlugin, Consumer<String> resultUpdated, boolean firstRequest) {
        if (!isTrustedRepository(name, repository)) {
            return firstRequest;
        }
        try {
            if (isGitHubRateLimited()) throw new GitHubRateLimitException(githubRateLimitResetEpochMillis);
            if (!firstRequest) pauseBetweenChecks();
            if (isGitHubRateLimited()) throw new GitHubRateLimitException(githubRateLimitResetEpochMillis);
            if (checkedPlugin != null) checkedPlugin.accept(name);
            ReleaseInfo release = release(repository);
            publishResult(name, new Result(installedVersion, release.version(), release.url(), release.notes(),
                    notInstalled ? State.NOT_INSTALLED
                            : compare(release.version(), installedVersion) > 0 ? State.UPDATE_AVAILABLE : State.CURRENT,
                    System.currentTimeMillis()), checked, resultUpdated);
        } catch (GitHubRateLimitException ex) {
            Result previous = results.get(name);
            if (previous != null) checked.put(name, previous);
            OZTools.logger().warn("GitHub API rate limit reached; deferring further plugin checks until "
                    + Instant.ofEpochMilli(ex.resetEpochMillis()));
        } catch (Exception ex) {
            publishResult(name, new Result(installedVersion, "", "", "", State.ERROR, System.currentTimeMillis()), checked, resultUpdated);
            OZTools.logger().warn("Plugin update check failed for " + name + ": " + ex.getMessage());
        }
        return false;
    }

    private void publishResult(String name, Result result, Map<String, Result> checked, Consumer<String> resultUpdated) {
        checked.put(name, result);
        updateResult(name, result);
        if (resultUpdated != null) resultUpdated.accept(name);
    }

    private record CheckSource(String repository, String installedVersion, boolean notInstalled) { }
    private CheckSource checkSource(String name) {
        CatalogEntry catalogEntry = catalog.get(name);
        for (Plugin plugin : tools.getAllPlugins()) {
            if (name.equals(plugin.getDescription("name"))) {
                String repository = catalogEntry != null ? catalogEntry.repository()
                        : repositoryFrom(plugin.getDescription("website"));
                return repository == null ? null : new CheckSource(repository, plugin.getDescription("version"), false);
            }
        }
        return catalogEntry == null ? null : new CheckSource(catalogEntry.repository(), "N/A", true);
    }

    private boolean isTrustedRepository(String pluginName, String repository) {
        if (repository == null) return false;
        CatalogEntry entry = catalog.get(pluginName);
        return isTrustedRepository(entry, repository);
    }

    static boolean isTrustedRepository(CatalogEntry entry, String repository) {
        if (repository == null) return false;
        return entry == null || entry.repository().equals(repository);
    }

    /** Updates only the catalogue, leaving release checks and cached release status alone. */
    public void refreshCatalogAsync(Consumer<Boolean> completed) {
        executor.execute(() -> completed.accept(refreshCatalog()));
    }

    private boolean refreshCatalog() {
        try {
            HttpRequest request = HttpRequest.newBuilder(REMOTE_CATALOG_URI).timeout(Duration.ofSeconds(12))
                    .header("Accept", "application/json").GET().build();
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (response.statusCode() != 200) throw new IOException("GitHub HTTP " + response.statusCode());
                String document = readBounded(body);
                var validated = refreshedCatalog(document);
                try {
                    store.saveCatalog(bundledDocument(), document);
                } catch (IOException | java.sql.SQLException ex) {
                    OZTools.logger().warn("Catalogue refreshed in memory only: " + ex.getMessage());
                }
                catalog = validated;
                return true;
            }
        } catch (Exception | LinkageError ex) {
            OZTools.logger().warn("Could not refresh trusted plugin catalogue; using the last valid catalogue: "
                    + ex.getMessage());
            return false;
        }
    }

    private static boolean ensureBundledCatalog() {
        if (!catalog.isEmpty()) return true;
        synchronized (PluginUpdateService.class) {
            if (!catalog.isEmpty()) return true;
            try {
                catalog = loadBundledCatalog();
                bundledCatalogError = null;
                return true;
            } catch (Exception | LinkageError ex) {
                bundledCatalogError = ex.getClass().getSimpleName() + ": " + ex.getMessage();
                return false;
            }
        }
    }

    private static Map<String, CatalogEntry> loadBundledCatalog() throws IOException {
        return parseCatalog(bundledDocument());
    }

    static Map<String, CatalogEntry> startupCatalog(PluginUpdateStore store, String bundle,
            Consumer<String> warn) throws IOException {
        try {
            String cached = store.loadCatalog(bundle, MAX_CATALOG_BYTES);
            if (cached != null) return refreshedCatalog(cached);
        } catch (IOException | java.sql.SQLException ex) {
            warn.accept("Ignoring invalid plugin catalogue cache: " + ex.getMessage());
        }
        return parseCatalog(bundle);
    }

    private static String bundledDocument() throws IOException {
        ClassLoader loader = PluginUpdateService.class.getClassLoader();
        InputStream bundledResource = loader == null ? null : loader.getResourceAsStream("plugin-catalog.json");
        if (bundledResource == null) {
            bundledResource = PluginUpdateService.class.getResourceAsStream("/plugin-catalog.json");
        }
        try (InputStream resource = bundledResource) {
            if (resource == null) throw new IOException("Bundled plugin catalogue is missing");
            return readBounded(resource);
        }
    }

    private static String readBounded(InputStream input) throws IOException {
        byte[] data = input.readNBytes(MAX_CATALOG_BYTES + 1);
        if (data.length > MAX_CATALOG_BYTES) throw new IOException("Plugin catalogue exceeds 64 KiB");
        return new String(data, StandardCharsets.UTF_8);
    }

    static Map<String, CatalogEntry> refreshedCatalog(String json) throws IOException {
        var remote = parseCatalog(json);
        if (JsonParser.parseString(json).getAsJsonObject().has("externalPlugins")) return remote;
        // Legacy remote catalogues carry neither categories nor the curated display order.
        // Respect their OZ membership while retaining bundled order and external entries.
        var bundled = loadBundledCatalog();
        Map<String, CatalogEntry> merged = new LinkedHashMap<>();
        bundled.forEach((name, entry) -> {
            if (!entry.external() && remote.containsKey(name)) merged.put(name, remote.get(name));
        });
        merged.putAll(remote);
        Set<String> directories = new HashSet<>();
        merged.values().forEach(entry -> directories.add(entry.directory().toLowerCase(Locale.ROOT)));
        for (var item : bundled.entrySet()) {
            var entry = item.getValue();
            if (entry.external() && !merged.containsKey(item.getKey())
                    && directories.add(entry.directory().toLowerCase(Locale.ROOT))) merged.put(item.getKey(), entry);
        }
        return Collections.unmodifiableMap(merged);
    }

    static Map<String, CatalogEntry> parseCatalog(String json) throws IOException {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            if (!root.has("schemaVersion") || root.get("schemaVersion").getAsInt() != 1) {
                throw new IOException("Unsupported plugin catalogue schema");
            }
            JsonArray oz = root.getAsJsonArray("plugins");
            JsonArray external = root.getAsJsonArray("externalPlugins");
            if (oz == null || oz.isEmpty() || oz.size() + (external == null ? 0 : external.size()) > 100) {
                throw new IOException("Plugin catalogue must contain between 1 and 100 entries");
            }
            Map<String, CatalogEntry> parsed = new LinkedHashMap<>();
            Set<String> repositories = new HashSet<>();
            Set<String> directories = new HashSet<>();
            parseEntries(oz, false, parsed, repositories, directories);
            if (external != null) parseEntries(external, true, parsed, repositories, directories);
            return Collections.unmodifiableMap(parsed);
        } catch (RuntimeException ex) {
            throw new IOException("Invalid plugin catalogue JSON", ex);
        }
    }

    private static void parseEntries(JsonArray entries, boolean external, Map<String, CatalogEntry> parsed,
            Set<String> repositories, Set<String> directories) throws IOException {
        for (var element : entries) {
            if (!element.isJsonObject()) throw new IOException("Plugin catalogue entry must be an object");
            JsonObject entry = element.getAsJsonObject();
            String name = requiredCatalogString(entry, "name");
            String repository = requiredCatalogString(entry, "repository");
            String directory = requiredCatalogString(entry, "directory");
            String repoPattern = external ? "[A-Za-z0-9][A-Za-z0-9_-]*/[A-Za-z0-9][A-Za-z0-9._-]*"
                    : "Devidian/rw-plugin-oz-[A-Za-z0-9][A-Za-z0-9._-]*";
            if (name.length() > 80 || !name.matches("[A-Za-z0-9 ._&'()-]+")
                    || !repository.matches(repoPattern) || !directory.matches("[A-Za-z0-9][A-Za-z0-9._-]*")) {
                throw new IOException("Invalid plugin catalogue entry: " + name);
            }
            String archive = external ? requiredCatalogString(entry, "archive") : null;
            String jar = external ? requiredCatalogString(entry, "jar") : null;
            if (external && (!archive.matches("[A-Za-z0-9][A-Za-z0-9._-]*\\.zip")
                    || !jar.matches("[A-Za-z0-9][A-Za-z0-9._-]*\\.jar"))) {
                throw new IOException("Invalid plugin catalogue package: " + name);
            }
            if (parsed.putIfAbsent(name, new CatalogEntry(repository, directory, archive, jar)) != null
                    || !repositories.add(repository.toLowerCase(Locale.ROOT))
                    || !directories.add(directory.toLowerCase(Locale.ROOT))) {
                throw new IOException("Duplicate plugin catalogue entry: " + name);
            }
        }
    }

    private static String requiredCatalogString(JsonObject entry, String key) throws IOException {
        if (!entry.has(key) || !entry.get(key).isJsonPrimitive()) {
            throw new IOException("Plugin catalogue entry is missing " + key);
        }
        String value = entry.get(key).getAsString().trim();
        if (value.isEmpty()) throw new IOException("Plugin catalogue entry has empty " + key);
        return value;
    }

    private JsonObject releaseJson(String repository) throws Exception {
        HttpResponse<String> response = githubApiRequest(GITHUB_API_PREFIX + repository + "/releases/latest");
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    private HttpResponse<String> githubApiRequest(String url) throws Exception {
        if (isGitHubRateLimited()) throw new GitHubRateLimitException(githubRateLimitResetEpochMillis);
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(12))
                .header("Accept", "application/vnd.github+json");
        String token = PluginSettings.getInstance().githubToken;
        if (token != null && !token.isBlank()) request.header("Authorization", "Bearer " + token);
        HttpResponse<String> response = client.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
        observeGitHubRateLimit(response);
        if (response.statusCode() != 200) {
            if (isGitHubRateLimited()) throw new GitHubRateLimitException(githubRateLimitResetEpochMillis);
            throw new IOException("GitHub HTTP " + response.statusCode());
        }
        return response;
    }

    private void observeGitHubRateLimit(HttpResponse<?> response) {
        long resetEpochMillis = rateLimitResetEpochMillis(response.headers());
        if (resetEpochMillis > 0) githubRateLimitResetEpochMillis = resetEpochMillis;
    }

    static long rateLimitResetEpochMillis(java.net.http.HttpHeaders headers) {
        String remaining = headers.firstValue(GITHUB_RATE_LIMIT_REMAINING_HEADER).orElse("");
        String reset = headers.firstValue(GITHUB_RATE_LIMIT_RESET_HEADER).orElse("");
        if (!"0".equals(remaining)) return 0;
        try {
            long resetEpochMillis = Long.parseLong(reset) * 1000L;
            return resetEpochMillis > System.currentTimeMillis() ? resetEpochMillis : 0;
        } catch (NumberFormatException ignored) {
            // Without an explicit future reset timestamp a response cannot safely block later requests.
            return 0;
        }
    }

    static final class GitHubRateLimitException extends IOException {
        private final long resetEpochMillis;
        GitHubRateLimitException(long resetEpochMillis) {
            super("GitHub API rate limit exceeded");
            this.resetEpochMillis = resetEpochMillis;
        }
        long resetEpochMillis() { return resetEpochMillis; }
    }

    private void pauseBetweenChecks() {
        long delayMillis = PluginSettings.getInstance().pluginUpdateCheckDelayBetweenPluginsSeconds * 1000L;
        if (delayMillis <= 0) return;
        try {
            Thread.sleep(delayMillis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    public static String repositoryFrom(String url) {
        if (url == null) return null;
        String value = url.trim();
        String prefix = "https://api.github.com/repos/";
        if (value.startsWith(prefix)) value = value.substring(prefix.length());
        else if (value.startsWith("https://github.com/")) value = value.substring("https://github.com/".length());
        else return null;
        String[] parts = value.split("/");
        return parts.length >= 2 && parts[0].matches("[A-Za-z0-9_.-]+") && parts[1].matches("[A-Za-z0-9_.-]+")
                ? parts[0] + "/" + parts[1] : null;
    }

    public static Set<String> managedPluginNames() {
        return ozCatalogPluginNames();
    }

    /** Explicit display order of OZ catalogue entries. */
    public static Set<String> ozCatalogPluginNames() { return catalogNames(false); }

    /** Curated external entries. Runtime management still requires the external repository opt-in. */
    public static Set<String> externalCatalogPluginNames() { return catalogNames(true); }

    public static boolean isExternalCatalogPlugin(String name) {
        ensureBundledCatalog();
        var entry = catalog.get(name);
        return entry != null && entry.external();
    }

    private static Set<String> catalogNames(boolean external) {
        ensureBundledCatalog();
        Set<String> names = new LinkedHashSet<>();
        catalog.forEach((name, entry) -> { if (entry.external() == external) names.add(name); });
        return Collections.unmodifiableSet(names);
    }

    static int compare(String left, String right) {
        String[] a = left.replaceFirst("^[vV]", "").split("[.-]");
        String[] b = right.replaceFirst("^[vV]", "").split("[.-]");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length && a[i].matches("\\d+") ? Integer.parseInt(a[i]) : 0;
            int y = i < b.length && b[i].matches("\\d+") ? Integer.parseInt(b[i]) : 0;
            if (x != y) return Integer.compare(x, y);
        }
        return 0;
    }

    @Override public void close() { executor.shutdownNow(); }
}
