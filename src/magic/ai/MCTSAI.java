package magic.ai;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import magic.data.LRUCache;
import magic.model.MagicGame;
import magic.model.MagicGameLog;
import magic.model.MagicPlayer;
import magic.model.MagicRandom;
import magic.model.choice.MagicBuilderPayManaCostResult;
import magic.model.event.MagicEvent;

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

    static {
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

    //cache nodes to reuse them in later decision
    private final LRUCache<Long, MCTSGameTree> CACHE = new LRUCache<>(1000);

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
        final MCTSGameTree root = MCTSGameTree.getNode(CACHE, aiGame, RCHOICES);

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
                TreeUpdate(this, root, aiGame, executor, END_TIME, RCHOICES, seeds);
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
        final List<MCTSGameTree> path,
        final List<Object[]> RCHOICES,
        final MagicRandom rng
    ) {
        final int[] picks = path.stream().skip(1).mapToInt(MCTSGameTree::getChoice).toArray();
        final MCTSNodeDetails[] known = path.stream().map(MCTSGameTree::getDetails).toArray(MCTSNodeDetails[]::new);
        return () -> {
            SimulationResult result = SimulationResult.DRAW;
            try {
                result = simulate(aiGame, picks, known, RCHOICES, CHEAT, rng);
            } finally {
                // if it is interrupted then it did not get to the end of the path or of the game
                final SimulationResult found = Thread.currentThread().isInterrupted() ? SimulationResult.DRAW : result;
                results.offer(() -> addResult(path, found));
            }
        };
    }

    /**
     * What a simulation found out about the last node of its path. The details are null if they were known, or if there
     * are none as the game is finished.
     */
    private record SimulationResult(MCTSNodeDetails details, boolean isFinished, double score) {
        static final SimulationResult DRAW = new SimulationResult(null, false, 0.5);
    }

    /**
     * Everything that needs the game, which is nearly all of the work. This and what it calls is static and does not get
     * a node, so that it can not use the tree, which is changed at the same time.
     *
     * @param picks the choice at each node of the path
     * @param known details of each node of the path and of the one it leads to, which are null if not known
     */
    private static SimulationResult simulate(
        final MagicGame aiGame,
        final int[] picks,
        final MCTSNodeDetails[] known,
        final List<Object[]> RCHOICES,
        final boolean cheat,
        final MagicRandom rng
    ) {
        final MagicGame game = new MagicGame(aiGame, aiGame.getScorePlayer());
        replay(game, picks, known, RCHOICES);

        final List<Object[]> choices = known[picks.length] == null ? getNextChoices(game, RCHOICES) : Collections.emptyList();
        final MCTSNodeDetails details = choices.isEmpty() ? null : new MCTSNodeDetails(game, choices);

        final boolean isFinished = game.isFinished();
        return new SimulationResult(details, isFinished, randomPlay(game, cheat, rng));
    }

    /** Makes the choices of the path, which were picked without the game. */
    private static void replay(final MagicGame game, final int[] picks, final MCTSNodeDetails[] known, final List<Object[]> RCHOICES) {
        for (int i = 0; i < picks.length && !Thread.currentThread().isInterrupted(); i++) {
            final List<Object[]> choices = getNextChoices(game, RCHOICES);
            assert known[i].check(game, choices) :
                "ERROR! Inconsistent node found" + "\n" + game + " " + printPath(picks, known) + " " + known[i].print(game, choices);
            game.executeNextEvent(choices.get(picks[i]));
        }
    }

    private static void addResult(final List<MCTSGameTree> path, final SimulationResult result) {
        final MCTSGameTree last = path.get(path.size() - 1);
        if (result.details() != null) {
            last.setDetails(result.details());
        }
        if (result.isFinished()) {
            last.setFinished(result.score());
        }
        // propagate result of random play up the path
        backpropagate(result.score(), path);
    }

    private static void backpropagate(final double score, final List<MCTSGameTree> path) {
        MCTSGameTree child = null;
        for (int i = path.size() - 1; i >= 0; i--) {
            final MCTSGameTree parent = path.get(i);
            parent.removeVirtualLoss();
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
        final MagicGame aiGame,
        final ExecutorService executor,
        final long END_TIME,
        final List<Object[]> RCHOICES,
        final MagicRandom seeds
    ) {
        if (updateTree(root, aiGame, executor, END_TIME, RCHOICES, seeds)) {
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
        final List<MCTSGameTree> path = growTree(root);

        assert path.size() >= 2 : "ERROR! length of MCTS path is " + path.size();

        // virtual loss + game theoretic value propagation
        MCTSGameTree child = null;
        MCTSGameTree parent = null;
        for (int i = path.size() - 1; i >= 0; i--) {
            child = parent;
            parent = path.get(i);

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
     * Picks the path with only what is known in the tree. It ends early at a node without details, either the game is
     * finished there or the first simulation from it is still running.
     */
    private List<MCTSGameTree> growTree(final MCTSGameTree root) {
        final List<MCTSGameTree> path = new ArrayList<>();
        boolean found = false;
        MCTSGameTree curr = root;
        path.add(curr);

        while (curr.hasDetails()) {

            //look for first non root AI node along this path and add it to cache
            if (!found && curr != root && curr.isAI()) {
                found = true;
                MCTSGameTree.addNode(CACHE, curr);
            }

            //there are unexplored children of node
            //assume we explore children of a node in increasing order of the choices
            if (curr.hasUnexplored()) {
                path.add(curr.addChild());
                return path;
            }

            //all the children are in the tree, find the "best" child to explore
            MCTSGameTree next = null;
            double bestS = Double.NEGATIVE_INFINITY ;
            for (final MCTSGameTree child : curr) {
                final double raw = child.getUCT();
                final double S = child.modify(raw);
                if (S > bestS) {
                    bestS = S;
                    next = child;
                }
            }

            //move down the tree
            curr = next;
            path.add(curr);
        }

        return path;
    }

    //returns a reward in the range [0, 1]
    private static double randomPlay(final MagicGame game, final boolean cheat, final MagicRandom rng) {
        //terminal node, no need for random play
        if (game.isFinished()) {
            return game.getLosingPlayer() == game.getScorePlayer() ? 0.0 : 1.0;
        }

        if (!cheat) {
            game.showRandomizedHiddenCards(rng);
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

            if (size == 1) {
                //single choice
                game.executeNextEvent(choices.get(0));
            } else {
                //multiple choice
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

    private final MCTSGameTree parent;
    private final LinkedList<MCTSGameTree> children = new LinkedList<>();
    private final int choice;
    private MCTSNodeDetails details; // null until a simulation got to the choice of this node
    private boolean isCached;
    private int numLose;
    private int numSim;
    private int evalScore;
    private int steps;
    private double sum;
    private double variance;

    //min sim for using robust max
    private int maxChildSim = MCTSAI.MIN_SIM;

    private MCTSGameTree(final MCTSGameTree parent, final int choice) {
        this.choice = choice;
        this.parent = parent;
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
        if (node.isCached()) {
            return;
        }
        cache.put(node.details.gameId, node);
        node.setCached();
        assert log("ADDED: " + node.details.gameId);
    }

    static MCTSGameTree getNode(final LRUCache<Long, MCTSGameTree> cache, final MagicGame game, final List<Object[]> choices) {
        final long gid = game.getStateId();
        final MCTSGameTree candidate = cache.get(gid);

        if (candidate != null) {
            assert log("CACHE HIT");
            assert log("HIT  : " + game.getIdString());
            return candidate;
        } else {
            assert log("CACHE MISS");
            assert log("MISS : " + game.getIdString());
            final MCTSGameTree root = new MCTSGameTree(null, -1);
            return root;
        }
    }

    boolean isCached() {
        return isCached;
    }

    private void setCached() {
        isCached = true;
    }

    boolean hasDetails() {
        return details != null;
    }

    MCTSNodeDetails getDetails() {
        return details;
    }

    void setDetails(final MCTSNodeDetails aDetails) {
        details = aDetails;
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
        return parent != null && parent.isOpp() ? 1.0 : 0.0;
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

    double getUCT() {
        return getV() + MCTSAI.UCB1_C * Math.sqrt(Math.log(parent.getNumSim()) / getNumSim());
    }

    //decrease score of lose node, boost score of win nodes
    double modify(final double sc) {
        if ((!parent.isAI() && isAIWin()) || (parent.isAI() && isAILose())) {
            return sc - 2.0;
        } else if ((parent.isAI() && isAIWin()) || (!parent.isAI() && isAILose())) {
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
        if (numLose == details.numChoices) {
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
        return parent.isAI() ? sum : -sum;
    }

    public double getAvg() {
        return sum / numSim;
    }

    double getV() {
        return getSum() / numSim;
    }

    MCTSGameTree addChild() {
        final MCTSGameTree child = new MCTSGameTree(this, children.size());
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
    String[] choicesStr; // null without assertions
    private long stateId; // 0 without assertions, of all nodes

    MCTSNodeDetails(final MagicGame game, final List<Object[]> choices) {
        isAI = game.getNextEvent().getPlayer() == game.getScorePlayer();
        numChoices = choices.size();
        gameId = isAI ? game.getStateId() : 0;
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
