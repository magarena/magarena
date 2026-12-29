package magic.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

import org.junit.After;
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

    @After
    public void resetHiddenBranch() {
        Arrays.fill(MCTSAI.HIDDEN_BRANCH, MCTSAI.HiddenBranch.OFF);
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
        // a win that is not certain has neither details nor is it solved, but it always has the same score
        assertTrue("visited without a result",
            node.getNumSim() == 0 || node.hasDetails() || node.isSolved() || node.getAvg() == 1.0);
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

    /** Player 1 has priority in its main phase with a hand and library of that card. */
    private static MagicGame makeMainPhase(final String card, final int lands) {
        final MagicGame main = TestGameBuilder.createDuel(MagicAIImpl.MCTS, 1).nextGame();
        for (final MagicPlayer player : main.getPlayers()) {
            TestGameBuilder.addToLibrary(player, card, 10);
            TestGameBuilder.addToHand(player, card, 2);
            if (lands > 0) {
                TestGameBuilder.createPermanent(player, "Plains", false, lands);
            }
        }
        main.setTurnPlayer(main.getPlayer(1));
        main.setPhase(MagicMainPhase.getFirstInstance());
        assertTrue(main.advanceToNextEventWithChoice());
        assertEquals(main.getPlayer(1), main.getNextEvent().getPlayer());
        return main;
    }

    private static MagicGame makeKnown() {
        final MagicGame main = makeMainPhase("Glory Seeker", 4);
        return new MagicGame(main, main.getPlayer(0));
    }

    /** The game as seen by the player that does not have priority, which does not know the hand of the other one. */
    private static MagicGame hide(final MagicGame main) {
        final MagicGame copy = new MagicGame(main, main.getPlayer(0));
        copy.hideHiddenCards();
        return copy;
    }

    @Test
    public void opponentCanPlayHiddenCardIfEnabled() {
        final MagicGame main = makeMainPhase("Glory Seeker", 4);
        assertFalse(MCTSAI.canPlayHiddenCard(hide(main)));
        for (final MCTSAI.HiddenBranch setting : List.of(MCTSAI.HiddenBranch.MAIN, MCTSAI.HiddenBranch.ALL)) {
            Arrays.fill(MCTSAI.HIDDEN_BRANCH, setting);
            assertTrue(MCTSAI.canPlayHiddenCard(hide(main)));
            // the hand is known
            assertFalse(MCTSAI.canPlayHiddenCard(new MagicGame(main, main.getPlayer(0))));
            // it is the AI that has to choose
            assertFalse(MCTSAI.canPlayHiddenCard(new MagicGame(main, main.getPlayer(1))));
        }
    }

    @Test
    public void hiddenCardOutsideOfMainPhase() {
        final MagicGame copy = hide(makeMainPhase("Glory Seeker", 4));
        copy.setTurnPlayer(copy.getPlayer(0));
        MCTSAI.HIDDEN_BRANCH[0] = MCTSAI.HiddenBranch.MAIN;
        assertFalse(MCTSAI.canPlayHiddenCard(copy));
        MCTSAI.HIDDEN_BRANCH[0] = MCTSAI.HiddenBranch.ALL;
        assertTrue(MCTSAI.canPlayHiddenCard(copy));
        // no land and no mana
        final MagicGame noMana = hide(makeMainPhase("Glory Seeker", 0));
        assertTrue(MCTSAI.canPlayHiddenCard(noMana));
        noMana.setTurnPlayer(noMana.getPlayer(0));
        assertFalse(MCTSAI.canPlayHiddenCard(noMana));
    }

    @Test
    public void hiddenBranchIsForEachPlayer() {
        final MagicGame copy = hide(makeMainPhase("Glory Seeker", 4));
        MCTSAI.HIDDEN_BRANCH[1] = MCTSAI.HiddenBranch.ALL;
        assertFalse(MCTSAI.canPlayHiddenCard(copy));
        MCTSAI.HIDDEN_BRANCH[0] = MCTSAI.HiddenBranch.ALL;
        assertTrue(MCTSAI.canPlayHiddenCard(copy));
    }

    @Test
    public void hiddenCardIsPlayedOnlyIfItCanBe() {
        for (int seed = 1; seed <= 20; seed++) {
            final MagicGame copy = hide(makeMainPhase("Glory Seeker", 4));
            assertTrue(MCTSAI.playHiddenCard(copy, seed, new MagicRandom(seed)));
            assertEquals(0, copy.getPriorityPassedCount());
            assertEquals("Glory Seeker", copy.getNextEvent().getSource().getName());

            // not enough mana
            assertFalse(MCTSAI.playHiddenCard(hide(makeMainPhase("Glory Seeker", 1)), seed, new MagicRandom(seed)));
            // it can be played but is not hidden
            final MagicGame known = makeKnown();
            assertFalse(MCTSAI.playHiddenCard(known, seed, new MagicRandom(seed)));
        }
    }

    @Test
    public void nodeIsNotSolvedIfHiddenCardCanBePlayed() {
        for (final MCTSAI.HiddenBranch setting : MCTSAI.HiddenBranch.values()) {
            Arrays.fill(MCTSAI.HIDDEN_BRANCH, setting);
            final MagicGame copy = hide(makeMainPhase("Glory Seeker", 4));
            final MCTSGameTree root = MCTSGameTree.getNode(new LRUCache<>(1), copy, CHOICES);
            root.setDetails(new MCTSNodeDetails(copy, CHOICES));
            for (int i = 0; i < CHOICES.size(); i++) {
                root.incLose(1);
            }
            assertEquals(setting == MCTSAI.HiddenBranch.OFF, root.isAIWin());
        }
    }

    /** Returns the simulations of hidden cards. */
    private static int checkHidden(final MCTSGameTree node) {
        final MCTSGameTree hidden = node.getHidden();
        int count = 0;
        int sims = 0;
        if (hidden != null) {
            assertFalse(node.isAI());
            assertFalse(hidden.hasDetails());
            assertFalse(hidden.isSolved());
            count = hidden.getNumSim();
            sims = hidden.getNumSim();
        }
        for (final MCTSGameTree child : node) {
            sims += child.getNumSim();
            count += checkHidden(child);
        }
        // each simulation is counted at one child, except for those that ended at the node
        assertTrue(sims + " of " + node.getNumSim(), sims <= node.getNumSim());
        return count;
    }

    /** With assertions this checks also that the replay of each path stops at the same nodes as the tree. */
    @Test
    public void searchTriesHiddenCards() throws Exception {
        for (final MCTSAI.HiddenBranch setting : MCTSAI.HiddenBranch.values()) {
            Arrays.fill(MCTSAI.HIDDEN_BRANCH, setting);
            final MCTSAI ai = new MCTSAI(false);
            ai.findNextEventChoiceResults(game, game.getNextEvent().getPlayer());
            final LRUCache<?, ?> cache = (LRUCache<?, ?>) get(MCTSAI.class, ai, "CACHE");
            MCTSGameTree root = (MCTSGameTree) cache.values().iterator().next();
            for (Object parent = root; parent != null; parent = get(MCTSGameTree.class, root, "parent")) {
                root = (MCTSGameTree) parent;
            }
            assertTrue(checkVisits(root) > 1);
            assertEquals(setting != MCTSAI.HiddenBranch.OFF, checkHidden(root) > 0);
        }
    }

    @Test
    public void winIsNotSolvedIfOpponentHasHiddenCards() {
        final MagicGame main = makeMainPhase("Glory Seeker", 4);
        final MagicGame hidden = hide(main);
        final MagicGame known = new MagicGame(main, main.getPlayer(0));
        final MagicGame noHand = hide(main);
        noHand.getPlayer(1).getPrivateHand().clear();
        for (final MagicGame copy : List.of(hidden, known, noHand)) {
            assertFalse(MCTSAI.isSolved(copy));
            copy.setLosingPlayer(copy.getPlayer(1));
            assertEquals(copy != hidden, MCTSAI.isSolved(copy));
            // a loss does not depend on what the opponent has
            copy.setLosingPlayer(copy.getPlayer(0));
            assertTrue(MCTSAI.isSolved(copy));
        }
    }
}
