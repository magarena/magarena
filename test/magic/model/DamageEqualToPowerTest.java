package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.util.List;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.ChangeStateAction;
import magic.model.action.PlayCardFromStackAction;
import magic.model.event.MagicEvent;
import magic.model.phase.MagicMainPhase;
import magic.model.stack.MagicCardOnStack;
import magic.model.target.MagicTarget;
import magic.model.trigger.MagicTriggerType;
import magic.test.TestGameBuilder;

/** The AI picks a target for damage that depends on another permanent than the source, while the trigger is put on the stack. */
public class DamageEqualToPowerTest {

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

    /** In a copy as well, as the event is another one there. The target is in the first of the choices. */
    private void checkPicked(final MagicTarget target, final int targetIndex, final int numChoices) {
        game.checkStatePutTriggers();
        for (final MagicGame each : new MagicGame[]{game, new MagicGame(game, player)}) {
            each.setFastChoices(true);
            final MagicEvent event = each.getNextEvent();
            final List<Object[]> choices = event.getArtificialChoiceResults(each);
            assertEquals(numChoices, choices.size());
            assertSame(each.map(new Object[]{target})[0], choices.get(0)[targetIndex]);
        }
    }

    /** 3 damage is enough for the Giant and not for the Wurm. */
    private MagicPermanent createTargets() {
        TestGameBuilder.createPermanent(opponent, "Craw Wurm");
        return TestGameBuilder.createPermanent(opponent, "Hill Giant");
    }

    @Test
    public void warstormSurge() {
        TestGameBuilder.createPermanent(player, "Warstorm Surge");
        final MagicPermanent giant = createTargets();
        final MagicPermanent entered = TestGameBuilder.createPermanent(player, "Hill Giant");
        game.update();
        game.executeTrigger(MagicTriggerType.WhenOtherComesIntoPlay, entered);
        checkPicked(giant, 0, 1);
    }

    @Test
    public void gruulRagebeast() {
        TestGameBuilder.createPermanent(player, "Gruul Ragebeast");
        final MagicPermanent giant = createTargets();
        final MagicPermanent entered = TestGameBuilder.createPermanent(player, "Hill Giant");
        game.update();
        game.executeTrigger(MagicTriggerType.WhenOtherComesIntoPlay, entered);
        checkPicked(giant, 0, 1);
    }

    @Test
    public void stalkingVengeance() {
        TestGameBuilder.createPermanent(player, "Stalking Vengeance");
        final MagicPermanent died = TestGameBuilder.createPermanent(player, "Hill Giant");
        game.update();
        game.executeTrigger(MagicTriggerType.WhenOtherDies, died);
        checkPicked(opponent, 0, 1);
    }

    @Test
    public void laccolithRig() {
        final MagicPermanent giant = createTargets();
        final MagicPermanent attacker = TestGameBuilder.createPermanent(player, "Hill Giant");
        // not with TestGameBuilder, there it is destroyed before it can be attached
        final MagicCard rig = new MagicCard(CardDefinitions.getCard("Laccolith Rig"), player, 1);
        game.doAction(new PlayCardFromStackAction(new MagicCardOnStack(rig, player, MagicPayedCost.NOT_SPELL), attacker));
        game.update();
        assertEquals(1, attacker.getAuraPermanents().size());
        game.doAction(ChangeStateAction.Set(attacker, MagicPermanentState.Blocked));
        // or not to deal damage
        checkPicked(giant, 1, 2);
    }
}
