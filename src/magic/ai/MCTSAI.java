package magic.ai;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import magic.data.LRUCache;
import magic.model.MagicCard;
import magic.model.MagicGame;
import magic.model.MagicGameLog;
import magic.model.MagicPlayer;
import magic.model.MagicRandom;
import magic.model.action.ShowHiddenCardsAction;
import magic.model.choice.MagicBuilderPayManaCostResult;
import magic.model.choice.MagicPlayChoice;
import magic.model.choice.MagicPlayChoiceResult;
import magic.model.event.MagicEvent;
import magic.model.phase.MagicPhaseType;

/*
AI using Monte Carlo Tree Search

Classical MCTS (UCT)
 - use UCB1 formula for selection with C = sqrt(2)
 - reward either 0 or 1
 - backup by averaging
 - uniform random simulated playout
 - score = XX% (25000 matches against MMAB-1)

Enhancements to basic UCT
 - use ratio selection (v + 10)/(n + 10)
 - UCB1 with C = 1.0
 - UCB1 with C = 2.0
 - UCB1 with C = 3.0
 - use normal bound max(1,v + 2 * std(v))
 - reward depends on length of playout
 - backup by robust max

References:
UCT algorithm from Kocsis and Sezepesvari 2006

Consistency Modifications for Automatically Tuned Monte-Carlo Tree Search
  consistent -> child of root with greatest number of simulations is optimal
  frugal -> do not need to visit the whole tree
  eps-greedy is not consistent for fixed eps (with prob eps select randomly, else use score)
  eps-greedy is consistent but not frugal if eps dynamically decreases to 0
  UCB1 is consistent but not frugal
  score = average is not consistent
  score = (total reward + K)/(total simulation + 2K) is consistent and frugal!
  using v_t threshold ensures consistency for case of reward in {0,1} using any score function
    v(s) < v_t (0.3), randomly pick a child, else pick child that maximize score

Monte-Carlo Tree Search in Lines of Action
  1-ply lookahead to detect direct win for player to move
  secure child formula for decision v + A/sqrt(n)
  evaluation cut-off: use score function to stop simulation early
  use evaluation score to remove "bad" moves during simulation
  use evaluation score to keep k-best moves
  mixed: start with corrective, rest of the moves use greedy
*/
public class MCTSAI extends MagicAI {

    private static int MIN_SCORE = Integer.MAX_VALUE;
    static int MIN_SIM = Integer.MAX_VALUE;
    private static final int MAX_CHOICES = 1000;
    static double UCB1_C = 0.4;
    static double RATIO_K = 1.0;
    private int sims = 0;

    /** Where a player can play a card that is hidden from the AI in the tree, in the playout it always can. */
    enum HiddenBranch {
        /** Nowhere. */
        OFF,
        /** In its own main phases. */
        MAIN,
        /** Each time it has priority and could pay for something. */
        ALL;

        /** One setting for both players or one for each, eg main or main,off. */
        private static void load(final String property, final HiddenBranch[] branches) {
            if (System.getProperty(property) != null) {
                final String[] settings = System.getProperty(property).toUpperCase(Locale.ENGLISH).split(",");
                for (int i = 0; i < branches.length; i++) {
                    branches[i] = valueOf(settings[Math.min(i, settings.length - 1)]);
                }
                System.err.println(property.toUpperCase(Locale.ENGLISH) + " = " + Arrays.toString(branches));
            }
        }
    }

    /**
     * For the hidden cards of the opponent. There is a setting for each player that is an AI, so that it can play against
     * itself with another one.
     */
    static final HiddenBranch[] HIDDEN_BRANCH = {HiddenBranch.OFF, HiddenBranch.OFF};
    /** For the cards that the AI draws in the tree, which it does not know either. */
    static final HiddenBranch[] DRAWN_BRANCH = {HiddenBranch.OFF, HiddenBranch.OFF};

    static {
        HiddenBranch.load("hidden_branch", HIDDEN_BRANCH);
        HiddenBranch.load("drawn_branch", DRAWN_BRANCH);

        if (System.getProperty("min_sim") != null) {
            MIN_SIM = Integer.parseInt(System.getProperty("min_sim"));
            System.err.println("MIN_SIM = " + MIN_SIM);
        }

        if (System.getProperty("min_score") != null) {
            MIN_SCORE = Integer.parseInt(System.getProperty("min_score"));
            System.err.println("MIN_SCORE = " + MIN_SCORE);
        }

        if (System.getProperty("ucb1_c") != null) {
            UCB1_C = Double.parseDouble(System.getProperty("ucb1_c"));
            System.err.println("UCB1_C = " + UCB1_C);
        }

        if (System.getProperty("ratio_k") != null) {
            RATIO_K = Double.parseDouble(System.getProperty("ratio_k"));
            System.err.println("RATIO_K = " + RATIO_K);
        }
    }

