package magic.ui;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;

import magic.ui.helpers.ImageHelper;

public final class ImageFileIO {
    private ImageFileIO() { }

    private static BufferedImage loadImage(final File input) {
        BufferedImage img = null;
        try {
            // null if the format is unknown, such as that of a corrupted file
            img = javax.imageio.ImageIO.read(input);
        } catch (final IOException | IllegalArgumentException ex) {
            // reported below, the second can be for a color profile that does not fit the image
        }
        if (img == null) {
            System.err.println("ERROR! Unable to read image from " + input);
        }
        return img;
    }

    /** Keeps a file that can not be read, it can be one that the user has added. */
    public static BufferedImage toImg(final File input, final BufferedImage def) {
        final BufferedImage img = loadImage(input);
        if (img == null) {
            return def;
        }
        final BufferedImage optimizedImage =
            ImageHelper.getCompatibleBufferedImage(img.getWidth(), img.getHeight(), img.getTransparency());
        optimizedImage.getGraphics().drawImage(img, 0, 0, null);
        return optimizedImage;
    }

    /** Deletes a file that can not be read, so that it is downloaded again. */
    public static BufferedImage downloadedToImg(final File input, final BufferedImage def) {
        final BufferedImage img = toImg(input, null);
        if (img == null) {
            input.delete();
            return def;
        }
        return img;
    }

    public static BufferedImage toImg(final URL input, final BufferedImage def) {
        BufferedImage img = def;
        try {
            img = javax.imageio.ImageIO.read(input);
        } catch (final IOException ex) {
            System.err.println("ERROR! Unable to read from " + input);
        } catch (final IllegalArgumentException ex) {
            System.err.println("ERROR! Unable to read from null");
        }
        return img;
    }

    public static BufferedImage toImg(final InputStream input, final BufferedImage def) {
        BufferedImage img = def;
        try (final InputStream is = input) {
            img = javax.imageio.ImageIO.read(is);
        } catch (final IOException ex) {
            System.err.println("ERROR! Unable to read from input stream");
        } catch (final IllegalArgumentException ex) {
            System.err.println("ERROR! Unable to read from null");
        }
        return img;
    }
}
