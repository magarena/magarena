package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.BecomesAction;
import magic.model.action.MagicPermanentAction;
import magic.model.action.MagicPlayMod;
import magic.model.action.PlayCardFromStackAction;
import magic.model.event.PermanentSpecParser;
import magic.model.mstatic.MagicStatic;
import magic.model.stack.MagicCardOnStack;
import magic.model.target.MagicTarget;
import magic.test.TestGameBuilder;

/** The AI finds states it has seen before by their id, so equal states need equal ids and others do not. */
public class StateIdTest {

    private static final String[] MODS = {
        "It is a black Zombie in addition to its other colors and types",
        "It's a Zombie in addition to its other creature types",
        "It's a Spirit in addition to its other types",
        "It's an artifact in addition to its other types",
        "It is black and is a Nightmare in addition to its other creature types",
    };

    private static final String[] KINDS = {
        "Forest",
        "Island",
        "colorless Forest land",
        "black creature",
        "white creature",
        "black Zombie creature",
        "black Spirit creature",
        "black Zombie artifact creature",
    };

    private MagicGame game;
    private MagicPermanent permanent;

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void newGame() {
        game = TestGameBuilder.createDuel().nextGame();
        final MagicPlayer player = game.getPlayer(0);
        final MagicCard card = new MagicCard(CardDefinitions.getCard("Mountain"), player, 1000);
        permanent = new MagicPermanent(1001, card, player);
        game.doAction(new PlayCardFromStackAction(new MagicCardOnStack(card, player, MagicPayedCost.NOT_SPELL)) {
            @Override
            protected MagicPermanent createPermanent(final MagicGame aGame) {
                return permanent;
            }
        });
        game.getEvents().clear();
        game.update();
    }

    private long idAfter(final MagicPermanentAction action) {
        final MagicGame copy = new MagicGame(game, game.getPlayer(0));
        action.doAction(permanent.map(copy));
        copy.update();
        return copy.getStateId();
    }

    private static MagicPermanentAction become(final String kind, final boolean isAddition) {
        final PermanentSpecParser spec = new PermanentSpecParser(kind, isAddition);
        return perm -> perm.getGame().doAction(spec.getAction(perm));
    }

    private void check(final String text, final MagicPermanentAction action, final Set<Long> ids) {
        final long id = idAfter(action);
        assertEquals(text, id, idAfter(action));
        assertTrue(text + " has the id of another change", ids.add(id));
    }

    @Test
    public void whatPermanentIsInAddition() {
        final Set<Long> ids = new HashSet<>();
        for (final String text : MODS) {
            check(text, perm -> {
                for (final MagicPermanentAction mod : MagicPlayMod.build(text)) {
                    mod.doAction(perm);
                }
            }, ids);
        }
    }

    @Test
    public void whatPermanentBecomes() {
        final Set<Long> ids = new HashSet<>();
        for (final String kind : KINDS) {
            check(kind, become(kind, false), ids);
        }
        check("in addition", become("black Zombie creature", true), ids);
    }

    @Test
    public void whatPowerAndToughnessBecome() {
        final Set<Long> ids = new HashSet<>();
        for (final int[] pt : new int[][]{{2, 2}, {2, 3}, {3, 2}}) {
            for (final boolean duration : new boolean[]{MagicStatic.UntilEOT, MagicStatic.Forever}) {
                check(pt[0] + "/" + pt[1] + " " + duration, perm -> perm.getGame().doAction(new BecomesAction(
                    perm, pt, EnumSet.of(MagicSubType.Zombie), EnumSet.of(MagicType.Creature), duration
                )), ids);
            }
        }
    }

    private long idOnStack(final int kicker, final MagicTarget target) {
        final MagicPayedCost cost = new MagicPayedCost();
        cost.setKicker(kicker);
        cost.set(target);
        final MagicPlayer player = game.getPlayer(0);
        final MagicCard card = new MagicCard(CardDefinitions.getCard("Lightning Bolt"), player, 2000);
        game.getStack().push(new MagicCardOnStack(card, player, cost));
        final MagicGame copy = new MagicGame(game, player);
        game.getStack().pop();
        return copy.getStateId();
    }

    @Test
    public void spellWithPayedCost() {
        final Set<Long> ids = new HashSet<>();
        for (final int kicker : new int[]{0, 1, 2}) {
            for (final MagicTarget target : new MagicTarget[]{permanent, game.getPlayer(0), game.getPlayer(1)}) {
                final long id = idOnStack(kicker, target);
                final String text = "kicker " + kicker + " target " + target;
                assertEquals(text, id, idOnStack(kicker, target));
                assertTrue(text + " has the id of another cost", ids.add(id));
            }
        }
    }
}