    private final boolean CHEAT;

    //cache nodes to reuse them in later decision, for each player as the AI may play against itself
    private final List<LRUCache<Long, MCTSGameTree>> CACHES = List.of(new LRUCache<>(1000), new LRUCache<>(1000));

    //what simulations found out, not yet added to the tree
    //one that takes too long leaves it for the next decision, as that can use the same nodes
    private final BlockingQueue<Runnable> results = new LinkedBlockingQueue<>();

    public MCTSAI(final boolean cheat) {
        CHEAT = cheat;
    }

    private void log(final String message) {
        MagicGameLog.log(message);
    }

    @Override
    public Object[] findNextEventChoiceResults(final MagicGame startGame, final MagicPlayer scorePlayer) {

        // Determine possible choices
        final MagicGame aiGame = new MagicGame(startGame, scorePlayer);
        if (!CHEAT) {
            aiGame.hideHiddenCards();
        }
        final MagicEvent event = aiGame.getNextEvent();
        final List<Object[]> RCHOICES = event.getArtificialChoiceResults(aiGame);

        final int size = RCHOICES.size();

        // No choice
        assert size > 0 : "ERROR! No choice found at start of MCTS";

        // Single choice
        if (size == 1) {
            return startGame.map(RCHOICES.get(0));
        }

        //root represents the start state
        final LRUCache<Long, MCTSGameTree> cache = CACHES.get(scorePlayer.getIndex());
        final MCTSGameTree root = MCTSGameTree.getNode(cache, aiGame);

        if (!root.hasDetails()) {
            root.setDetails(new MCTSNodeDetails(aiGame, RCHOICES));
        }

        log("MCTS cached=" + root.getNumSim());

        sims = 0;
        final ExecutorService executor = Executors.newFixedThreadPool(getMaxThreads());
        final MagicRandom seeds = new MagicRandom(MagicRandom.nextRNGInt());

        // ensure tree update runs at least once
        final int aiLevel = scorePlayer.getAiProfile().getAiLevel();
        final long START_TIME = System.currentTimeMillis();
        final long END_TIME = START_TIME + 1000 * aiLevel;
        final Runnable updateTask = new Runnable() {
            @Override
            public void run() {
                TreeUpdate(this, root, cache, aiGame, executor, END_TIME, RCHOICES, seeds);
            }
        };

        try {
            updateTask.run();

            // wait for artificialLevel + 1 seconds for jobs to finish
            if (executor.awaitTermination(aiLevel + 1, TimeUnit.SECONDS)) {
                // the results of the last simulations
                addResults();
            }
        } catch (final InterruptedException ex) {
            throw new RuntimeException(ex);
        } finally {
            // force termination of workers
            executor.shutdownNow();
        }

        assert root.size() > 0 : "ERROR! Root has no children but there are " + size + " choices";

        //select the best child/choice
        final MCTSGameTree first = root.first();
        double maxD = first.getDecision();
        int bestC = first.getChoice();
        for (final MCTSGameTree node : root) {
            final double D = node.getDecision();
            final int C = node.getChoice();
            if (D > maxD) {
                maxD = D;
                bestC = C;
            }
        }

        log(outputChoice(scorePlayer, root, START_TIME, bestC, sims, RCHOICES));

        return startGame.map(RCHOICES.get(bestC));
    }

    /**
     * Runs a simulation of the path and leaves the result, many of these run at the same time. There is always one, as
     * the path has a virtual loss until then. It is a draw if the simulation fails or is stopped.
     */
    private Runnable genSimulationTask(
        final MagicGame aiGame,
        final MCTSPath path,
        final List<Object[]> RCHOICES,
        final MagicRandom rng
    ) {
        final int[] picks = path.nodes().stream().skip(1).mapToInt(MCTSGameTree::getChoice).toArray();
        final MCTSNodeDetails[] known = path.nodes().stream().map(MCTSGameTree::getDetails).toArray(MCTSNodeDetails[]::new);
        return () -> {
            SimulationResult result = SimulationResult.DRAW;
            try {
                result = simulate(aiGame, picks, known, path.tries(), RCHOICES, CHEAT, rng);
            } finally {
                // if it is interrupted then it did not get to the end of the path or of the game
                final SimulationResult found = Thread.currentThread().isInterrupted() ? SimulationResult.DRAW : result;
                results.offer(() -> addResult(path, found));
            }
        };
    }

