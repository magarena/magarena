package magic.utility;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import magic.data.GeneralConfig;
import magic.model.MagicDeck;

public class DeckParserTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Test
    public void readsNamesWithAnyCharacter() {
        final String[] names = {
            "Borrowing 100,000 Arrows",
            "Guan Yu's 1,000-Li March",
            "To Arms!",
            "Dandân",
            "Déjà Vu",
            "El-Hajjâj",
            "Junún Efreet",
            "Jötun Owl Keeper",
        };
        for (final String name : names) {
            assertCards(DeckParser.parseText("2 " + name), name, 2);
            assertCards(DeckParser.parseText("2 " + name + "|SET"), name, 2);
        }
    }

    @Test
    public void readsWhatWasSaved() throws IOException {
        final Path file = folder.getRoot().toPath().resolve("test.dec");
        for (final String name : new String[]{"To Arms!", "Borrowing 100,000 Arrows", "Guan Yu's 1,000-Li March"}) {
            final MagicDeck deck = new MagicDeck();
            deck.add(DeckUtils.getCard(name));
            assertTrue(DeckUtils.saveDeck(file.toString(), deck));
            assertCards(DeckParser.parseText(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)), name, 1);
        }
    }

    @Test
    public void readsPlainNames() {
        assertCards(DeckParser.parseText("4 Lightning Bolt"), "Lightning Bolt", 4);
        assertCards(DeckParser.parseText("4 Lightning Bolt|M10"), "Lightning Bolt", 4);
    }

    @Test
    public void reportsUnknownPlainName() {
        assertFalse(DeckParser.parseText("4 Foo Bar").isValid());
    }

    @Test
    public void skipsOtherLinesWithNumber() {
        final MagicDeck deck = DeckParser.parseText("24 Creatures (total)\n4 Lightning Bolt");
        assertCards(deck, "Lightning Bolt", 4);
    }

    private static void assertCards(final MagicDeck deck, final String name, final int count) {
        assertTrue(name, deck.isValid());
        assertEquals(name, count, deck.size());
        assertEquals(name, deck.get(0).getName());
    }
}
