package magic.model.choice;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import magic.ai.ArtificialScoringSystem;
import magic.model.MagicGame;
import magic.model.MagicPlayer;
import magic.model.score.MagicCombatScore;
import magic.model.score.MagicFastCombatScore;
import magic.model.score.MagicGameCombatScore;
import magic.model.score.MagicMultipleScoreRanking;
import magic.model.score.MagicScoreRanking;
import magic.model.score.MagicSingleScoreRanking;

/**
 * Finds the best blocks for the AI. Each block that is scored is played out, so their number is limited: all blocks are
 * only tried if there are few, otherwise it is decided for one attacker at a time and the best one is improved.
 */
public class MagicDeclareBlockersResultBuilder {

    private static final Collection<Object> EMPTY_RESULT =
        Collections.<Object>singletonList(new MagicDeclareBlockersResult(0,0));
    private static final int MAX_RESULTS=12;
    private static final int MAX_ATTACKERS=3;
    private static final int MAX_TURN=1;
    /** Try all blocks if there are at most this many. */
    static final int MAX_ALL = 500;
    /** Otherwise score at most this many. */
    static final int MAX_SCORED = 2000;
    /** The part of it that is left to improve the best block. */
    private static final int MAX_IMPROVED = 500;
    /** Number of blocks to continue with after each attacker, those that were dropped too early are the most missed. */
    private static final int MAX_KEPT = 50;
    /** Number of groups of blockers to try for an attacker. */
    private static final int MAX_GROUPS = 50;

    /** Index of the attacker for a creature that does not block. */
    private static final int NOT_BLOCKING = -1;

    private final MagicGame game;
    private final MagicPlayer attackingPlayer;
    private final MagicPlayer defendingPlayer;
    private final boolean fast;
    private MagicScoreRanking results;
    private MagicDeclareBlockersResult result;
    private MagicCombatScore combatScore;
    private MagicCombatCreature[] attackers;
    private Set<MagicCombatCreature> blockers;
    private boolean defending;
    private int position;
    private final List<MagicDeclareBlockersResult> all = new ArrayList<>();
    private final Map<List<List<MagicCombatCreature>>, Integer> scores = new HashMap<>();

    MagicDeclareBlockersResultBuilder(final MagicGame game,final MagicPlayer defendingPlayer,final boolean fast) {
        this.game=game;
        this.defendingPlayer=defendingPlayer;
        this.attackingPlayer=defendingPlayer.getOpponent();
        this.fast=fast;

        build();
    }

    Collection<Object> getResults() {
        return results == null ? EMPTY_RESULT : results.getResults();
    }

    int getNumScored() {
        return position;
    }

    private int addResult(final MagicDeclareBlockersResult block) {
        final int score = combatScore.getScore(block);
        if (results.addScore(score)) {
            results.addScoreResult(new MagicDeclareBlockersResult(block, position, score));
        }
        position++;
        return score;
    }

    /** The blockers of each attacker, and how good it is for the defending player. */
    private record Block(List<List<MagicCombatCreature>> blockers, int value) {

        boolean isUsed(final MagicCombatCreature blocker) {
            return blockers.stream().anyMatch(it -> it.contains(blocker));
        }

        int getAttacker(final MagicCombatCreature blocker) {
            for (int i = 0; i < blockers.size(); i++) {
                if (blockers.get(i).contains(blocker)) {
                    return i;
                }
            }
            return NOT_BLOCKING;
        }

        List<List<MagicCombatCreature>> with(final int index, final List<MagicCombatCreature> added) {
            final List<List<MagicCombatCreature>> copy = new ArrayList<>(blockers);
            copy.set(index, added);
            return copy;
        }
    }