    /**
     * What a simulation found out about the last node of its path. The details are null if they were known, or if there
     * are none as the game is finished. It is solved if the game is sure to end like that. If a player played a
     * hidden card then it is about that card instead and hiddenAt is the index of the node in the path, otherwise that
     * is -1.
     */
    private record SimulationResult(MCTSNodeDetails details, boolean isSolved, double score, int hiddenAt) {
        static final SimulationResult DRAW = new SimulationResult(null, false, 0.5, -1);
    }

    /**
     * Everything that needs the game, which is nearly all of the work. This and what it calls is static and does not get
     * a node, so that it can not use the tree, which is changed at the same time.
     *
     * @param picks the choice at each node of the path
     * @param known details of each node of the path and of the one it leads to, which are null if not known
     * @param tries the nodes where the player plays a hidden card instead of its pick, if it gets one it can play
     */
    private static SimulationResult simulate(
        final MagicGame aiGame,
        final int[] picks,
        final MCTSNodeDetails[] known,
        final BitSet tries,
        final List<Object[]> RCHOICES,
        final boolean cheat,
        final MagicRandom rng
    ) {
        final MagicGame game = new MagicGame(aiGame, aiGame.getScorePlayer());
        // one deal for all of the simulation, the cards stay hidden in the tree as its nodes are for all deals
        final Map<Long, Long> deal = cheat ? Collections.emptyMap() : game.dealHiddenCards(rng);

        // make the choices of the path, which were picked without the game
        for (int i = 0; i < picks.length && !Thread.currentThread().isInterrupted(); i++) {
            final List<Object[]> choices = getNextChoices(game, RCHOICES);
            assert known[i].check(game, choices) :
                "ERROR! Inconsistent node found" + "\n" + game + " " + printPath(picks, known) + " " + known[i].print(game, choices);
            if (tries.get(i) && playHiddenCard(game, deal, rng)) {
                return new SimulationResult(null, false, randomPlay(game, rng), i);
            }
            game.executeNextEvent(choices.get(picks[i]));
        }

        final List<Object[]> choices = known[picks.length] == null ? getNextChoices(game, RCHOICES) : Collections.emptyList();
        final MCTSNodeDetails details = choices.isEmpty() ? null : new MCTSNodeDetails(game, choices);

        final boolean isSolved = isSolved(game);
        game.doAction(new ShowHiddenCardsAction(deal));
        return new SimulationResult(details, isSolved, randomPlay(game, rng), -1);
    }

    /**
     * True if the game is finished and that is certain. It is not if the player that lost has cards that are hidden from
     * the AI, as it could not play them in the tree: the hand of the opponent, or what the AI drew. That is also so for
     * those that it had to discard.
     */
    static boolean isSolved(final MagicGame game) {
        return game.isFinished() && !hasUnknownCards(game.getLosingPlayer());
    }

    private static boolean hasUnknownCards(final MagicPlayer player) {
        return Stream.of(player.getHand(), player.getGraveyard(), player.getExile())
            .flatMap(List::stream)
            .anyMatch(MagicCard::isUnknown);
    }

    /**
     * True if the player that has to choose next may be able to play a card that is hidden from the AI. Those are not in
     * the choices, as a hidden card can not be played.
     */
    static boolean canPlayHiddenCard(final MagicGame game) {
        final MagicEvent event = game.getNextEvent();
        final MagicPlayer player = event.getPlayer();
        final MagicPlayer scorePlayer = game.getScorePlayer();
        final HiddenBranch setting = (player == scorePlayer ? DRAWN_BRANCH : HIDDEN_BRANCH)[scorePlayer.getIndex()];
        if (setting == HiddenBranch.OFF || event.getChoice() != MagicPlayChoice.getInstance()) {
            return false;
        }

        // always passes then, see MagicPlayChoice
        if (game.isPhase(MagicPhaseType.CombatDamage) || game.getStack().hasItemOnTopOfPlayer(player)) {
            return false;
        }

        final boolean isMain = game.getTurnPlayer() == player && game.getPhase().getType().isMain();
        if (setting == HiddenBranch.MAIN && !isMain) {
            return false;
        }

        // a land needs no mana
        return player.getHand().stream().anyMatch(MagicCard::isUnknown) &&
            (isMain && game.getStack().isEmpty() || !player.getManaActivations(game).isEmpty());
    }

