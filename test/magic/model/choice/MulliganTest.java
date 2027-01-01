package magic.model.choice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.MagicCard;
import magic.model.MagicDeck;
import magic.model.MagicGame;
import magic.model.MagicPlayer;
import magic.model.event.MagicEvent;
import magic.model.event.MagicMulliganEvent;
import magic.model.event.MagicTuckCardEvent;
import magic.model.phase.MagicMulliganPhase;
import magic.model.phase.MagicPhaseType;
import magic.test.TestGameBuilder;

/** The London mulligan: draw a full hand, then put a card on the bottom of the library for each mulligan taken. */
public class MulliganTest {

    private static final Object[] YES = {MagicMulliganChoice.YES_CHOICE};
    private static final Object[] NO = {MagicMulliganChoice.NO_CHOICE};

    private MagicGame game;
    private MagicPlayer player;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void makeGame() {
        game = TestGameBuilder.createDuel().nextGame();
        player = game.getPlayer(0);
        for (final MagicCard card : new ArrayList<>(player.getHand())) {
            player.removeCardFromHand(card);
        }
        player.getLibrary().clear();
        // without lands the AI wants a mulligan
        TestGameBuilder.addToHand(player, "Grizzly Bears", 7);
        TestGameBuilder.addToLibrary(player, "Grizzly Bears", 20);
        game.getEvents().clear();
        game.addEvent(new MagicMulliganEvent(player));
        game.update();
    }

    private void takeMulligans(final int amount) {
        for (int i = 0; i < amount; i++) {
            game.executeNextEvent(YES);
            assertEquals(7, player.getHandSize());
            assertEquals(20, player.getLibrary().size());
        }
    }

    private List<MagicCard> putOnBottom() {
        final List<MagicCard> chosen = new ArrayList<>();
        while (game.hasNextEvent()) {
            final MagicEvent event = game.getNextEvent();
            assertTrue(event instanceof MagicTuckCardEvent);
            final Object[] choice = event.getArtificialChoiceResults(game).get(0);
            chosen.add((MagicCard)choice[0]);
            game.executeNextEvent(choice);
        }
        return chosen;
    }

    @Test
    public void keepFirstHand() {
        game.executeNextEvent(NO);
        assertFalse(game.hasNextEvent());
        assertEquals(7, player.getHandSize());
    }

    @Test
    public void keepAfterTwoMulligans() {
        takeMulligans(2);
        game.executeNextEvent(NO);
        final List<MagicCard> chosen = putOnBottom();
        assertEquals(2, chosen.size());
        assertEquals(5, player.getHandSize());
        assertEquals(22, player.getLibrary().size());
        // the last one is at the very bottom
        assertSame(chosen.get(1), player.getLibrary().get(0));
        assertSame(chosen.get(0), player.getLibrary().get(1));
        assertEquals(0, player.getGraveyard().size());
    }

    @Test
    public void undo() {
        final long before = game.getStateId();
        game.snapshot();
        takeMulligans(2);
        game.executeNextEvent(NO);
        putOnBottom();
        game.restore();
        assertEquals(before, game.getStateId());
        assertEquals(7, player.getHandSize());
    }

    @Test
    public void aiKeepsFourCards() {
        for (int mulligans = 0; mulligans < 3; mulligans++) {
            assertSame(MagicMulliganChoice.YES_CHOICE, aiChoice());
            takeMulligans(1);
        }
        assertSame(MagicMulliganChoice.NO_CHOICE, aiChoice());
    }

    private Object aiChoice() {
        return game.getNextEvent().getArtificialChoiceResults(game).get(0)[0];
    }

