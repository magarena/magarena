package magic.model;

import static org.junit.Assert.assertEquals;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.event.MagicDiscardEvent;
import magic.model.event.MagicDiscardHandEvent;
import magic.model.event.MagicEvent;
import magic.test.TestGameBuilder;

/** If a spell or ability an opponent controls causes you to discard SN, put it onto the battlefield instead. */
public class OpponentDiscardTest {

    private static final String[] NAMES = {"Loxodon Smiter", "Obstinate Baloth", "Wilt-Leaf Liege"};

    private MagicGame game;
    private MagicPlayer player;
    private MagicPlayer opponent;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void makeGame() {
        game = TestGameBuilder.createDuel().nextGame();
        player = game.getPlayer(0);
        opponent = game.getPlayer(1);
        for (final MagicPlayer each : game.getPlayers()) {
            TestGameBuilder.createPermanent(each, "Grizzly Bears");
        }
        for (final String name : NAMES) {
            CardDefinitions.getCard(name).loadAbilities();
            TestGameBuilder.addToHand(player, name);
        }
        game.update();
    }

    private static MagicPermanent bearsOf(final MagicPlayer owner) {
        return owner.getPermanents().first();
    }

    private void run(final MagicEvent first) {
        game.addEvent(first);
        while (game.hasNextEvent()) {
            final MagicEvent event = game.getNextEvent();
            game.executeNextEvent(event.hasChoice() ? event.getArtificialChoiceResults(game).get(0) : MagicEvent.NO_CHOICE_RESULTS);
        }
        game.update();
    }

    private void check(final int inHand, final int inGraveyard, final int onBattlefield) {
        assertEquals("hand", inHand, player.getHandSize());
        assertEquals("graveyard", inGraveyard, player.getGraveyard().size());
        // and the Grizzly Bears
        assertEquals("battlefield", onBattlefield + 1, player.getPermanents().size());
    }

    @Test
    public void handByOpponent() {
        run(new MagicDiscardHandEvent(bearsOf(opponent), player));
        check(0, 0, 3);
    }

    @Test
    public void handByYourself() {
        run(new MagicDiscardHandEvent(bearsOf(player), player));
        check(0, 3, 0);
    }

    @Test
    public void oneByOpponent() {
        run(new MagicDiscardEvent(bearsOf(opponent), player));
        check(2, 0, 1);
    }

    @Test
    public void oneByYourself() {
        run(new MagicDiscardEvent(bearsOf(player), player));
        check(2, 1, 0);
    }

    /** The source of the last effect made equal states differ. */
    @Test
    public void sourceOfEffectIsNotPartOfStateId() {
        final long before = game.getStateId();
        run(new MagicEvent(bearsOf(opponent), (aGame, event) -> {}, ""));
        assertEquals(before, game.getStateId());
    }
}