    /**
     * Shows the hidden cards, then the player that has to choose next plays a random one of those it got in hand. Returns
     * false if it can not play any of them, the cards are hidden again then.
     */
    static boolean playHiddenCard(final MagicGame game, final Map<Long, Long> deal, final MagicRandom rng) {
        final MagicEvent event = game.getNextEvent();
        final List<MagicCard> hand = event.getPlayer().getHand();
        final int[] hidden = IntStream.range(0, hand.size()).filter(i -> hand.get(i).isUnknown()).toArray();

        game.snapshot();
        game.doAction(new ShowHiddenCardsAction(deal));

        final Set<MagicCard> cards = Collections.newSetFromMap(new IdentityHashMap<>());
        for (final int i : hidden) {
            cards.add(hand.get(i));
        }

        // as in the playout
        game.setFastChoices(true);
        final List<Object[]> choices = event.getArtificialChoiceResults(game).stream()
            .filter(it -> it[0] instanceof MagicPlayChoiceResult play &&
                play.sourceActivation != null &&
                play.sourceActivation.source instanceof MagicCard card &&
                cards.contains(card))
            .toList();
        if (choices.isEmpty()) {
            game.setFastChoices(false);
            game.restore();
            return false;
        }
        game.executeNextEvent(choices.get(rng.nextInt(choices.size())));
        return true;
    }

    private static void addResult(final MCTSPath path, final SimulationResult result) {
        final List<MCTSGameTree> nodes = path.nodes();
        nodes.forEach(MCTSGameTree::removeVirtualLoss);
        path.tries().stream().forEach(i -> nodes.get(i).getHidden().removeVirtualLoss());

        if (result.hiddenAt() >= 0) {
            // the rest of the path was not used, a new node at the end of it stays without simulations
            final List<MCTSGameTree> used = new ArrayList<>(nodes.subList(0, result.hiddenAt() + 1));
            used.add(nodes.get(result.hiddenAt()).getHidden());
            backpropagate(result.score(), used);
            return;
        }

        final MCTSGameTree last = nodes.get(nodes.size() - 1);
        if (result.details() != null) {
            last.setDetails(result.details());
        }
        if (result.isSolved()) {
            last.setFinished(result.score());
        }
        // propagate result of random play up the path
        backpropagate(result.score(), nodes);
    }

    private static void backpropagate(final double score, final List<MCTSGameTree> path) {
        MCTSGameTree child = null;
        for (int i = path.size() - 1; i >= 0; i--) {
            final MCTSGameTree parent = path.get(i);
            parent.updateScore(child, score);
            child = parent;
        }
    }

    private void addResults() {
        for (Runnable result = results.poll(); result != null; result = results.poll()) {
            result.run();
        }
    }

    /**
     * The only task that uses the tree, there is one at a time. It adds the results so far to the tree and picks the
     * next path without the game, then the simulation of that path is left to another task.
     */
    private void TreeUpdate(
        final Runnable updateTask,
        final MCTSGameTree root,
        final LRUCache<Long, MCTSGameTree> cache,
        final MagicGame aiGame,
        final ExecutorService executor,
        final long END_TIME,
        final List<Object[]> RCHOICES,
        final MagicRandom seeds
    ) {
        if (updateTree(root, cache, aiGame, executor, END_TIME, RCHOICES, seeds)) {
            try {
                executor.execute(updateTask);
            } catch (RejectedExecutionException e) {
                // occurs when trying to submit to a execute that has shutdown
            }
        } else {
            executor.shutdown();
        }
    }

