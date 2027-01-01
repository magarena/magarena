package magic.ui.widget.cards.canvas;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.SwingUtilities;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.MagicCardDefinition;

/** The cards are dealt and removed by another thread than the one that draws them. */
public class CardsCanvasTest {

    private static final long DURATION = 3_000_000_000L;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Test
    public void drawsWhileCardsAreDealt() throws Exception {
        final List<MagicCardDefinition> cards = Arrays.asList("Forest", "Island", "Swamp").stream()
            .map(CardDefinitions::getCard)
            .collect(Collectors.toList());
        final CardsCanvas canvas = new CardsCanvas();
        canvas.setAnimationDelay(0, 0);
        canvas.setSize(300, 200);
        final Graphics graphics = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB).createGraphics();
        final long end = System.nanoTime() + DURATION;
        for (int i = 0; System.nanoTime() < end; i++) {
            final boolean isRefresh = i % 10 == 0;
            SwingUtilities.invokeAndWait(() -> {
                if (isRefresh) {
                    canvas.refresh(cards, new Dimension(30, 40));
                }
                canvas.paintComponent(graphics);
            });
        }
    }
}
