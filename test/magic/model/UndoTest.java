package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.model.action.AttachAction;
import magic.model.action.ChangeChosenPlayerAction;
import magic.model.action.GainControlAction;
import magic.model.action.SoulbondAction;
import magic.model.action.TransformAction;
import magic.test.TestGameBuilder;

/** The minimax AI plays on and then undoes it, after which the game has to be as it was before. */
public class UndoTest {

    private MagicGame game;
    private MagicPlayer player;
    private MagicPermanent bears;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void makeGame() {
        game = TestGameBuilder.createDuel().nextGame();
        player = game.getPlayer(0);
        bears = TestGameBuilder.createPermanent(player, "Grizzly Bears");
        game.update();
    }

    private void checkUndone(final Runnable change) {
        final long before = game.getStateId();
        game.snapshot();
        change.run();
        game.update();
        assertNotEquals("nothing changed", before, game.getStateId());
        game.restore();
        assertEquals(before, game.getStateId());
    }

    @Test
    public void controlOfSummoned() {
        bears.setState(MagicPermanentState.Summoned);
        game.update();
        checkUndone(() -> game.doAction(new GainControlAction(player.getOpponent(), bears)));
        assertTrue(bears.hasState(MagicPermanentState.Summoned));
    }

    @Test
    public void controlOfNotSummoned() {
        bears.clearState(MagicPermanentState.Summoned);
        game.update();
        checkUndone(() -> game.doAction(new GainControlAction(player.getOpponent(), bears)));
        assertFalse(bears.hasState(MagicPermanentState.Summoned));
    }

    @Test
    public void unattachThenTransform() {
        final MagicPermanent blade = TestGameBuilder.createPermanent(player, "Elbrus, the Binding Blade");
        game.doAction(new AttachAction(blade, bears));
        game.update();
        checkUndone(() -> {
            game.doAction(new AttachAction(blade, MagicPermanent.NONE));
            game.doAction(new TransformAction(blade));
        });
        assertEquals(bears, blade.getEquippedCreature());
        assertTrue(bears.getEquipmentPermanents().contains(blade));
    }

    @Test
    public void chosenPlayer() {
        checkUndone(() -> game.doAction(new ChangeChosenPlayerAction(bears, player.getOpponent())));
    }

    @Test
    public void paired() {
        final MagicPermanent other = TestGameBuilder.createPermanent(player, "Air Elemental");
        game.update();
        checkUndone(() -> game.doAction(new SoulbondAction(bears, other, true)));
    }
}