    /** Returns true if there should be more simulations. */
    private boolean updateTree(
        final MCTSGameTree root,
        final LRUCache<Long, MCTSGameTree> cache,
        final MagicGame aiGame,
        final ExecutorService executor,
        final long END_TIME,
        final List<Object[]> RCHOICES,
        final MagicRandom seeds
    ) {

        //prioritize backpropagation tasks
        addResults();

        // the root needs at least one child to choose from
        if (root.size() > 0 && System.currentTimeMillis() >= END_TIME) {
            return false;
        }

        sims++;

        //grows the tree by one node
        //and returns the path from the root to the new node
        final MCTSPath path = growTree(root, cache);
        final List<MCTSGameTree> nodes = path.nodes();

        assert nodes.size() >= 2 : "ERROR! length of MCTS path is " + nodes.size();

        // virtual loss + game theoretic value propagation
        MCTSGameTree child = null;
        MCTSGameTree parent = null;
        for (int i = nodes.size() - 1; i >= 0; i--) {
            child = parent;
            parent = nodes.get(i);

            parent.recordVirtualLoss();

            if (child != null && child.isSolved()) {
                final int steps = child.getSteps() + 1;
                if (parent.isAI() && child.isAIWin()) {
                    parent.setAIWin(steps);
                } else if (parent.isOpp() && child.isAILose()) {
                    parent.setAILose(steps);
                } else if (parent.isAI() && child.isAILose()) {
                    parent.incLose(steps);
                } else if (parent.isOpp() && child.isAIWin()) {
                    parent.incLose(steps);
                }
            }
        }

        path.tries().stream().forEach(i -> nodes.get(i).getHidden().recordVirtualLoss());

        // submit simulation to executor
        try {
            executor.execute(genSimulationTask(aiGame, path, RCHOICES, new MagicRandom(seeds.nextLong())));
        } catch (RejectedExecutionException e) {
            // occurs when trying to submit to a execute that has shutdown
            results.offer(() -> addResult(path, SimulationResult.DRAW));
            return false;
        }

        // end simulations once root is AI win
        return !root.isAIWin();
    }

    private String outputChoice(
        final MagicPlayer scorePlayer,
        final MCTSGameTree root,
        final long START_TIME,
        final int bestC,
        final int sims,
        final List<Object[]> RCHOICES
    ) {

        final StringBuilder out = new StringBuilder();
        final long duration = System.currentTimeMillis() - START_TIME;

        out.append("MCTS cheat=").append(CHEAT)
                .append(" index=").append(scorePlayer.getIndex())
                .append(" life=").append(scorePlayer.getLife())
                .append(" turn=").append(scorePlayer.getGame().getTurn())
                .append(" phase=").append(scorePlayer.getGame().getPhase().getType())
                .append(" sims=").append(sims)
                .append(" time=").append(duration);
        out.append('\n');

        for (final MCTSGameTree node : root) {
            if (node.getChoice() == bestC) {
                out.append("* ");
            } else {
                out.append("  ");
            }
            out.append('[');
            out.append((int)(node.getV() * 100));
            out.append('/');
            out.append(node.getNumSim());
            out.append('/');
            if (node.isAIWin()) {
                out.append("win");
                out.append(':');
                out.append(node.getSteps());
            } else if (node.isAILose()) {
                out.append("lose");
                out.append(':');
                out.append(node.getSteps());
            } else {
                out.append("?");
            }
            out.append(']');
            out.append(CR2String(RCHOICES.get(node.getChoice())));
            out.append('\n');
        }
        return out.toString().trim();
    }

    /**
     * The nodes from the root on and the indexes of those where the player tries to play a hidden card first. Only the
     * simulation finds out if it can, so the path goes on with what it does otherwise.
     */
    private record MCTSPath(List<MCTSGameTree> nodes, BitSet tries) {}

    /**
     * Picks the path with only what is known in the tree. It ends early at a node without details, either the game is
     * finished there or the first simulation from it is still running.
     */
    private MCTSPath growTree(final MCTSGameTree root, final LRUCache<Long, MCTSGameTree> cache) {
        final List<MCTSGameTree> path = new ArrayList<>();
        final BitSet tries = new BitSet();
        boolean found = false;
        MCTSGameTree curr = root;
        path.add(curr);

        while (curr.hasDetails()) {

            //look for first non root AI node along this path and add it to cache
            if (!found && curr != root && curr.isAI()) {
                found = true;
                MCTSGameTree.addNode(cache, curr);
            }

            //there are unexplored children of node
            //assume we explore children of a node in increasing order of the choices
            final boolean isNew = curr.hasUnexplored();

            //if all the children are in the tree, find the "best" child to explore
            final MCTSGameTree next = isNew ? curr.addChild() : curr.getBestChild();

            if (curr.getHidden() != null && curr.getHidden().getUCT(curr.getNumSim()) >= next.modify(next.getUCT(curr.getNumSim()))) {
                tries.set(path.size() - 1);
            }

            //move down the tree
            path.add(next);
            if (isNew) {
                break;
            }
            curr = next;
        }

        return new MCTSPath(path, tries);
    }

