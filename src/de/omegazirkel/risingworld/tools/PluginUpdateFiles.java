package de.omegazirkel.risingworld.tools;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Protection is determined once from the installed tree, never from incoming markers. */
final class PluginUpdateFiles {
    private final Set<Path> protectedRoots = new LinkedHashSet<>();

    List<Path> scan(Path root, boolean discover) throws IOException {
        List<Path> entries = new ArrayList<>();
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Path relative = root.relativize(dir);
                if (protectedRoots.contains(relative)) return FileVisitResult.SKIP_SUBTREE;
                if (discover) {
                    try {
                        var marker = Files.readAttributes(dir.resolve(".ozkeep"), BasicFileAttributes.class,
                                LinkOption.NOFOLLOW_LINKS);
                        if (!marker.isRegularFile() || dir.equals(root))
                            throw new IOException("Cannot safely update marked directory: " + dir);
                        protectedRoots.add(relative);
                        return FileVisitResult.SKIP_SUBTREE;
                    } catch (NoSuchFileException absent) {
                        // Only a confirmed missing marker permits normal traversal.
                    }
                }
                entries.add(dir);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (!attrs.isRegularFile() || file.equals(root))
                    throw new IOException("Unsafe plugin entry: " + file);
                entries.add(file);
                return FileVisitResult.CONTINUE;
            }
        });
        return entries;
    }

    private boolean protectedPath(Path path) {
        for (Path parent = path; parent != null; parent = parent.getParent())
            if (protectedRoots.contains(parent)) return true;
        return false;
    }

    // Inspect the central directory first to distinguish wrapped and flat packages.
    // ZipFile can skip protected payloads without inflating them.
    Path extract(Path archive, Path content, boolean external) throws IOException {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            var entries = zip.stream().toList();
            Set<Path> roots = new LinkedHashSet<>();
            boolean wrapped = true;
            for (ZipEntry entry : entries) {
                Path path = Path.of(entry.getName()).normalize();
                if (path.isAbsolute() || path.startsWith("..") || path.toString().isEmpty())
                    throw new IOException("Unsafe ZIP entry");
                roots.add(path.getName(0));
                if (path.getNameCount() == 1 && !entry.isDirectory()) wrapped = false;
            }
            Path source = wrapped && roots.size() == 1 ? content.resolve(roots.iterator().next()) : content;
            Files.createDirectories(source);
            for (ZipEntry entry : entries) {
                Path destination = content.resolve(entry.getName()).normalize();
                if (!destination.startsWith(source)) throw new IOException("Unsafe ZIP entry");
                if (protectedPath(source.relativize(destination))) {
                    if (external && entry.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".jar"))
                        throw new IOException("Protected external JAR cannot be verified");
                    continue;
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(destination);
                } else {
                    Files.createDirectories(destination.getParent());
                    try (var input = new CheckedInputStream(zip.getInputStream(entry), new CRC32())) {
                        if (Files.copy(input, destination) != entry.getSize()
                                || input.getChecksum().getValue() != entry.getCrc())
                            throw new IOException("Corrupt ZIP entry: " + entry.getName());
                    }
                }
            }
            return source;
        }
    }

    void prepareParents(Path source) throws IOException {
        for (Path relative : protectedRoots) {
            Path destination = source.resolve(relative);
            Files.createDirectories(destination.getParent());
            if (!Files.notExists(destination, LinkOption.NOFOLLOW_LINKS))
                throw new IOException("Protected path collision: " + relative);
        }
    }

    void replaceAtomically(Path target, Path source, Path backup) throws IOException {
        if (Files.notExists(target, LinkOption.NOFOLLOW_LINKS)) {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
            return;
        }
        List<Path> moved = new ArrayList<>();
        Files.move(target, backup, StandardCopyOption.ATOMIC_MOVE);
        try {
            for (Path relative : protectedRoots) {
                Files.move(backup.resolve(relative), source.resolve(relative), StandardCopyOption.ATOMIC_MOVE);
                moved.add(relative);
            }
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | RuntimeException failure) {
            try {
                for (Path relative : moved.reversed())
                    Files.move(source.resolve(relative), backup.resolve(relative), StandardCopyOption.ATOMIC_MOVE);
                Files.move(backup, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException | RuntimeException rollback) {
                failure.addSuppressed(rollback);
            }
            throw failure;
        }
    }
}
