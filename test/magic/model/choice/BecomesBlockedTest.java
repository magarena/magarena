package magic.model.choice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPermanentState;
import magic.model.MagicPlayer;
import magic.model.action.DeclareBlockersAction;
import magic.model.action.StackResolveAction;
import magic.test.TestGameBuilder;

/** A creature becomes blocked once, by all of its blockers together. */
public class BecomesBlockedTest {

    private static final String BEARS = "Grizzly Bears";
    private static final String ZOMBIES = "Scathe Zombies";
    private static final String ORCS = "Ironclaw Orcs";

    private MagicGame game;

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void newGame() {
        game = TestGameBuilder.createDuel().nextGame();
    }

    private MagicPermanent put(final MagicPlayer player, final String name) {
        final MagicPermanent permanent = TestGameBuilder.createPermanent(player, name);
        game.update();
        return permanent;
    }

    private MagicPermanent[] declare(final MagicPermanent attacker, final String... names) {
        attacker.setState(MagicPermanentState.Attacking);
        final MagicPlayer defender = attacker.getOpponent();
        final MagicPermanent[] blockers = new MagicPermanent[names.length];
        final MagicCombatCreature[] creatures = new MagicCombatCreature[names.length + 1];
        creatures[0] = new MagicCombatCreature(attacker);
        for (int i = 0; i < names.length; i++) {
            blockers[i] = put(defender, names[i]);
            creatures[i + 1] = new MagicCombatCreature(blockers[i]);
        }
        final MagicDeclareBlockersResult result = new MagicDeclareBlockersResult(0, 0);
        result.add(creatures);
        game.doAction(new DeclareBlockersAction(defender, result));
        return blockers;
    }

    private void resolveAll() {
        while (game.hasNextEvent() || !game.getStack().isEmpty() || !game.getPendingTriggers().isEmpty()) {
            if (game.hasNextEvent()) {
                game.executeNextEvent();
            } else if (!game.getStack().isEmpty()) {
                game.doAction(new StackResolveAction());
            } else {
                game.checkStatePutTriggers();
            }
        }
        game.update();
    }

    private void check(final String expected, final String attacker, final String... blockers) {
        newGame();
        final MagicPermanent permanent = put(game.getPlayer(0), attacker);
        declare(permanent, blockers);
        resolveAll();
        assertEquals(
            attacker + " blocked by " + String.join(", ", blockers), expected, permanent.getPower() + "/" + permanent.getToughness()
        );
    }

    @Test
    public void oneOrMore() {
        for (final String[] each : new String[][] {
            {"Serra Inquisitors", ZOMBIES, "3/3", "5/3"},
            {"Amphibious Kavu", ZOMBIES, "2/2", "5/5"},
            {"Dwarven Soldier", ORCS, "2/1", "2/3"},
        }) {
            check(each[2], each[0], BEARS);
            check(each[2], each[0], BEARS, BEARS);
            check(each[3], each[0], each[1]);
            check(each[3], each[0], each[1], each[1]);
            check(each[3], each[0], each[1], BEARS);
            check(each[3], each[0], BEARS, each[1]);
        }
    }

    @Test
    public void rampage() {
        check("6/4", "Craw Giant", BEARS);
        check("8/6", "Craw Giant", BEARS, BEARS);
        check("10/8", "Craw Giant", BEARS, BEARS, BEARS);
        check("6/8", "Wolverine Pack", BEARS, BEARS, BEARS);
    }

    @Test
    public void forEachCreatureBlockingIt() {
        check("2/2", "Elvish Berserker", BEARS);
        check("4/4", "Elvish Berserker", BEARS, BEARS, BEARS);
        check("6/6", "Berserk Murlodont", BEARS, BEARS, BEARS);
    }

    @Test
    public void undo() {
        final MagicPermanent attacker = put(game.getPlayer(0), "Craw Giant");
        game.snapshot();
        final MagicPermanent[] blockers = declare(attacker, BEARS, BEARS);
        assertTrue(attacker.isBlocked());
        assertEquals(2, attacker.numBlockingCreatures());
        for (final MagicPermanent blocker : blockers) {
            assertTrue(blocker.isBlocking());
            assertEquals(attacker, blocker.getBlockedCreature());
        }
        game.restore();
        assertFalse(attacker.isBlocked());
        assertEquals(0, attacker.numBlockingCreatures());
        for (final MagicPermanent blocker : blockers) {
            assertFalse(blocker.isBlocking());
            assertEquals(MagicPermanent.NONE, blocker.getBlockedCreature());
        }
    }
}
