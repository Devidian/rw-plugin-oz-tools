/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package de.omegazirkel.risingworld.tools;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import de.omegazirkel.risingworld.OZTools;

public class PluginFileWatcher implements AutoCloseable {
    private final WatchService watchService;
    private final Map<WatchKey, Path> keyToPath = new HashMap<>();
    private final List<FileChangeListener> listeners = new ArrayList<>();
    private final Map<Path, FileChangeListener> settingsFiles = new HashMap<>();
    private final Map<Path, FileChangeListener> settingsDirectories = new HashMap<>();
    private final PluginReloadDebouncer jarDebouncer;
    private final Consumer<Runnable> serverThreadDispatcher;

    private static OZLogger logger() {
        return OZTools.logger();
    }

    private final ExecutorService watcherThread = Executors.newSingleThreadExecutor(new DiagnosticThreadFactory(
            "OZTools", "plugin file watcher", "PluginFileWatcher-Thread", true, logger()::debug));

    public PluginFileWatcher(Path rootDir, PluginReloadDebouncer jarDebouncer,
            Consumer<Runnable> serverThreadDispatcher) throws IOException {
        this.watchService = FileSystems.getDefault().newWatchService();
        this.jarDebouncer = jarDebouncer;
        this.serverThreadDispatcher = Objects.requireNonNull(serverThreadDispatcher, "serverThreadDispatcher");

        // recursive register all directories
        registerAll(rootDir);

        // start watch-service loop
        watcherThread.submit(this::processEvents);
    }

    public void addListener(FileChangeListener listener) {
        listeners.add(listener);
    }

    public void addSettingsFile(Path path, FileChangeListener listener) {
        settingsFiles.put(path.toAbsolutePath(), listener);
    }

    /**
     * Registers a plugin directory before its world-scoped settings JSON exists.
     * The initial legacy-to-JSON migration creates that file after the watcher
     * has started, so path-only registration would otherwise miss its reload.
     */
    public void addSettingsDirectory(Path path, FileChangeListener listener) {
        settingsDirectories.put(path.toAbsolutePath(), listener);
    }

    private void registerAll(final Path start) throws IOException {
        Files.walkFileTree(start, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                if (isTransientUpdatePath(dir)) return FileVisitResult.SKIP_SUBTREE;
                register(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private void register(Path dir) throws IOException {
        if (isTransientUpdatePath(dir)) return;
        WatchKey key = dir.register(watchService,
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_MODIFY,
                StandardWatchEventKinds.ENTRY_DELETE);
        keyToPath.put(key, dir);
    }

    private void processEvents() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                WatchKey key = watchService.take();
                Path dir = keyToPath.get(key);
                if (dir == null) {
                    key.reset();
                    continue;
                }

                for (WatchEvent<?> event : key.pollEvents()) {
                    WatchEvent.Kind<?> kind = event.kind();

                    // handle overflow
                    if (kind == StandardWatchEventKinds.OVERFLOW) {
                        continue;
                    }

                    @SuppressWarnings("unchecked")
                    WatchEvent<Path> ev = (WatchEvent<Path>) event;
                    Path name = ev.context();
                    Path child = dir.resolve(name);
                    if (isTransientUpdatePath(child)) continue;

                    // if directory was registered re-register recursive
                    if (kind == StandardWatchEventKinds.ENTRY_CREATE) {
                        if (Files.isDirectory(child)) {
                            registerAll(child);
                        }
                    }

                    // handle by kind
                    handleFileEvent(kind, child);
                }

                boolean valid = key.reset();
                if (!valid) {
                    keyToPath.remove(key);
                    if (keyToPath.isEmpty()) {
                        break;
                    }
                }
            }
        } catch (InterruptedException e) {
            logger().debug("Plugin file watcher interrupted during shutdown.");
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            logger().fatal("IOException: " + e.getMessage());
            e.printStackTrace();
        } finally {
            try {
                watchService.close();
            } catch (IOException io) {
                logger().fatal("IOException (close):" + io.getMessage());
                io.printStackTrace();
            }
        }
    }

    private void handleFileEvent(WatchEvent.Kind<?> kind, Path path) {
        String filename = path.getFileName().toString().toLowerCase();

        // check if jar
        if (filename.endsWith(".jar")) {
            jarDebouncer.jarChanged(path);
            // notify other listeners for Jar-change
            for (FileChangeListener l : listeners) {
                dispatch(() -> l.onJarChanged(path), "onJarChanged");
            }
        }
        // JSON settings are world-scoped (settings.<world>.json).
        else if (filename.startsWith("settings.") && filename.endsWith(".json")) {
            dispatch(() -> de.omegazirkel.risingworld.tools.bridge.MapLayerSettings.settingsChanged(path),
                    "mapLayerSettingsChanged");
            FileChangeListener listener = settingsListenerFor(path, settingsFiles, settingsDirectories);

            if (listener != null) {
                FileChangeListener settingsListener = listener;
                dispatch(() -> settingsListener.onSettingsChanged(path), "onSettingsChanged");
            } else {
                // falls Settings-Datei nicht registriert ist → ignorieren
                logger().info("ℹ️ Unknown settings file changed: " + path);
            }
        }
        // other files
        else {
            for (FileChangeListener l : listeners) {
                dispatch(() -> l.onOtherFileChanged(path), "onOtherFileChanged");
            }
        }
    }

    static FileChangeListener settingsListenerFor(Path path, Map<Path, FileChangeListener> files,
            Map<Path, FileChangeListener> directories) {
        if (path == null) return null;
        FileChangeListener listener = files.get(path.toAbsolutePath());
        return listener != null || path.getParent() == null ? listener
                : directories.get(path.getParent().toAbsolutePath());
    }

    private void dispatch(Runnable task, String operation) {
        serverThreadDispatcher.accept(() -> {
            try {
                task.run();
            } catch (Exception e) {
                logger().fatal(operation + ": " + e.getMessage());
            }
        });
    }

    static boolean isTransientUpdatePath(Path path) {
        if (path == null) return false;
        for (Path segment : path) {
            String name = segment.toString().toLowerCase(Locale.ROOT);
            if (name.equals(".~tmp~") || name.startsWith(".oz-update-")
                    || name.endsWith(".oz-backup") || name.equals(".oz-uninstalled")) return true;
        }
        return false;
    }

    @Override
    public void close() {
        watcherThread.shutdownNow();
        try {
            watchService.close();
        } catch (IOException io) {
            logger().fatal("IOException (close):" + io.getMessage());
        }
    }
}
