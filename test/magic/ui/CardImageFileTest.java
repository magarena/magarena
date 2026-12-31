package magic.ui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javax.imageio.ImageIO;

import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import magic.cardBuilder.renderers.CardBuilder;
import magic.data.GeneralConfig;
import magic.model.MagicCardDefinition;
import magic.utility.MagicFileSystem;

public class CardImageFileTest {

    @ClassRule
    public static final TemporaryFolder folder = new TemporaryFolder();

    @BeforeClass
    public static void setUp() throws IOException {
        folder.newFolder("Magarena");
        System.setProperty("magarena.dir", folder.getRoot().toString());
        GeneralConfig.getInstance().load();
    }

    @Test
    public void rendersCardIfCustomImageCanNotBeRead() throws IOException {
        final MagicCardDefinition card = card("Unreadable");
        final File file = writeText(customImage("Unreadable.jpg"));
        final BufferedImage rendered = CardBuilder.getCardBuilderImage(card);
        for (int i = 0; i < 2; i++) {
            assertSamePixels(rendered, MagicCardImages.createImage(card));
            assertTrue(file.exists());
        }
    }

    @Test
    public void triesTheOtherCustomImage() throws IOException {
        final MagicCardDefinition card = card("Two");
        writeText(customImage("Two.jpg"));
        writeImage(customImage("Two.full.jpg"));
        assertEquals(20, MagicCardImages.createImage(card).getWidth());
    }

    @Test
    public void deletesDownloadedImageThatCanNotBeRead() throws IOException {
        final File file = writeText(MagicFileSystem.getPrintedCardImage(card("Downloaded")));
        final BufferedImage other = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        assertSame(other, ImageFileIO.downloadedToImg(file, other));
        assertFalse(file.exists());
    }

    @Test
    public void keepsDownloadedImageThatCanBeRead() throws IOException {
        final File file = writeImage(MagicFileSystem.getPrintedCardImage(card("Good")));
        assertNotNull(ImageFileIO.downloadedToImg(file, null));
        assertTrue(file.exists());
    }

    private static void assertSamePixels(final BufferedImage expected, final BufferedImage actual) {
        final int w = expected.getWidth();
        final int h = expected.getHeight();
        assertEquals(w, actual.getWidth());
        assertEquals(h, actual.getHeight());
        assertArrayEquals(expected.getRGB(0, 0, w, h, null, 0, w), actual.getRGB(0, 0, w, h, null, 0, w));
    }

    private static MagicCardDefinition card(final String name) {
        final MagicCardDefinition card = new MagicCardDefinition();
        card.setName(name);
        card.setDistinctName(name);
        return card;
    }

    private static File customImage(final String filename) {
        return MagicFileSystem.getCustomImagesPath().resolve(filename).toFile();
    }

    private static File writeText(final File file) throws IOException {
        Files.createDirectories(file.toPath().getParent());
        Files.write(file.toPath(), "not an image".getBytes(StandardCharsets.UTF_8));
        return file;
    }

    private static File writeImage(final File file) throws IOException {
        Files.createDirectories(file.toPath().getParent());
        ImageIO.write(new BufferedImage(20, 30, BufferedImage.TYPE_INT_RGB), "jpg", file);
        return file;
    }
}
