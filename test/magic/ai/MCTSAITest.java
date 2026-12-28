package magic.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.data.LRUCache;
import magic.model.MagicGame;
import magic.model.MagicPlayer;
import magic.model.MagicRandom;
import magic.model.action.DrawAction;
import magic.model.phase.MagicMainPhase;
import magic.test.TestGameBuilder;

public class MCTSAITest {

    private static final List<Object[]> CHOICES = Arrays.asList(new Object[]{"a"}, new Object[]{"b"});

    private MagicGame game;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void makeGame() {
        game = TestGameBuilder.createDuel(MagicAIImpl.MCTS, 1).nextGame();
        for (final MagicPlayer player : game.getPlayers()) {
            TestGameBuilder.addToLibrary(player, "Plains", 10);
            TestGameBuilder.createPermanent(player, "Rupture Spire", false, 4);
            TestGameBuilder.createPermanent(player, "Grizzly Bears", false, 2);
            TestGameBuilder.addToHand(player, "Glory Seeker", 2);
        }
        game.setTurnPlayer(game.getPlayer(1));
        game.setPhase(MagicMainPhase.getFirstInstance());
        // stops at the first decision with more than one choice
        assertTrue(game.advanceToNextEventWithChoices().size() > 1);
    }

    private static void addResult(final MCTSGameTree root, final MCTSGameTree child, final double score) {
        child.updateScore(null, score);
        root.updateScore(child, score);
    }

    private void checkVirtualLoss(final MagicPlayer scorePlayer, final boolean isAI) {
        final MagicGame copy = new MagicGame(game, scorePlayer);
        final MCTSGameTree root = MCTSGameTree.getNode(new LRUCache<>(1), copy, CHOICES);
        root.setDetails(new MCTSNodeDetails(copy, CHOICES));
        assertEquals(isAI, root.isAI());
        final MCTSGameTree child = root.addChild();
        final MCTSGameTree other = root.addChild();
        for (final double score : new double[]{0.25, 0.75}) {
            addResult(root, child, score);
            addResult(root, other, score);
        }
        final double value = child.getV();
        child.recordVirtualLoss();
        assertTrue("value goes from " + value + " to " + child.getV(), child.getV() < value);
        assertTrue(child.getUCT() < other.getUCT());
        child.removeVirtualLoss();
        assertEquals(value, child.getV(), 1e-9);
    }

    @Test
    public void cardsDrawnInTheTreeAreKnownInThePlayout() {
        final MagicGame copy = new MagicGame(game, game.getPlayer(0));
        copy.hideHiddenCards();
        for (final MagicPlayer player : copy.getPlayers()) {
            copy.doAction(new DrawAction(player));
        }
        copy.showRandomizedHiddenCards(new MagicRandom(1));
        for (final MagicPlayer player : copy.getPlayers()) {
            assertEquals(2, player.getPrivateHand().stream().filter(card -> card.getName().equals("Glory Seeker")).count());
            assertEquals(1, player.getPrivateHand().stream().filter(card -> card.getName().equals("Plains")).count());
            assertEquals(9, player.getLibrary().stream().filter(card -> card.getName().equals("Plains")).count());
        }
    }

    @Test
    public void virtualLossIsALossForTheAI() {
        checkVirtualLoss(game.getNextEvent().getPlayer(), true);
    }

    @Test
    public void virtualLossIsALossForTheOpponent() {
        checkVirtualLoss(game.getNextEvent().getPlayer().getOpponent(), false);
    }

    @Test
    public void lostMoveIsOnlyChosenIfAllAreLost() {
        final MagicGame copy = new MagicGame(game, game.getNextEvent().getPlayer());
        final MCTSGameTree root = MCTSGameTree.getNode(new LRUCache<>(1), copy, CHOICES);
        root.setDetails(new MCTSNodeDetails(copy, CHOICES));
        final MCTSGameTree often = root.addChild();
        final MCTSGameTree once = root.addChild();
        for (int i = 0; i < 10; i++) {
            addResult(root, often, 0.75);
        }
        addResult(root, once, 0.25);
        assertTrue(often.getDecision() > once.getDecision());
        often.setAILose(1);
        assertTrue(often.getDecision() < once.getDecision());
        once.setAILose(1);
        assertTrue(often.getDecision() > once.getDecision());
        once.setAIWin(1);
        assertTrue(often.getDecision() < once.getDecision());
    }

    private static Object get(final Class<?> type, final Object object, final String name) throws Exception {
        final Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static int checkVisits(final MCTSGameTree node) {
        assertTrue("visited without a result", node.getNumSim() == 0 || node.hasDetails() || node.isSolved());
        int count = 1;
        for (final MCTSGameTree child : node) {
            count += checkVisits(child);
        }
        return count;
    }

    /** The nodes are kept for the next decision. */
    @Test
    public void noVirtualLossIsLeftAfterTheSearch() throws Exception {
        final MCTSAI ai = new MCTSAI(false);
        ai.findNextEventChoiceResults(game, game.getNextEvent().getPlayer());
        final LRUCache<?, ?> cache = (LRUCache<?, ?>) get(MCTSAI.class, ai, "CACHE");
        assertTrue(cache.size() > 0);
        MCTSGameTree root = (MCTSGameTree) cache.values().iterator().next();
        for (Object parent = root; parent != null; parent = get(MCTSGameTree.class, root, "parent")) {
            root = (MCTSGameTree) parent;
        }
        assertTrue(checkVisits(root) > 1);
    }
}