    /** The AI knows what is in its deck, but the cards in its library are hidden from it. */
    @Test
    public void aiWantsMoreLandsInExpensiveDeck() {
        // none of the spells can be cast with these lands
        setDeck("Hill Giant", 30);
        assertAiChoice(MagicMulliganChoice.YES_CHOICE, 2);
        assertAiChoice(MagicMulliganChoice.NO_CHOICE, 3);
        assertAiChoice(MagicMulliganChoice.NO_CHOICE, 4);
        assertAiChoice(MagicMulliganChoice.YES_CHOICE, 5);
        setDeck("Hill Giant", 20);
        assertAiChoice(MagicMulliganChoice.YES_CHOICE, 1);
        assertAiChoice(MagicMulliganChoice.NO_CHOICE, 2);
        assertAiChoice(MagicMulliganChoice.NO_CHOICE, 4);
        assertAiChoice(MagicMulliganChoice.YES_CHOICE, 5);
        setDeck("Hill Giant", 10);
        assertAiChoice(MagicMulliganChoice.YES_CHOICE, 1);
        assertAiChoice(MagicMulliganChoice.NO_CHOICE, 2);
        assertAiChoice(MagicMulliganChoice.NO_CHOICE, 3);
        assertAiChoice(MagicMulliganChoice.YES_CHOICE, 4);
    }

    private void setDeck(final String spell, final int amount) {
        final MagicDeck deck = player.getConfig().getDeck();
        deck.clear();
        deck.addAll(Collections.nCopies(amount, CardDefinitions.getCard(spell)));
        deck.addAll(Collections.nCopies(40 - amount, CardDefinitions.getCard("Forest")));
    }

    /** With a hand of that many lands, and the rest of the deck in the library. */
    private void assertAiChoice(final Object expected, final int lands) {
        for (final MagicCard card : new ArrayList<>(player.getHand())) {
            player.removeCardFromHand(card);
        }
        player.getLibrary().clear();
        final int spells = Collections.frequency(player.getConfig().getDeck(), CardDefinitions.getCard("Hill Giant"));
        TestGameBuilder.addToHand(player, "Forest", lands);
        TestGameBuilder.addToHand(player, "Hill Giant", 7 - lands);
        TestGameBuilder.addToLibrary(player, "Hill Giant", spells - (7 - lands));
        TestGameBuilder.addToLibrary(player, "Forest", 40 - spells - lands);
        for (final boolean isHidden : new boolean[] {false, true}) {
            final MagicGame aiGame = new MagicGame(game, player);
            if (isHidden) {
                aiGame.hideHiddenCards();
            }
            assertSame(
                spells + " spells in deck, " + lands + " lands in hand, hidden: " + isHidden,
                expected, aiGame.getNextEvent().getArtificialChoiceResults(aiGame).get(0)[0]
            );
        }
    }

    @Test
    public void noChoiceWithOneCardLeft() throws Exception {
        takeMulligans(6);
        // the controller is not asked
        final Object[] choice = game.getNextEvent().getChoice().getPlayerChoiceResults(null, game, game.getNextEvent());
        assertSame(MagicMulliganChoice.NO_CHOICE, choice[0]);
        game.executeNextEvent(choice);
        putOnBottom();
        assertEquals(1, player.getHandSize());
    }

    /** Goes through the whole phase, in which there is no scry. */
    @Test
    public void phase() {
        game.getEvents().clear();
        game.setPhase(MagicMulliganPhase.getInstance());
        int mulligans = 0;
        while (game.advanceToNextEventWithChoice() && game.isPhase(MagicPhaseType.Mulligan)) {
            final MagicEvent event = game.getNextEvent();
            if (event instanceof MagicMulliganEvent) {
                final boolean take = event.getPlayer() == player && mulligans < 2;
                mulligans += take ? 1 : 0;
                game.executeNextEvent(take ? YES : NO);
            } else {
                assertTrue(event.toString(), event instanceof MagicTuckCardEvent);
                game.executeNextEvent(event.getArtificialChoiceResults(game).get(0));
            }
        }
        assertEquals(2, mulligans);
        assertEquals(22, player.getLibrary().size());
    }
}
