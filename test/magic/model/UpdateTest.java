package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.model.action.ChangeCountersAction;
import magic.model.action.GainControlAction;
import magic.model.phase.MagicMainPhase;
import magic.test.TestGameBuilder;

/** After an update the game is up to date, another one changes nothing. */
public class UpdateTest {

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
        game.setPhase(MagicMainPhase.getFirstInstance());
        player = game.getPlayer(0);
        opponent = game.getPlayer(1);
    }

    private void checkUpToDate() {
        final long id = game.getStateId();
        game.update();
        assertEquals(id, game.getStateId());
    }

    /** The triggers are in the order of the permanents of each player. */
    @Test
    public void newController() {
        // first, so that its trigger goes from after the one of the other to before it
        TestGameBuilder.createPermanent(opponent, "Blood Artist");
        final MagicPermanent artist = TestGameBuilder.createPermanent(player, "Blood Artist");
        game.update();
        checkUpToDate();

        game.doAction(new GainControlAction(opponent, artist));
        game.update();
        assertTrue(opponent.controlsPermanent(artist));
        assertFalse(player.controlsPermanent(artist));
        checkUpToDate();
    }

    /** What depends on a creature is up to date once it has died. */
    @Test
    public void stateBasedAction() {
        final MagicPermanent lord = TestGameBuilder.createPermanent(player, "Goblin King");
        final MagicPermanent goblin = TestGameBuilder.createPermanent(player, "Raging Goblin");
        game.update();
        assertEquals(2, goblin.getPower());

        game.doAction(new ChangeCountersAction(player, lord, MagicCounterType.MinusOne, 2));
        game.update();
        game.checkStatePutTriggers();
        assertFalse(player.controlsPermanent(lord));
        assertEquals(1, goblin.getPower());
        checkUpToDate();
    }
}