    /**
     * Decides for one attacker at a time, the most dangerous first, and continues with the best blocks so far. An attacker
     * that is not decided yet is not blocked. If that loses the game then it also tries to block as many of those as it can,
     * as otherwise it would not find out which blocks survive the attack.
     *
     * Each attacker gets an equal part of the blocks that can still be scored, so that all of them are decided.
     */
    private void buildBlockersByAttacker() {
        final List<List<MagicCombatCreature>> none = Collections.nCopies(attackers.length, Collections.emptyList());
        List<Block> kept = Collections.singletonList(getBlock(none, attackers.length));
        for (int index = attackers.length - 1; index >= 0; index--) {
            final int end = position + (MAX_SCORED - MAX_IMPROVED - position) / (index + 1);
            final List<Block> next = new ArrayList<>();
            for (final Block block : kept) {
                for (final List<MagicCombatCreature> option : getOptions(block, index)) {
                    if (position < end || next.isEmpty()) {
                        next.add(getBlock(block.with(index, option), index));
                    }
                }
            }
            next.sort((a, b) -> Integer.compare(b.value, a.value));
            kept = next.subList(0, Math.min(MAX_KEPT, next.size()));
        }
        improve(kept.get(0));
    }

    /**
     * Moves a blocker to another attacker or out of combat, or swaps two of them, as long as that makes the block better. A
     * blocker may have been used for one attacker while it is needed more for a later one, or be of use in addition to
     * those that deal lethal damage already.
     */
    private void improve(final Block start) {
        final Set<MagicCombatCreature> candidates = new LinkedHashSet<>();
        for (final MagicCombatCreature attacker : attackers) {
            candidates.addAll(Arrays.asList(attacker.candidateBlockers));
        }

        Block best = start;
        Block previous;
        do {
            previous = best;
            for (final MagicCombatCreature blocker : candidates) {
                for (int index = NOT_BLOCKING; index < attackers.length; index++) {
                    best = getBetter(best, Map.of(blocker, index));
                }
                for (final MagicCombatCreature other : candidates) {
                    if (other != blocker) {
                        best = getBetter(best, Map.of(blocker, best.getAttacker(other), other, best.getAttacker(blocker)));
                    }
                }
            }
        } while (best != previous);
    }

    /** The block after the moves, each to the index of an attacker, or the same block if that is not better or not possible. */
    private Block getBetter(final Block block, final Map<MagicCombatCreature, Integer> moves) {
        if (position >= MAX_SCORED) {
            return block;
        }
        for (final Map.Entry<MagicCombatCreature, Integer> move : moves.entrySet()) {
            final int index = move.getValue();
            if (index != NOT_BLOCKING && !Arrays.asList(attackers[index].candidateBlockers).contains(move.getKey())) {
                return block;
            }
        }

        final List<List<MagicCombatCreature>> moved = new ArrayList<>();
        for (int i = 0; i < attackers.length; i++) {
            final int index = i;
            // always in the same order, which decides how the damage is dealt
            moved.add(Stream.of(attackers[i].candidateBlockers)
                .filter(it -> (moves.containsKey(it) ? moves.get(it) : block.getAttacker(it)) == index)
                .toList()
            );
        }
        final int value = getValue(moved);
        return value > block.value ? new Block(moved, value) : block;
    }

    /** No blocker, each single one, and groups that deal lethal damage to the attacker only together. */
    private List<List<MagicCombatCreature>> getOptions(final Block block, final int index) {
        final MagicCombatCreature attacker = attackers[index];
        final List<MagicCombatCreature> candidates = new ArrayList<>();
        for (final MagicCombatCreature blocker : attacker.candidateBlockers) {
            if (!block.isUsed(blocker)) {
                candidates.add(blocker);
            }
        }

        final List<List<MagicCombatCreature>> options = new ArrayList<>();
        options.add(Collections.emptyList());
        final Set<Long> tried = new HashSet<>();
        for (final MagicCombatCreature blocker : candidates) {
            if (tried.add(getKind(blocker))) {
                options.add(Collections.singletonList(blocker));
            }
        }
        addGroups(options, options.size() + MAX_GROUPS, new ArrayList<>(), candidates, attacker.lethalDamage);
        return options;
    }

    /** The same for creatures that are equal, such as two tokens, only one of them has to be tried. */
    private static long getKind(final MagicCombatCreature creature) {
        return creature.permanent.getRenderKey();
    }

