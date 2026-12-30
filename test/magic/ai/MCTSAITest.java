package magic.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.model.MagicCard;
import magic.model.MagicGame;
import magic.model.MagicLocationType;
import magic.model.MagicPermanent;
import magic.model.MagicPermanentState;
import magic.model.MagicPlayer;
import magic.model.MagicRandom;
import magic.model.MagicSource;
import magic.model.action.AttachAction;
import magic.model.action.DiscardCardAction;
import magic.model.action.DrawAction;
import magic.model.action.ShowHiddenCardsAction;
import magic.model.event.MagicDeclareBlockersEvent;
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
        Arrays.fill(MCTSAI.DRAWN_BRANCH, MCTSAI.HiddenBranch.OFF);
    }

    private static void addResult(final MCTSGameTree root, final MCTSGameTree child, final double score) {
        child.updateScore(null, score);
        root.updateScore(child, score);
    }

    private void checkVirtualLoss(final MagicPlayer scorePlayer, final boolean isAI) {
        final MagicGame copy = new MagicGame(game, scorePlayer);
        final MCTSGameTree root = MCTSGameTree.getNode(new HashMap<>(), copy);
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
        assertTrue(child.getUCT(root.getNumSim()) < other.getUCT(root.getNumSim()));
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
            assertEquals(3, player.getHand().size());
            assertEquals(9, player.getLibrary().size());
            final List<MagicCard> cards = new ArrayList<>(player.getHand());
            cards.addAll(player.getLibrary());
            assertTrue(cards.stream().noneMatch(MagicCard::isUnknown));
            assertEquals(2, count(cards, "Glory Seeker"));
            assertEquals(10, count(cards, "Plains"));
        }
        // it knows its hand, but not what it drew
        assertEquals(2, count(copy.getPlayer(0).getHand(), "Glory Seeker"));
    }

    private static long count(final List<MagicCard> cards, final String name) {
        return cards.stream().filter(card -> card.getName().equals(name)).count();
    }

    /** The playouts must not use the hand that the opponent really has, or the real order of a library. */
    @Test
    public void hiddenCardsAreRandomInThePlayout() {
        final MagicPlayer opponent = game.getPlayer(1);
        final MagicPlayer player = game.getPlayer(0);
        int hands = 0;
        int libraries = 0;
        for (int seed = 1; seed <= 100; seed++) {
            final MagicGame copy = new MagicGame(game, player);
            copy.hideHiddenCards();
            copy.showRandomizedHiddenCards(new MagicRandom(seed));
            assertEquals(getIds(player.getHand()), getIds(copy.getPlayer(0).getHand()));
            hands += getIds(copy.getPlayer(1).getHand()).equals(getIds(opponent.getHand())) ? 1 : 0;
            libraries += getIds(copy.getPlayer(0).getLibrary()).equals(getIds(player.getLibrary())) ? 1 : 0;
        }
        assertTrue(hands + " real hands", hands < 10);
        assertEquals(0, libraries);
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
        final MCTSGameTree root = MCTSGameTree.getNode(new HashMap<>(), copy);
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
        // a result that is not certain has neither details nor is it solved, but it always has the same score
        assertTrue("visited without a result",
            node.getNumSim() == 0 || node.hasDetails() || node.isSolved() ||
            node.getAvg() == 1.0 || node.getAvg() == 0.0);
        int count = 1;
        for (final MCTSGameTree child : node) {
            count += checkVisits(child);
        }
        return count;
    }

    @SuppressWarnings("unchecked")
    private static Map<Long, MCTSGameTree> getCache(final MCTSAI ai, final MagicPlayer player) throws Exception {
        return ((List<Map<Long, MCTSGameTree>>) get(MCTSAI.class, ai, "CACHES")).get(player.getIndex());
    }

    private static MCTSGameTree makeNode(final MagicGame copy) {
        final MCTSGameTree node = MCTSGameTree.getNode(new HashMap<>(), copy);
        node.setDetails(new MCTSNodeDetails(copy, copy.getNextEvent().getArtificialChoiceResults(copy)));
        return node;
    }

    /** Returns the root, which is one from the cache as if it was found by an earlier search. */
    private MCTSGameTree search(final MCTSAI ai) throws Exception {
        final MagicPlayer player = game.getNextEvent().getPlayer();
        final MagicGame copy = new MagicGame(game, player);
        copy.hideHiddenCards();
        final MCTSGameTree root = makeNode(copy);
        final Map<Long, MCTSGameTree> cache = getCache(ai, player);
        MCTSGameTree.addNode(cache, root);
        ai.findNextEventChoiceResults(game, player);
        assertTrue("the node in the cache is used", root.getNumSim() > 0);
        assertFalse(cache.isEmpty());
        assertFalse("it is dropped from the cache", cache.containsValue(root));
        assertTrue("the other player has its own nodes", getCache(ai, player.getOpponent()).isEmpty());
        return root;
    }

    @Test
    public void allNodesAreDroppedAtEachDecision() {
        final MagicGame copy = new MagicGame(game, game.getNextEvent().getPlayer());
        final Map<Long, MCTSGameTree> cache = new HashMap<>();
        final MCTSGameTree other = makeNode(copy);
        cache.put(copy.getStateId() + 1, other);
        // also if there is none for this state
        assertFalse(other == MCTSGameTree.getNode(cache, copy));
        assertTrue(cache.isEmpty());
        cache.put(copy.getStateId() + 1, other);
        final MCTSGameTree node = makeNode(copy);
        MCTSGameTree.addNode(cache, node);
        assertEquals(2, cache.size());
        assertTrue(node == MCTSGameTree.getNode(cache, copy));
        assertTrue(cache.isEmpty());
        // it can be added again
        MCTSGameTree.addNode(cache, node);
        assertTrue(cache.containsValue(node));
    }

    @Test
    public void nodeWithMoreSimulationsIsKeptForTheSameState() {
        final MagicGame copy = new MagicGame(game, game.getNextEvent().getPlayer());
        final Map<Long, MCTSGameTree> cache = new HashMap<>();
        final MCTSGameTree once = makeNode(copy);
        final MCTSGameTree often = makeNode(copy);
        once.updateScore(null, 0.5);
        often.updateScore(null, 0.5);
        often.updateScore(null, 0.5);
        for (final MCTSGameTree node : List.of(once, often, once)) {
            MCTSGameTree.addNode(cache, node);
        }
        assertEquals(1, cache.size());
        assertTrue(often == MCTSGameTree.getNode(cache, copy));
    }

    /** All of an old tree stayed in memory if one of its nodes did. */
    @Test
    public void nodeDoesNotKeepItsParent() throws Exception {
        MCTSGameTree root = makeNode(new MagicGame(game, game.getNextEvent().getPlayer()));
        final MCTSGameTree child = root.addChild();
        final WeakReference<MCTSGameTree> parent = new WeakReference<>(root);
        root = null;
        for (int i = 0; i < 50 && parent.get() != null; i++) {
            System.gc();
            Thread.sleep(10);
        }
        assertTrue(parent.get() == null);
        assertEquals(0, child.getChoice());
    }

    /** The nodes are kept for the next decision. */
    @Test
    public void noVirtualLossIsLeftAfterTheSearch() throws Exception {
        final MCTSGameTree root = search(new MCTSAI(false));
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

    private static MagicPermanent get(final MagicPlayer player, final String name) {
        return player.getPermanents().stream().filter(it -> it.getName().equals(name)).findFirst().get();
    }

    private static List<String> getBlocks(final MagicGame main) {
        return new MagicDeclareBlockersEvent(main.getPlayer(0)).getArtificialChoiceResults(main).stream().map(Arrays::toString).toList();
    }

    /** The number of cards is known. If they are not counted then the attacker is smaller, and there are other blocks. */
    @Test
    public void hiddenCardsAreCounted() {
        final MagicPlayer attacking = game.getPlayer(1);
        final MagicPermanent plate = TestGameBuilder.createPermanent(attacking, "Empyrial Plate", false, 1);
        game.doAction(new AttachAction(plate, get(attacking, "Grizzly Bears")));
        game.update();
        final int power = 2 + attacking.getHandSize();
        assertEquals(power, get(attacking, "Grizzly Bears").getPower());
        final MagicGame copy = hide(game);
        plate.map(copy).getEquippedCreature().setState(MagicPermanentState.Attacking);
        final List<String> blocks = getBlocks(copy);
        copy.update();
        assertEquals(power, plate.map(copy).getEquippedCreature().getPower());
        assertEquals(blocks, getBlocks(copy));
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
            assertTrue(MCTSAI.playHiddenCard(copy, copy.dealHiddenCards(new MagicRandom(seed)), new MagicRandom(seed)));
            assertEquals(0, copy.getPriorityPassedCount());
            assertEquals("Glory Seeker", copy.getNextEvent().getSource().getName());

            // not enough mana
            final MagicGame noMana = hide(makeMainPhase("Glory Seeker", 1));
            assertFalse(MCTSAI.playHiddenCard(noMana, noMana.dealHiddenCards(new MagicRandom(seed)), new MagicRandom(seed)));
            // it can be played but is not hidden
            final MagicGame known = makeKnown();
            assertFalse(MCTSAI.playHiddenCard(known, known.dealHiddenCards(new MagicRandom(seed)), new MagicRandom(seed)));
        }
    }

    @Test
    public void nodeIsNotSolvedIfHiddenCardCanBePlayed() {
        for (final MCTSAI.HiddenBranch setting : MCTSAI.HiddenBranch.values()) {
            Arrays.fill(MCTSAI.HIDDEN_BRANCH, setting);
            final MagicGame copy = hide(makeMainPhase("Glory Seeker", 4));
            final MCTSGameTree root = MCTSGameTree.getNode(new HashMap<>(), copy);
            root.setDetails(new MCTSNodeDetails(copy, CHOICES));
            for (int i = 0; i < CHOICES.size(); i++) {
                root.incLose(1);
            }
            assertEquals(setting == MCTSAI.HiddenBranch.OFF, root.isAIWin());
        }
    }

    /** Returns the simulations of hidden cards, branch has if the opponent and the AI can play them. */
    private static int checkHidden(final MCTSGameTree node, final boolean... branch) {
        final MCTSGameTree hidden = node.getHidden();
        int count = 0;
        int sims = 0;
        if (hidden != null) {
            assertTrue(branch[node.isAI() ? 1 : 0]);
            assertFalse(hidden.hasDetails());
            assertFalse(hidden.isSolved());
            count = hidden.getNumSim();
            sims = hidden.getNumSim();
        }
        for (final MCTSGameTree child : node) {
            sims += child.getNumSim();
            count += checkHidden(child, branch);
        }
        // each simulation is counted at one child, except for those that ended at the node
        assertTrue(sims + " of " + node.getNumSim(), sims <= node.getNumSim());
        return count;
    }

    /** With assertions this checks also that the replay of each path stops at the same nodes as the tree. */
    @Test
    public void searchTriesHiddenCards() throws Exception {
        for (final MCTSAI.HiddenBranch setting : MCTSAI.HiddenBranch.values()) {
            for (final MCTSAI.HiddenBranch drawn : MCTSAI.HiddenBranch.values()) {
                checkSearch(setting, drawn);
            }
        }
    }

    private void checkSearch(final MCTSAI.HiddenBranch setting, final MCTSAI.HiddenBranch drawn) throws Exception {
        Arrays.fill(MCTSAI.HIDDEN_BRANCH, setting);
        Arrays.fill(MCTSAI.DRAWN_BRANCH, drawn);
        final MCTSGameTree root = search(new MCTSAI(false));
        assertTrue(checkVisits(root) > 1);
        final boolean opponent = setting != MCTSAI.HiddenBranch.OFF;
        final boolean own = drawn != MCTSAI.HiddenBranch.OFF;
        assertEquals(opponent || own, checkHidden(root, opponent, own) > 0);
    }

    /** What it drew in the tree is hidden from it, but not what it had in hand before. */
    @Test
    public void aiCanPlayDrawnCardIfEnabled() {
        final MagicGame main = makeMainPhase("Glory Seeker", 4);
        final MagicGame copy = new MagicGame(main, main.getPlayer(1));
        copy.hideHiddenCards();
        final MagicGame drew = new MagicGame(copy, copy.getPlayer(1));
        drew.doAction(new DrawAction(drew.getPlayer(1)));

        // this is for the hidden cards of the other player
        Arrays.fill(MCTSAI.HIDDEN_BRANCH, MCTSAI.HiddenBranch.ALL);
        assertFalse(MCTSAI.canPlayHiddenCard(drew));
        MCTSAI.DRAWN_BRANCH[0] = MCTSAI.HiddenBranch.ALL;
        assertFalse(MCTSAI.canPlayHiddenCard(drew));
        Arrays.fill(MCTSAI.HIDDEN_BRANCH, MCTSAI.HiddenBranch.OFF);
        MCTSAI.DRAWN_BRANCH[1] = MCTSAI.HiddenBranch.MAIN;
        assertTrue(MCTSAI.canPlayHiddenCard(drew));
        assertFalse(MCTSAI.canPlayHiddenCard(copy));

        // it plays that card and not one of the others
        final Set<Long> known = new HashSet<>(getIds(copy.getPlayer(1).getHand()));
        assertTrue(MCTSAI.playHiddenCard(drew, drew.dealHiddenCards(new MagicRandom(1)), new MagicRandom(1)));
        assertFalse(known.contains(((MagicCard) drew.getNextEvent().getSource()).getId()));

        // only in its main phase
        final MagicGame other = new MagicGame(copy, copy.getPlayer(1));
        other.doAction(new DrawAction(other.getPlayer(1)));
        other.setTurnPlayer(other.getPlayer(0));
        assertFalse(MCTSAI.canPlayHiddenCard(other));
        MCTSAI.DRAWN_BRANCH[1] = MCTSAI.HiddenBranch.ALL;
        assertTrue(MCTSAI.canPlayHiddenCard(other));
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

    @Test
    public void lossIsNotSolvedIfAIDrewHiddenCards() {
        final MagicGame copy = hide(makeMainPhase("Glory Seeker", 4));
        final MagicPlayer player = copy.getPlayer(0);
        copy.setLosingPlayer(player);
        assertTrue(MCTSAI.isSolved(copy));
        copy.doAction(new DrawAction(player));
        assertFalse(MCTSAI.isSolved(copy));
        // it could have played it before
        final MagicCard drawn = player.getHand().stream().filter(MagicCard::isUnknown).findFirst().get();
        copy.doAction(new DiscardCardAction(drawn, MagicSource.NONE));
        assertFalse(MCTSAI.isSolved(copy));
    }

    /** It could have played the card before it had to discard it. */
    @Test
    public void winIsNotSolvedIfOpponentDiscardedHiddenCards() {
        for (final MagicLocationType location : List.of(MagicLocationType.Graveyard, MagicLocationType.Exile)) {
            final MagicGame main = makeMainPhase("Glory Seeker", 4);
            for (final MagicGame copy : List.of(new MagicGame(main, main.getPlayer(0)), hide(main))) {
                final MagicPlayer opponent = copy.getPlayer(1);
                final boolean isHidden = opponent.getHand().get(0).isUnknown();
                for (final MagicCard card : List.copyOf(opponent.getHand())) {
                    copy.doAction(new DiscardCardAction(card, MagicSource.NONE, location));
                }
                assertTrue(opponent.getHand().isEmpty());
                copy.setLosingPlayer(opponent);
                assertEquals(!isHidden, MCTSAI.isSolved(copy));
            }
        }
    }

    private static List<Long> getIds(final List<MagicCard> cards) {
        return cards.stream().map(MagicCard::getId).toList();
    }

    private static Set<Long> getAllIds(final MagicPlayer player) {
        final Set<Long> ids = new HashSet<>(getIds(player.getHand()));
        ids.addAll(getIds(player.getLibrary()));
        return ids;
    }

    /** Each simulation has one deal, so the opponent keeps its hand and draws from the same library. */
    @Test
    public void dealIsTheSameLaterInTheGame() {
        final Set<List<Long>> hands = new HashSet<>();
        for (int seed = 1; seed <= 20; seed++) {
            final MagicGame before = hide(makeMainPhase("Glory Seeker", 4));
            final Map<Long, Long> deal = before.dealHiddenCards(new MagicRandom(seed));
            assertTrue(before.getPlayer(1).getHand().stream().allMatch(MagicCard::isUnknown));
            final MagicGame after = new MagicGame(before, before.getScorePlayer());
            after.doAction(new DrawAction(after.getPlayer(1)));
            before.doAction(new ShowHiddenCardsAction(deal));
            after.doAction(new ShowHiddenCardsAction(deal));
            for (final MagicPlayer player : before.getPlayers()) {
                final List<Long> expected = new ArrayList<>(getIds(player.getHand()));
                if (player.getIndex() == 1) {
                    expected.add(player.getLibrary().getCardAtTop().getId());
                }
                final MagicPlayer other = after.getPlayer(player.getIndex());
                assertEquals(expected, getIds(other.getHand()));
                assertTrue(other.getHand().stream().noneMatch(MagicCard::isUnknown));
                assertTrue(other.getLibrary().stream().noneMatch(MagicCard::isUnknown));
            }
            final List<Long> hand = new ArrayList<>(getIds(before.getPlayer(1).getHand()));
            // relative to the first id, as each game has other ones
            final long first = Collections.min(getAllIds(before.getPlayer(1)));
            hands.add(hand.stream().map(id -> id - first).toList());
        }
        assertTrue("only " + hands.size() + " different hands", hands.size() > 10);
    }

    @Test
    public void dealSkipsCardsThatBecameKnown() {
        for (int seed = 1; seed <= 20; seed++) {
            final MagicGame copy = hide(makeMainPhase("Glory Seeker", 4));
            final MagicPlayer player = copy.getPlayer(1);
            final Set<Long> all = getAllIds(player);
            final Map<Long, Long> deal = copy.dealHiddenCards(new MagicRandom(seed));
            // one is revealed and stays where it is, another one leaves
            final MagicCard revealed = player.getLibrary().get(seed % 5);
            revealed.setSeenBy(MagicCard.SEEN_BY_ALL);
            all.remove(player.getLibrary().removeCardAtTop().getId());
            copy.doAction(new ShowHiddenCardsAction(deal));
            assertEquals(revealed, player.getLibrary().get(seed % 5));
            assertEquals(all, getAllIds(player));
            assertEquals(all.size(), player.getHand().size() + player.getLibrary().size());
        }
    }

    /** The rest of the path is played in the same game. */
    @Test
    public void cardsAreHiddenAgainIfNoneCanBePlayed() {
        for (int seed = 1; seed <= 20; seed++) {
            final MagicGame copy = hide(makeMainPhase("Glory Seeker", 1));
            // some are known, those stay where they are
            copy.getPlayer(1).getLibrary().get(seed % 5).setSeenBy(MagicCard.SEEN_BY_ALL);
            final long stateId = copy.getStateId();
            final List<List<MagicCard>> before = new ArrayList<>();
            for (final MagicPlayer player : copy.getPlayers()) {
                before.add(List.copyOf(player.getHand()));
                before.add(List.copyOf(player.getLibrary()));
            }
            assertFalse(MCTSAI.playHiddenCard(copy, copy.dealHiddenCards(new MagicRandom(seed)), new MagicRandom(seed)));
            final List<List<MagicCard>> after = new ArrayList<>();
            for (final MagicPlayer player : copy.getPlayers()) {
                after.add(player.getHand());
                after.add(player.getLibrary());
            }
            assertEquals(before, after);
            assertEquals(stateId, copy.getStateId());
            assertTrue(copy.getPlayer(1).getHand().stream().allMatch(MagicCard::isUnknown));
        }
    }
}
