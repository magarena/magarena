package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.AttachAction;
import magic.model.action.ChangeChosenPlayerAction;
import magic.model.action.CounterItemOnStackAction;
import magic.model.action.GainControlAction;
import magic.model.action.PlayCardFromStackAction;
import magic.model.action.PutItemOnStackAction;
import magic.model.action.RemoveFromPlayAction;
import magic.model.action.SoulbondAction;
import magic.model.action.StackResolveAction;
import magic.model.action.TransformAction;
import magic.model.stack.MagicCardOnStack;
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

    /** The creature returns to its first controller, and the equipment of it leaves at the same time. */
    @Test
    public void auraThatGaveControl() {
        final MagicPermanent creature = TestGameBuilder.createPermanent(player.getOpponent(), "Grizzly Bears");
        final MagicPermanent axe = TestGameBuilder.createPermanent(player, "Bonesplitter");
        final MagicCard card = new MagicCard(CardDefinitions.getCard("Domestication"), player, game.getUniqueId());
        final PlayCardFromStackAction play =
            new PlayCardFromStackAction(new MagicCardOnStack(card, player, MagicPayedCost.NO_COST), creature);
        game.doAction(play);
        final MagicPermanent aura = play.getPermanent();
        game.update();
        game.doAction(new AttachAction(axe, creature));
        game.update();
        assertTrue(player.controlsPermanent(creature));
        checkUndone(() -> {
            game.doAction(new RemoveFromPlayAction(axe, MagicLocationType.Graveyard));
            game.doAction(new RemoveFromPlayAction(aura, MagicLocationType.Graveyard));
            game.update();
            assertTrue(player.getOpponent().controlsPermanent(creature));
        });
        assertTrue(player.controlsPermanent(creature));
        assertTrue("is enchanted", creature.getAuraPermanents().contains(aura));
        assertTrue("is equipped", creature.getEquipmentPermanents().contains(axe));
    }

    private MagicCardOnStack cast(final String name) {
        final MagicCard card = new MagicCard(CardDefinitions.getCard(name), player, game.getUniqueId());
        final MagicCardOnStack spell = new MagicCardOnStack(card, player, MagicPayedCost.NO_COST);
        game.doAction(new PutItemOnStackAction(spell));
        return spell;
    }

    /** The AI lets a spell resolve, undoes it and then counters it. */
    @Test
    public void resolvedThenCountered() {
        final MagicCardOnStack spell = cast("Hill Giant");
        game.getEvents().clear();
        checkUndone(() -> game.doAction(new StackResolveAction()));
        game.doAction(new CounterItemOnStackAction(spell));
        assertTrue(player.getGraveyard().contains(spell.getCard()));
    }

    /** It keeps the destination of the card for after the flip. */
    @Test
    public void resolvedMoltenBirth() {
        final MagicCardOnStack spell = cast("Molten Birth");
        game.getEvents().clear();
        checkUndone(() -> game.doAction(new StackResolveAction()));
        assertEquals(MagicLocationType.Graveyard, spell.getMoveLocation());
    }

    @Test
    public void chosenTarget() {
        final MagicCardOnStack spell = cast("Lightning Bolt");
        checkUndone(() -> game.executeNextEvent(new Object[] {bears}));
        assertTrue(spell.isChoosing());
    }
}