    /** Adds the group with each way to deal the rest of the lethal damage, until there are maxSize options. */
    private static void addGroups(
        final List<List<MagicCombatCreature>> options,
        final int maxSize,
        final List<MagicCombatCreature> group,
        final List<MagicCombatCreature> candidates,
        final int lethalDamage
    ) {
        int power = candidates.stream().mapToInt(it -> it.power).sum();
        final Set<Long> tried = new HashSet<>();
        for (int i = 0; i < candidates.size() && power >= lethalDamage && options.size() < maxSize; i++) {
            final MagicCombatCreature blocker = candidates.get(i);
            power -= blocker.power;
            if (!tried.add(getKind(blocker))) {
                continue;
            }
            group.add(blocker);
            if (blocker.power < lethalDamage) {
                addGroups(options, maxSize, group, candidates.subList(i + 1, candidates.size()), lethalDamage - blocker.power);
            } else if (group.size() > 1) {
                options.add(new ArrayList<>(group));
            }
            group.remove(group.size() - 1);
        }
    }

    /** The attackers before index are not decided yet. */
    private Block getBlock(final List<List<MagicCombatCreature>> chosen, final int index) {
        final Block block = new Block(chosen, getValue(chosen));
        if (index == 0 || block.value > ArtificialScoringSystem.LOSE_GAME_SCORE / 2) {
            return block;
        }
        return new Block(chosen, Math.max(block.value, getValue(blockOthers(block, index))));
    }

    /** Uses each remaining blocker for at most one of the attackers before index, so that most of the damage is blocked. */
    private List<List<MagicCombatCreature>> blockOthers(final Block block, final int index) {
        final List<Integer> others = new ArrayList<>();
        for (int i = 0; i < index; i++) {
            others.add(i);
        }
        others.sort((a, b) -> Integer.compare(attackers[b].power, attackers[a].power));

        final Map<MagicCombatCreature, Integer> blocked = new HashMap<>();
        for (final int other : others) {
            findBlocker(block, other, blocked, new HashSet<>());
        }

        final List<List<MagicCombatCreature>> result = new ArrayList<>(block.blockers);
        blocked.forEach((blocker, other) -> result.set(other, Collections.singletonList(blocker)));
        return result;
    }

    /** Finds a blocker for the attacker, those that are used already may have to block another attacker instead. */
    private boolean findBlocker(
        final Block block,
        final int index,
        final Map<MagicCombatCreature, Integer> blocked,
        final Set<MagicCombatCreature> tried
    ) {
        for (final MagicCombatCreature blocker : attackers[index].candidateBlockers) {
            if (!block.isUsed(blocker) && tried.add(blocker)) {
                final Integer other = blocked.get(blocker);
                if (other == null || findBlocker(block, other, blocked, tried)) {
                    blocked.put(blocker, index);
                    return true;
                }
            }
        }
        return false;
    }

    /** Plays it out, unless that was done before. */
    private int getValue(final List<List<MagicCombatCreature>> chosen) {
        final Integer known = scores.get(chosen);
        if (known != null) {
            return known;
        }
        final MagicDeclareBlockersResult block = new MagicDeclareBlockersResult(0, 0);
        for (int i = 0; i < attackers.length; i++) {
            final List<MagicCombatCreature> creatures = new ArrayList<>();
            creatures.add(attackers[i]);
            creatures.addAll(chosen.get(i));
            block.add(creatures.toArray(new MagicCombatCreature[0]));
        }
        final int score = addResult(block);
        final int value = defending ? score : -score;
        scores.put(chosen, value);
        return value;
    }

