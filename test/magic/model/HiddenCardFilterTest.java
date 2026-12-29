package magic.model;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.grammar.RulesText;
import magic.model.action.DiscardCardAction;
import magic.model.choice.MagicFromCardFilterChoice;
import magic.model.choice.MagicTargetChoice;
import magic.model.event.MagicEvent;
import magic.model.event.MagicSearchToLocationEvent;
import magic.model.target.MagicOtherTargetFilter;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.target.MagicTargetHint;
import magic.test.TestGameBuilder;

/** The filters of cards in a game as the AI sees it, which does not know the hand of the opponent and the libraries. */
public class HiddenCardFilterTest {

    private MagicGame game;
    private MagicPlayer opponent;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    /** Both players have the same cards, and have discarded a Hill Giant and a Lightning Bolt. */
    @Before
    public void makeGame() {
        final MagicGame real = TestGameBuilder.createDuel().nextGame();
        for (final MagicPlayer player : real.getPlayers()) {
            TestGameBuilder.createPermanent(player, "Grizzly Bears", false, 1);
            TestGameBuilder.addToHand(player, "Hill Giant", 1);
            TestGameBuilder.addToHand(player, "Lightning Bolt", 1);
            TestGameBuilder.addToLibrary(player, "Forest", 2);
            TestGameBuilder.addToLibrary(player, "Hill Giant", 1);
        }
        real.update();
        game = new MagicGame(real, real.getPlayer(0));
        game.hideHiddenCards();
        opponent = game.getPlayer(1);
        for (final MagicPlayer player : game.getPlayers()) {
            for (final MagicCard card : new MagicCardList(player.getHand())) {
                game.doAction(new DiscardCardAction(card, MagicSource.NONE));
            }
        }
        game.update();
    }

    private static int amount(final String text, final MagicPlayer player) {
        return RulesText.GRAMMAR.amount(text).getAmount(player.getPermanents().first(), player);
    }

    @Test
    public void graveyardIsCounted() {
        assertEquals(2, amount("the number of cards in your graveyard", opponent));
        assertEquals(2, amount("card in your graveyard", opponent));
        assertEquals(4, amount("the number of cards in all graveyards", opponent));
        // it is not known what they are
        assertEquals(0, amount("the number of creature cards in your graveyard", opponent));
        assertEquals(1, amount("the number of creature cards in your graveyard", game.getPlayer(0)));
    }

    @SuppressWarnings("unchecked")
    private static int countOther(final String text, final MagicPlayer player) {
        return new MagicOtherTargetFilter((MagicTargetFilter<MagicTarget>)MagicTargetFilterFactory.single(text))
            .filter(player.getPermanents().first(), player, MagicTargetHint.None).size();
    }

    @Test
    public void hiddenCardIsNotAnotherCreatureCard() {
        assertEquals(0, countOther("creature card from your graveyard", opponent));
        assertEquals(1, countOther("creature card from your graveyard", game.getPlayer(0)));
    }

    @SuppressWarnings("unchecked")
    private List<String> search(final String text) {
        final MagicFromCardFilterChoice choice = new MagicFromCardFilterChoice(
            (MagicTargetFilter<MagicCard>)MagicTargetFilterFactory.single(text), 2, true, ""
        );
        final MagicEvent event = new MagicEvent(opponent.getPermanents().first(), opponent, choice, (aGame, aEvent) -> {}, "");
        return List.copyOf(new TreeSet<>(event.getArtificialChoiceResults(game).stream().map(Arrays::toString).toList()));
    }

    @Test
    public void searchOfLibraryFindsCards() {
        // there are two of them, which are hidden again after the choice
        assertEquals(List.of("[Unknown, Unknown]", "[Unknown]", "[]"), search("land card from your library"));
        assertEquals(List.of("[Unknown]", "[]"), search("creature card from your library"));
    }

    @Test
    public void foundCardIsMoved() {
        final MagicEvent event = new MagicSearchToLocationEvent(
            opponent.getPermanents().first(), opponent, new MagicTargetChoice("a land card from your library"), MagicLocationType.OwnersHand
        );
        game.addEvent(event);
        game.executeNextEvent(event.getArtificialChoiceResults(game).get(0));
        assertEquals(1, opponent.getHandSize());
        assertEquals(2, opponent.getLibrary().size());
    }
}
