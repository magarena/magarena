package magic.utility;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.file.Path;

import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import magic.data.DeckType;
import magic.data.GeneralConfig;
import magic.exception.InvalidDeckException;
import magic.model.MagicDeck;

public class DeckUtilsTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    /** The deck editor only expects this exception, it then starts with an empty deck. */
    @Test(expected = InvalidDeckException.class)
    public void deckOfAnotherFolderIsInvalid() {
        final MagicDeck deck = new MagicDeck();
        deck.add(DeckUtils.getCard("Lightning Bolt"));
        final Path file = folder.getRoot().toPath().resolve("test.dec");
        assertTrue(DeckUtils.saveDeck(file.toString(), deck));
        DeckUtils.loadDeckFromFile(file);
    }

    @Test
    public void prebuiltDeckHasType() {
        final Path file = DeckUtils.getPrebuiltDecksFolder().resolve("2012BWcontrol.dec");
        assertEquals(DeckType.Preconstructed, DeckUtils.loadDeckFromFile(file).getDeckType());
    }
}
