package de.omegazirkel.risingworld.tools;

import static org.junit.Assert.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class PluginUpdateFilesTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    private Path archive(String... names) throws IOException {
        Path zip = temp.newFile().toPath();
        try (var out = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (String name : names) {
                out.putNextEntry(new ZipEntry(name));
                if (!name.endsWith(".ozkeep")) out.write(42);
                out.closeEntry();
            }
        }
        return zip;
    }

    @Test public void initialInstallThenWrappedAndFlatUpdatesPreserveFileIdentity() throws Exception {
        Path root = temp.getRoot().toPath();
        Path target = root.resolve("Plugin");
        PluginUpdateFiles first = new PluginUpdateFiles();
        Path source = first.extract(archive("Plugin/main.jar", "Plugin/a/b/.ozkeep",
                "Plugin/a/b/nested/.ozkeep", "Plugin/cache/.ozkeep"), root.resolve("first"), false);
        first.replaceAtomically(target, source, root.resolve("unused"));
        Path local = Files.writeString(target.resolve("a/b/local"), "original");
        Object key = Files.readAttributes(local, BasicFileAttributes.class).fileKey();
        for (String prefix : new String[]{"Plugin/", ""}) {
            PluginUpdateFiles update = new PluginUpdateFiles();
            assertFalse(update.scan(target, true).contains(local));
            Path stage = temp.newFolder().toPath();
            Path next = update.extract(archive(prefix + "main.jar", prefix + "a/b/local",
                    prefix + "a/b/new", prefix + "a/sibling"), stage.resolve("content"), !prefix.isEmpty());
            assertFalse(Files.exists(next.resolve("a/b")));
            update.prepareParents(next);
            PluginUpdateService.preserveLocalFiles(target, next);
            assertFalse(Files.exists(next.resolve("cache")));
            update.replaceAtomically(target, next, stage.resolve("backup"));
            assertEquals(key, Files.readAttributes(local, BasicFileAttributes.class).fileKey());
            assertEquals("original", Files.readString(local));
            assertTrue(Files.exists(target.resolve("a/b/nested/.ozkeep")));
            assertTrue(Files.exists(target.resolve("a/b/.ozkeep")));
            assertTrue(Files.exists(target.resolve("cache/.ozkeep")));
            assertTrue(Files.exists(target.resolve("a/sibling")));
            assertFalse(Files.exists(target.resolve("a/b/new")));
        }
    }

    @Test public void failedMoveRestoresInstalledTree() throws Exception {
        Path target = temp.newFolder().toPath();
        Path next = temp.newFolder().toPath();
        Path backup = next.resolveSibling("backup");
        for (String name : new String[]{"one", "two"}) {
            Files.createFile(Files.createDirectory(target.resolve(name)).resolve(".ozkeep"));
        }
        PluginUpdateFiles update = new PluginUpdateFiles();
        update.scan(target, true);
        update.prepareParents(next);
        // Force one of the moves to collide with a non-empty directory.
        Files.createFile(Files.createDirectory(next.resolve("two")).resolve("collision"));
        assertThrows(IOException.class, () -> update.replaceAtomically(target, next, backup));
        assertTrue(Files.exists(target.resolve("one/.ozkeep")));
        assertTrue(Files.exists(target.resolve("two/.ozkeep")));
        assertFalse(Files.exists(backup));
    }

    @Test public void inPlaceSkipsMarkedTreesEvenDuringRollback() throws Exception {
        Path target = temp.newFolder().toPath();
        Path next = temp.newFolder().toPath();
        Path backup = next.resolveSibling("backup");
        Files.createFile(Files.createDirectory(target.resolve("assets")).resolve(".ozkeep"));
        Files.createFile(Files.createDirectory(next.resolve("assets")).resolve("extra"));
        Files.writeString(next.resolve("main.jar"), "new");
        PluginUpdateService.replaceInPlace(target, next, backup);
        assertFalse(Files.exists(target.resolve("assets/extra")));
        Files.createFile(target.resolve("collision"));
        Files.createDirectory(next.resolve("collision"));
        assertThrows(IOException.class, () -> PluginUpdateService.replaceInPlace(target, next, backup));
        assertFalse(Files.exists(backup.resolve("assets")));
        assertTrue(Files.exists(target.resolve("assets/.ozkeep")));
        assertEquals("new", Files.readString(target.resolve("main.jar")));
    }

    @Test public void refusesTraversalAndRootMarker() throws Exception {
        PluginUpdateFiles files = new PluginUpdateFiles();
        Path target = temp.newFolder().toPath();
        assertThrows(IOException.class, () -> files.extract(archive("../escape"), target, false));
        Files.createFile(target.resolve(".ozkeep"));
        assertThrows(IOException.class, () -> files.scan(target, true));
    }

    @Test public void rejectsLinksOutsideProtectedTrees() throws Exception {
        org.junit.Assume.assumeFalse(System.getProperty("os.name").startsWith("Windows"));
        Path target = temp.newFolder().toPath();
        Files.createSymbolicLink(target.resolve("link"), temp.newFolder().toPath());
        assertThrows(IOException.class, () -> new PluginUpdateFiles().scan(target, true));
    }

    @Test public void shortcutLabelsDefaultToHidden() {
        assertFalse(ToolsPlayerPreferences.showInventoryShortcutLabels(null));
    }
}
