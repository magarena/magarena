package magic.model;

import static org.junit.Assert.assertEquals;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.model.action.CleanupTurnTriggersAction;
import magic.model.event.MagicEvent;
import magic.model.event.MagicPermanentActivation;
import magic.test.TestGameBuilder;

/** "... can't block SN this turn" is only for the target or the group, and only for SN. */
public class CantBlockSNTest {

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
    }

    private MagicPermanent put(final MagicPlayer controller, final String name) {
        final MagicPermanent permanent = TestGameBuilder.createPermanent(controller, name);
        game.update();
        return permanent;
    }

    private void activate(final MagicPermanent permanent, final Object... choiceResults) {
        final MagicPermanentActivation activation =
            (MagicPermanentActivation)permanent.getCardDefinition().getActivations().iterator().next();
        final MagicEvent event = activation.getPermanentEvent(permanent, MagicPayedCost.NO_COST);
        game.addEvent(event);
        game.executeNextEvent(choiceResults);
        game.update();
    }

    private static void check(final boolean expected, final MagicPermanent blocker, final MagicPermanent attacker) {
        assertEquals(blocker + " can block " + attacker, expected, blocker.canBlock(attacker));
    }

    @Test
    public void onlyTheTarget() {
        for (final String name : new String[]{"Duct Crawler", "Spin Engine", "Shrewd Hatchling", "Kozilek's Pathfinder"}) {
            makeGame();
            final MagicPermanent attacker = put(player, name);
            final MagicPermanent otherAttacker = put(player, "Hill Giant");
            final MagicPermanent target = put(opponent, "Grizzly Bears");
            final MagicPermanent other = put(opponent, "Glory Seeker");
            check(true, target, attacker);
            activate(attacker, target);
            check(false, target, attacker);
            check(true, target, otherAttacker);
            check(true, other, attacker);
            check(true, put(opponent, "Goblin Piker"), attacker);
        }
    }

    @Test
    public void twoTargets() {
        final MagicPermanent attacker = put(player, "Duct Crawler");
        final MagicPermanent one = put(opponent, "Grizzly Bears");
        final MagicPermanent two = put(opponent, "Glory Seeker");
        final MagicPermanent other = put(opponent, "Goblin Piker");
        activate(attacker, one);
        activate(attacker, two);
        check(false, one, attacker);
        check(false, two, attacker);
        check(true, other, attacker);
    }

    @Test
    public void group() {
        final MagicPermanent attacker = put(player, "Sabertooth Alley Cat");
        final MagicPermanent bears = put(opponent, "Grizzly Bears");
        final MagicPermanent wall = put(opponent, "Wall of Stone");
        activate(attacker);
        check(false, bears, attacker);
        check(true, wall, attacker);
        check(false, put(opponent, "Goblin Piker"), attacker);
    }

    @Test
    public void untilEndOfTurn() {
        final MagicPermanent attacker = put(player, "Duct Crawler");
        final MagicPermanent target = put(opponent, "Grizzly Bears");
        activate(attacker, target);
        check(false, target, attacker);
        game.doAction(new CleanupTurnTriggersAction());
        game.update();
        check(true, target, attacker);
    }

    @Test
    public void copyAndUndo() {
        final MagicPermanent attacker = put(player, "Duct Crawler");
        final MagicPermanent target = put(opponent, "Grizzly Bears");
        final MagicPermanent other = put(opponent, "Glory Seeker");
        game.snapshot();
        activate(attacker, target);
        final MagicGame copy = new MagicGame(game, player);
        copy.update();
        check(false, target.map(copy), attacker.map(copy));
        check(true, other.map(copy), attacker.map(copy));
        game.restore();
        game.update();
        check(true, target, attacker);
    }
}
