package magic.utility;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class BundledDataTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private Path zip;
    private Path home;

    @Before
    public void setUp() {
        zip = folder.getRoot().toPath().resolve(BundledData.ZIP_NAME);
        home = folder.getRoot().toPath().resolve("Application Support").resolve("Magarena");
    }

    @Test
    public void unpacksAll() throws IOException {
        install("README.txt", "read", "Magarena/scripts/A.txt", "a", "Magarena/translations/Português.txt", "p");
        assertEquals("read", read("README.txt"));
        assertEquals("a", read("Magarena/scripts/A.txt"));
        assertEquals("p", read("Magarena/translations/Português.txt"));
    }

    @Test
    public void leavesDataOfSameVersion() throws IOException {
        install("Magarena/scripts/A.txt", "a");
        write("Magarena/scripts/A.txt", "changed");
        BundledData.install(zip, home, "Magarena");
        assertEquals("changed", read("Magarena/scripts/A.txt"));
    }

    @Test
    public void replacesScriptsOfOtherVersion() throws IOException {
        install("Magarena/scripts/A.txt", "a", "Magarena/scripts/B.txt", "b");
        install("Magarena/scripts/A.txt", "new version of a");
        assertEquals("new version of a", read("Magarena/scripts/A.txt"));
        assertFalse(Files.exists(home.resolve("Magarena/scripts/B.txt")));
    }

    @Test
    public void keepsWhatTheUserChanged() throws IOException {
        install("Magarena/decks/A.dec", "a", "Magarena/mods/cube.txt", "c");
        write("Magarena/decks/A.dec", "changed");
        write("Magarena/mods/cube.txt", "changed");
        write("Magarena/general.cfg", "config");
        install("Magarena/decks/A.dec", "another a", "Magarena/decks/B.dec", "b", "Magarena/mods/cube.txt", "another c");
        assertEquals("changed", read("Magarena/decks/A.dec"));
        assertEquals("b", read("Magarena/decks/B.dec"));
        assertEquals("changed", read("Magarena/mods/cube.txt"));
        assertEquals("config", read("Magarena/general.cfg"));
    }

    @Test
    public void startsAgainIfInterrupted() throws IOException {
        install("Magarena/scripts/A.txt", "a");
        Files.delete(home.resolve("bundled-data.txt"));
        Files.delete(home.resolve("Magarena/scripts/A.txt"));
        BundledData.install(zip, home, "Magarena");
        assertTrue(Files.exists(home.resolve("Magarena/scripts/A.txt")));
    }

    private void install(final String... namesAndTexts) throws IOException {
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (int i = 0; i < namesAndTexts.length; i += 2) {
                out.putNextEntry(new ZipEntry(namesAndTexts[i]));
                out.write(namesAndTexts[i + 1].getBytes(StandardCharsets.UTF_8));
            }
        }
        BundledData.install(zip, home, "Magarena");
    }

    private void write(final String name, final String text) throws IOException {
        Files.write(home.resolve(name), text.getBytes(StandardCharsets.UTF_8));
    }

    private String read(final String name) throws IOException {
        return new String(Files.readAllBytes(home.resolve(name)), StandardCharsets.UTF_8);
    }
}