    //returns a reward in the range [0, 1]
    private static double randomPlay(final MagicGame game, final MagicRandom rng) {
        //terminal node, no need for random play
        if (game.isFinished()) {
            return game.getLosingPlayer() == game.getScorePlayer() ? 0.0 : 1.0;
        }

        final int[] counts = runSimulation(game, rng);

        //System.err.println("COUNTS:\t" + counts[0] + "\t" + counts[1]);

        if (!game.isFinished()) {
            return 0.5;
        } else if (game.getLosingPlayer() == game.getScorePlayer()) {
            // bias losing simulations towards ones where opponent makes more choices
            return counts[1] / (2.0 * MAX_CHOICES);
        } else {
            // bias winning simulations towards ones where AI makes less choices
            return 1.0 - counts[0] / (2.0 * MAX_CHOICES);
        }
    }

    private static int[] runSimulation(final MagicGame game, final MagicRandom rng) {

        int aiChoices = 0;
        int oppChoices = 0;

        //use fast choices during simulation
        game.setFastChoices(true);

        // simulate game until it is finished or reached MAX_CHOICES
        while (aiChoices < MAX_CHOICES &&
               oppChoices < MAX_CHOICES &&
               !Thread.currentThread().isInterrupted() &&
               game.advanceToNextEventWithChoice()) {
            final MagicEvent event = game.getNextEvent();

            if (event.getPlayer() == game.getScorePlayer()) {
                aiChoices++;
            } else {
                oppChoices++;
            }

            //get simulation choice and execute
            final Object[] choice = event.getSimulationChoiceResult(game, rng);
            assert choice != null : "ERROR! No choice found during MCTS sim";
            game.executeNextEvent(choice);

            //terminate early if score > MIN_SCORE or score < -MIN_SCORE
            if (game.getScore() < -MIN_SCORE) {
                game.setLosingPlayer(game.getScorePlayer());
            }
            if (game.getScore() > MIN_SCORE) {
                game.setLosingPlayer(game.getScorePlayer().getOpponent());
            }
        }

        //game is finished or reached MAX_CHOICES
        return new int[]{aiChoices, oppChoices};
    }

    private static List<Object[]> getNextChoices(final MagicGame game, final List<Object[]> RCHOICES) {
        //disable fast choices
        game.setFastChoices(false);

        while (game.advanceToNextEventWithChoice()) {

            //do not accumulate score down the tree when not in simulation
            game.setScore(0);

            final MagicEvent event = game.getNextEvent();

            //get list of possible AI choices
            List<Object[]> choices = null;
            if (game.getNumActions() == 0) {
                //map the RCHOICES to the current game instead of recomputing the choices
                choices = new ArrayList<>(RCHOICES.size());
                for (final Object[] choice : RCHOICES) {
                    choices.add(game.map(choice));
                }
            } else {
                choices = event.getArtificialChoiceResults(game);
            }
            assert choices != null;

            final int size = choices.size();
            assert size > 0 : "ERROR! No choice found during MCTS getACR";

            if (size == 1 && !canPlayHiddenCard(game)) {
                //single choice
                game.executeNextEvent(choices.get(0));
            } else {
                //multiple choice, or a hidden card could be played instead of the single choice
                return choices;
            }
        }

        //game is finished
        return Collections.emptyList();
    }

    private static String CR2String(final Object[] choiceResults) {
        final StringBuilder buffer=new StringBuilder();
        if (choiceResults!=null) {
            buffer.append(" (");
            boolean first=true;
            for (final Object choiceResult : choiceResults) {
                if (first) {
                    first=false;
                } else {
                    buffer.append(',');
                }
                buffer.append(choiceResult);
            }
            buffer.append(')');
        }
        return buffer.toString();
    }

    private static boolean printPath(final int[] picks, final MCTSNodeDetails[] known) {
        final StringBuilder sb = new StringBuilder("root");
        for (int i = 0; i < picks.length; i++) {
            sb.append(" -> ").append(known[i].choicesStr[picks[i]]);
        }
        MagicGameLog.log(sb.toString());
        return true;
    }
}