    /** Adds all blocks, or one more than MAX_ALL if there are more. */
    private void buildBlockersForAttacker(final int index) {

        if (all.size() > MAX_ALL) {
            return;
        }

        // A new result is found.
        if (index==attackers.length) {
            all.add(new MagicDeclareBlockersResult(result,0,0));
            return;
        }

        // Get the remaining candidate blockers.
        final MagicCombatCreature attacker=attackers[index];
        final MagicCombatCreature[] candidateBlockers=new MagicCombatCreature[attacker.candidateBlockers.length];
        int blockersSize=0;
        for (final MagicCombatCreature blocker : attacker.candidateBlockers) {
            if (blockers.contains(blocker)) {
                candidateBlockers[blockersSize++]=blocker;
            }
        }

        // No blockers.
        result.addLast(new MagicCombatCreature[]{attacker});
        buildBlockersForAttacker(index+1);
        result.removeLast();
        if (blockersSize == 0) {
            return;
        }

        // One blocker.
        if (blockersSize == 1) {
            final MagicCombatCreature blocker = candidateBlockers[0];
            blockers.remove(blocker);
            result.addLast(new MagicCombatCreature[]{attacker,blocker});
            buildBlockersForAttacker(index+1);
            result.removeLast();
            blockers.add(blocker);
            return;
        }

        // Single blocker which does not deal lethal damage to the attacker.
        // Not sufficient: might want to chump block with multiple blockers to
        // survive the attack or damage the attackers enough to finish it off
        // with direct damage
        int lethalDamage = attacker.lethalDamage;
        for (int blockerIndex = 0; blockerIndex < blockersSize; blockerIndex++) {
            final MagicCombatCreature blocker=candidateBlockers[blockerIndex];
            if (blocker.power < lethalDamage) {
                blockers.remove(blocker);
                result.addLast(new MagicCombatCreature[]{attacker,blocker});
                buildBlockersForAttacker(index+1);
                result.removeLast();
                blockers.add(blocker);
            }
        }

        // All combinations of blockers that deal lethal damage to the attacker.
        final MagicCombatCreature[] creatures = new MagicCombatCreature[blockersSize+1];
        creatures[0] = attacker;
        int size = 1;
        final int[] blockerSteps = new int[blockersSize];
        final int lastBlockerIndex = blockersSize-1;
        int blockerIndex = 0;
        MagicCombatCreature blocker;
        while (blockerIndex >= 0 && all.size() <= MAX_ALL) {
            switch (blockerSteps[blockerIndex]++) {
                case 0:
                    blocker = candidateBlockers[blockerIndex];
                    blockers.remove(blocker);
                    lethalDamage -= blocker.power;
                    creatures[size++] = blocker;
                    // Lethal blocking combination.
                    if (lethalDamage <= 0) {
                        result.addLast(Arrays.copyOf(creatures,size));
                        buildBlockersForAttacker(index+1);
                        result.removeLast();
                    } else if (blockerIndex < lastBlockerIndex) {
                        blockerIndex++;
                    }
                    break;
                case 1:
                    blocker = candidateBlockers[blockerIndex];
                    blockers.add(blocker);
                    lethalDamage += blocker.power;
                    size--;
                    if (blockerIndex < lastBlockerIndex) {
                        blockerIndex++;
                    }
                    break;
                case 2:
                    blockerSteps[blockerIndex--] = 0;
                    break;
            }
        }
    }

    private void build() {
        final MagicCombatCreatureBuilder creatureBuilder=new MagicCombatCreatureBuilder(game,attackingPlayer,defendingPlayer);

        // Check if none of the defending player's creatures can block.
        if (!creatureBuilder.buildBlockers()) {
            return;
        }

        // Check if none of the attackers can be blocked.
        blockers=creatureBuilder.getBlockers();
        if (!creatureBuilder.buildBlockableAttackers()) {
            return;
        }

        attackers=new MagicCombatCreature[creatureBuilder.getAttackers().size()];
        creatureBuilder.getAttackers().toArray(attackers);
        defending=game.getScorePlayer()==defendingPlayer;

        // determine how to score a block.
        if (fast) {
            results=new MagicSingleScoreRanking(defending);
            if (attackers.length>MAX_ATTACKERS||game.getRelativeTurn()>MAX_TURN) {
                combatScore=new MagicFastCombatScore(defendingPlayer,game.getScorePlayer());
            } else {
                combatScore=new MagicGameCombatScore(game,attackingPlayer,defendingPlayer);
            }
        } else {
            results=new MagicMultipleScoreRanking(MAX_RESULTS,defending);
            combatScore=new MagicGameCombatScore(game,attackingPlayer,defendingPlayer);
        }

        // find best combinations of attackers and blockers.
        result=new MagicDeclareBlockersResult(0,0);
        position=0;

        buildBlockersForAttacker(0);
        if (all.size() <= MAX_ALL) {
            all.forEach(this::addResult);
        } else {
            all.clear();
            buildBlockersByAttacker();
        }
    }
}
