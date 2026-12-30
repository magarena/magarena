package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.model.action.LookAction;
import magic.model.action.RevealAction;
import magic.model.action.ShuffleLibraryAction;
import magic.model.choice.MagicScryChoice;
import magic.model.choice.MagicSurveilChoice;
import magic.model.choice.MagicTargetChoice;
import magic.model.event.MagicClashEvent;
import magic.model.event.MagicEvent;
import magic.model.event.MagicEventAction;
import magic.model.event.MagicScryEvent;
import magic.model.event.MagicSearchToLocationEvent;
import magic.model.event.MagicSurveilEvent;
import magic.model.event.MagicTutorTopEvent;
import magic.test.TestGameBuilder;

/** The AI knows the cards that its player has looked at, but not those that only the other player has seen. */
public class SeenCardsTest {

    private MagicGame game;
    private MagicPlayer player;
    private MagicEvent event;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void makeGame() {
        game = TestGameBuilder.createDuel().nextGame();
        for (final MagicPlayer each : game.getPlayers()) {
            for (final String name : List.of("Forest", "Hill Giant", "Shock", "Island", "Glory Seeker")) {
                TestGameBuilder.addToLibrary(each, name, 1);
            }
        }
        player = game.getPlayer(0);
        final MagicPermanent bears = TestGameBuilder.createPermanent(player, "Grizzly Bears");
        event = new MagicEvent(bears, player, MagicEventAction.NONE, "");
        game.update();
    }

    /** The number of cards from the top of the library of the player that the AI of a player knows. */
    private int countKnown(final int index) {
        final MagicGame copy = new MagicGame(game, game.getPlayer(index));
        copy.hideHiddenCards();
        final List<MagicCard> library = copy.getPlayer(0).getLibrary();
        int count = 0;
        while (count < library.size() && library.get(library.size() - 1 - count).isKnown()) {
            count++;
        }
        assertEquals("only from the top", count, library.stream().filter(MagicCard::isKnown).count());
        return count;
    }

    private void checkKnown(final int byPlayer, final int byOpponent) {
        assertEquals(byPlayer, countKnown(0));
        assertEquals(byOpponent, countKnown(1));
    }

    @Test
    public void lookIsForOnePlayer() {
        checkKnown(0, 0);
        game.snapshot();
        final long id = game.getStateId();
        game.doAction(new LookAction(player.getLibrary().getCardsFromTop(2), player, "top"));
        checkKnown(2, 0);
        game.restore();
        checkKnown(0, 0);
        assertEquals(id, game.getStateId());
    }

    @Test
    public void lookAtTheLibraryOfTheOpponent() {
        game.doAction(new LookAction(player.getLibrary().getCardAtTop(), player.getOpponent(), "top"));
        checkKnown(0, 1);
    }

    @Test
    public void revealIsForBoth() {
        game.doAction(new LookAction(player.getLibrary().getCardsFromTop(2), player, "top"));
        game.doAction(new RevealAction(player.getLibrary().getCardAtTop()));
        checkKnown(2, 1);
    }

    @Test
    public void idHasWhoSawTheCard() {
        final MagicGame other = new MagicGame(game, player);
        final MagicGame none = new MagicGame(game, player);
        game.doAction(new LookAction(player.getLibrary().getCardAtTop(), player, "top"));
        other.doAction(new LookAction(other.getPlayer(0).getLibrary().getCardAtTop(), other.getPlayer(1), "top"));
        final long id = player.getLibrary().getContentId();
        assertNotEquals(id, other.getPlayer(0).getLibrary().getContentId());
        assertNotEquals(id, none.getPlayer(0).getLibrary().getContentId());
    }

    /** It can not know what it will see. */
    @Test
    public void lookInTheSearchDoesNotShowHiddenCards() {
        final MagicGame copy = new MagicGame(game, player);
        copy.hideHiddenCards();
        final MagicPlayer searching = copy.getPlayer(0);
        copy.doAction(new LookAction(searching.getLibrary().getCardsFromTop(2), searching, "top"));
        assertTrue(searching.getLibrary().stream().noneMatch(MagicCard::isKnown));
    }

    private void checkQuestion(final MagicEvent first, final Class<?> choice) {
        game.getEvents().clear();
        game.addEvent(first);
        assertTrue(game.advanceToNextEventWithChoice());
        assertEquals(choice, game.getNextEvent().getChoice().getClass());
        checkKnown(1, 0);
        // it stays there, and is still known later
        game.executeNextEvent(new Object[]{"no"});
        checkKnown(1, 0);
    }

    @Test
    public void topCardIsKnownForScry() {
        checkQuestion(new MagicScryEvent(event), MagicScryChoice.class);
    }

    @Test
    public void topCardIsKnownForSurveil() {
        checkQuestion(new MagicSurveilEvent(event), MagicSurveilChoice.class);
    }

    @Test
    public void cardsToChooseFromAreKnown() {
        game.addEvent(MagicTutorTopEvent.toBottom(event, 3, 1));
        checkKnown(3, 0);
        final MagicGame copy = new MagicGame(game, player);
        copy.hideHiddenCards();
        assertFalse(copy.getPlayer(0).getLibrary().get(0).isKnown());
        assertTrue(copy.getEvents().getFirst().getArtificialChoiceResults(copy).stream()
            .noneMatch(it -> it[0].toString().contains("Unknown")));
    }

    private void searchToTop(final boolean isRevealed) {
        game.getEvents().clear();
        game.addEvent(new MagicSearchToLocationEvent(
            event, new MagicTargetChoice("a creature card from your library"), MagicLocationType.TopOfOwnersLibrary, isRevealed
        ));
        game.executeNextEvent(game.getNextEvent().getArtificialChoiceResults(game).get(0));
        assertTrue(player.getLibrary().getCardAtTop().hasType(MagicType.Creature));
    }

    @Test
    public void tutoredCardIsKnownByItsPlayer() {
        searchToTop(false);
        checkKnown(1, 0);
    }

    @Test
    public void revealedTutoredCardIsKnownByBoth() {
        searchToTop(true);
        checkKnown(1, 1);
    }

    @Test
    public void clashRevealsTheTopCardsToBoth() {
        MagicClashEvent.executeClash(game, event);
        checkKnown(1, 1);
        for (final MagicPlayer each : game.getPlayers()) {
            assertEquals(MagicCard.SEEN_BY_ALL, each.getLibrary().getCardAtTop().getSeenBy());
        }
    }

    @Test
    public void shuffledCardsAreNotKnown() {
        game.doAction(new LookAction(player.getLibrary().getCardsFromTop(3), player, "top"));
        game.doAction(new RevealAction(player.getLibrary().getCardAtTop()));
        checkKnown(3, 1);
        final long id = game.getStateId();
        game.snapshot();
        game.doAction(new ShuffleLibraryAction(player));
        checkKnown(0, 0);
        game.restore();
        checkKnown(3, 1);
        assertEquals(id, game.getStateId());
    }

    @Test
    public void shuffledCardsAreHiddenAgainInTheSearch() {
        game.doAction(new RevealAction(player.getLibrary().getCardsFromTop(2)));
        final MagicGame copy = new MagicGame(game, player);
        copy.hideHiddenCards();
        final List<MagicCard> library = copy.getPlayer(0).getLibrary();
        assertEquals(2, library.stream().filter(MagicCard::isKnown).count());
        copy.doAction(new ShuffleLibraryAction(copy.getPlayer(0)));
        assertTrue(library.stream().noneMatch(MagicCard::isKnown));
    }
}
