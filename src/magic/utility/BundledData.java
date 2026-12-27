package magic.utility;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Unpacks the data that comes with the game to a directory of the user. This is for the Mac, where an application is signed and
 * nothing in it may change.
 */
final class BundledData {

    static final String ZIP_NAME = "data.zip";
    private static final String MARKER_NAME = "bundled-data.txt";

    private BundledData() {}

    /**
     * Does nothing if the data of this version is already there.
     *
     * @param dataName name of the data directory in the zip file and the install directory
     */
    static void install(final Path zip, final Path installPath, final String dataName) throws IOException {
        final Path marker = installPath.resolve(MARKER_NAME);
        final String version = MagicSystem.VERSION + " " + Files.size(zip);
        if (Files.exists(marker) && version.equals(new String(Files.readAllBytes(marker), StandardCharsets.UTF_8))) {
            return;
        }
        System.out.println("Unpacking data to " + installPath);
        final Path dataPath = installPath.resolve(dataName);
        // a script that the new version does not have would still be loaded
        delete(dataPath.resolve("scripts"));
        delete(dataPath.resolve("scripts_missing"));
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                if (!entry.isDirectory()) {
                    unpack(in, installPath, dataPath, entry.getName());
                }
            }
        }
        // last, so that it starts again if it is interrupted
        Files.write(marker, version.getBytes(StandardCharsets.UTF_8));
    }

    private static void unpack(final InputStream in, final Path installPath, final Path dataPath, final String name)
        throws IOException {
        final Path file = installPath.resolve(name).normalize();
        if (!file.startsWith(installPath)) {
            throw new IOException("Not in the install directory : " + name);
        }
        // the user may have changed these
        final boolean isKept = file.startsWith(dataPath.resolve("decks")) || file.startsWith(dataPath.resolve("mods"));
        if (!isKept || !Files.exists(file)) {
            Files.createDirectories(file.getParent());
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void delete(final Path dir) throws IOException {
        if (Files.isDirectory(dir)) {
            final List<Path> paths;
            try (Stream<Path> walk = Files.walk(dir)) {
                paths = walk.collect(Collectors.toList());
            }
            Collections.reverse(paths);
            for (final Path path : paths) {
                Files.delete(path);
            }
        }
    }
}