//each tree node stores the choice from the parent that leads to this node
class MCTSGameTree implements Iterable<MCTSGameTree> {

    // there is no reference to the parent, it would keep all of the tree when only this node is used again
    private final boolean isParentAI;
    private final LinkedList<MCTSGameTree> children = new LinkedList<>();
    private final int choice;
    private MCTSNodeDetails details; // null until a simulation got to the choice of this node
    private MCTSGameTree hidden; // the player plays a card that is hidden from the AI, null if it can not
    private int numLose;
    private int numSim;
    private int evalScore;
    private int steps;
    private double sum;
    private double variance;

    //min sim for using robust max
    private int maxChildSim = MCTSAI.MIN_SIM;

    private MCTSGameTree(final boolean isParentAI, final int choice) {
        this.choice = choice;
        this.isParentAI = isParentAI;
    }

    private static boolean log(final String message) {
        MagicGameLog.log(message);
        return true;
    }

    static String obj2String(final Object obj) {
        if (obj == null) {
            return "null";
        } else if (obj instanceof MagicBuilderPayManaCostResult payment) {
            return payment.getText();
        } else {
            return obj.toString();
        }
    }

    static void addNode(final LRUCache<Long, MCTSGameTree> cache, final MCTSGameTree node) {
        // different choices can lead to the same state, keep the one that is known best
        cache.merge(node.details.gameId, node, (old, it) -> it.numSim >= old.numSim ? it : old);
    }

    /**
     * The node of an earlier decision for the state of the game, or a new one. The game does not go back, so if there is
     * one then all others are dropped, those below it are added again by the search.
     */
    static MCTSGameTree getNode(final LRUCache<Long, MCTSGameTree> cache, final MagicGame game) {
        final long gid = game.getStateId();
        final MCTSGameTree candidate = cache.get(gid);

        if (candidate != null) {
            assert log("CACHE HIT");
            assert log("HIT  : " + game.getIdString());
            cache.clear();
            return candidate;
        } else {
            assert log("CACHE MISS");
            assert log("MISS : " + game.getIdString());
            final MCTSGameTree root = new MCTSGameTree(true, -1);
            return root;
        }
    }

    boolean hasDetails() {
        return details != null;
    }

    MCTSNodeDetails getDetails() {
        return details;
    }

    void setDetails(final MCTSNodeDetails aDetails) {
        details = aDetails;
        if (hidden == null && details.canPlayHiddenCard) {
            hidden = new MCTSGameTree(isAI(), -1);
        }
    }

    /** It is not one of the children, never has details and is never solved as the cards are not the same each time. */
    MCTSGameTree getHidden() {
        return hidden;
    }

    MCTSGameTree getBestChild() {
        MCTSGameTree best = null;
        double bestS = Double.NEGATIVE_INFINITY;
        for (final MCTSGameTree child : children) {
            final double S = child.modify(child.getUCT(numSim));
            if (S > bestS) {
                bestS = S;
                best = child;
            }
        }
        return best;
    }

    boolean hasUnexplored() {
        return children.size() < details.numChoices;
    }

    boolean isAI() {
        return details.isAI;
    }

    boolean isOpp() {
        return !isAI();
    }

    boolean isSolved() {
        return evalScore == Integer.MAX_VALUE || evalScore == Integer.MIN_VALUE;
    }

    /** A visit that is lost for the player that chooses this node, so that other threads choose another one. */
    void recordVirtualLoss() {
        numSim++;
        sum += getVirtualReward();
    }

    void removeVirtualLoss() {
        numSim--;
        sum -= getVirtualReward();
    }

    /** The reward is for the AI, so the opponent loses with 1. */
    private double getVirtualReward() {
        return isParentAI ? 0.0 : 1.0;
    }

    void updateScore(final MCTSGameTree child, final double delta) {
        final double oldMean = (numSim > 0) ? sum/numSim : 0;
        sum += delta;
        numSim += 1;
        final double newMean = sum/numSim;
        // see http://datagenetics.com/blog/november22017/index.html for the derivation
        final double varianceTimesN = variance * (numSim - 1) + (delta - oldMean) * (delta - newMean);
        variance = varianceTimesN/numSim;

        //if child has sufficient simulations, backup using robust max instead of average
        if (child != null && child.getNumSim() > maxChildSim) {
            maxChildSim = child.getNumSim();
            sum = child.sum;
            numSim = child.numSim;
        }
    }

    double getUCT(final int parentSims) {
        // it was at the end of a path but a hidden card was played before
        if (numSim == 0) {
            return Double.POSITIVE_INFINITY;
        }
        return getV() + MCTSAI.UCB1_C * Math.sqrt(Math.log(parentSims) / getNumSim());
    }

    //decrease score of lose node, boost score of win nodes
    double modify(final double sc) {
        if ((!isParentAI && isAIWin()) || (isParentAI && isAILose())) {
            return sc - 2.0;
        } else if ((isParentAI && isAIWin()) || (!isParentAI && isAILose())) {
            return sc + 2.0;
        } else {
            return sc;
        }
    }

    boolean isAIWin() {
        return evalScore == Integer.MAX_VALUE;
    }

    boolean isAILose() {
        return evalScore == Integer.MIN_VALUE;
    }

    void incLose(final int lsteps) {
        numLose++;
        steps = Math.max(steps, lsteps);
        // not solved if the player could still play a hidden card
        if (hidden == null && numLose == details.numChoices) {
            if (isAI()) {
                setAILose(steps);
            } else {
                setAIWin(steps);
            }
        }
    }

    int getChoice() {
        return choice;
    }

    int getSteps() {
        return steps;
    }

    void setFinished(final double score) {
        if (score > 0.5) {
            setAIWin(0);
        } else {
            setAILose(0);
        }
    }

    void setAIWin(final int aSteps) {
        evalScore = Integer.MAX_VALUE;
        steps = aSteps;
    }

    void setAILose(final int aSteps) {
        evalScore = Integer.MIN_VALUE;
        steps = aSteps;
    }

    // score child nodes based on number of simulations, aka Robust Child strategy
    // this option is used because it is most common option seen in the literature
    // other options may be better but we need to verify that experimentally before switching
    double getDecision() {
        //boost decision score of win nodes by BOOST, lose nodes are only chosen if there is nothing else
        final int BOOST = 1000000;
        if (isAIWin()) {
            return BOOST + getNumSim();
        } else if (isAILose()) {
            return getNumSim() - BOOST;
        } else {
            return getNumSim();
        }
    }

    int getNumSim() {
        return numSim;
    }

    private double getSum() {
        // AI is max player, other is min player
        return isParentAI ? sum : -sum;
    }

    public double getAvg() {
        return sum / numSim;
    }

    double getV() {
        return getSum() / numSim;
    }

    MCTSGameTree addChild() {
        final MCTSGameTree child = new MCTSGameTree(isAI(), children.size());
        children.add(child);
        return child;
    }

    MCTSGameTree first() {
        return children.get(0);
    }

    @Override
    public Iterator<MCTSGameTree> iterator() {
        return children.iterator();
    }

    int size() {
        return children.size();
    }
}

/** What the tree has to know about the game at a node. It is made before the game goes on and never changes. */
class MCTSNodeDetails {

    final boolean isAI;
    final int numChoices;
    final long gameId; // 0 if not AI, those are not cached
    final boolean canPlayHiddenCard;
    String[] choicesStr; // null without assertions
    private long stateId; // 0 without assertions, of all nodes

    MCTSNodeDetails(final MagicGame game, final List<Object[]> choices) {
        isAI = game.getNextEvent().getPlayer() == game.getScorePlayer();
        numChoices = choices.size();
        gameId = isAI ? game.getStateId() : 0;
        canPlayHiddenCard = MCTSAI.canPlayHiddenCard(game);
        assert (choicesStr = toStrings(choices)) != null;
        assert (stateId = game.getStateId()) == stateId;
    }

    private static String[] toStrings(final List<Object[]> choices) {
        return choices.stream().map(it -> MCTSGameTree.obj2String(it[0])).toArray(String[]::new);
    }

    /** The game has to be the same each time that the choices of a path are made. */
    boolean check(final MagicGame game, final List<Object[]> choices) {
        return stateId == game.getStateId() && Arrays.equals(choicesStr, toStrings(choices));
    }

    boolean print(final MagicGame game, final List<Object[]> choices) {
        MagicGameLog.log("NODE : " + stateId);
        MagicGameLog.log("GAME : " + game.getStateId() + " " + game.getIdString());
        MagicGameLog.log("NODE : " + Arrays.toString(choicesStr));
        MagicGameLog.log("GAME : " + Arrays.toString(toStrings(choices)));
        return true;
    }
}
