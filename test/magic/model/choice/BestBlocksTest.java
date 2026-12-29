package magic.model.choice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.ai.ArtificialScoringSystem;
import magic.data.GeneralConfig;
import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPermanentState;
import magic.model.score.MagicGameCombatScore;
import magic.test.TestGameBuilder;

/** The number of blocks that the AI plays out is limited, and it still finds those that matter. */
public class BestBlocksTest {

    private MagicDeclareBlockersResultBuilder builder;

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    /** The first player is the AI and blocks. */
    private static MagicGame createGame(final int life, final List<String> attackers, final List<String> blockers) {
        final MagicGame start = TestGameBuilder.createDuel().nextGame();
        for (final String name : attackers) {
            TestGameBuilder.createPermanent(start.getPlayer(1), name).setState(MagicPermanentState.Attacking);
        }
        for (final String name : blockers) {
            TestGameBuilder.createPermanent(start.getPlayer(0), name);
        }
        start.getPlayer(0).setLife(life);
        start.update();
        final MagicGame game = new MagicGame(start, start.getPlayer(0));
        game.update();
        return game;
    }

    private List<MagicDeclareBlockersResult> build(final int life, final String attacker, final int attackers, final String blocker, final int blockers) {
        return build(createGame(life, Collections.nCopies(attackers, attacker), Collections.nCopies(blockers, blocker)));
    }

    private List<MagicDeclareBlockersResult> build(final MagicGame game) {
        final long id = game.getStateId();
        builder = new MagicDeclareBlockersResultBuilder(game, game.getPlayer(0), false);
        assertEquals("game is the same after it", id, game.getStateId());

        final Collection<Object> results = builder.getResults();
        final List<MagicDeclareBlockersResult> blocks = new ArrayList<>();
        for (final Object result : results) {
            blocks.add((MagicDeclareBlockersResult)result);
        }
        return blocks;
    }

    @Test
    public void allIfThereAreFew() {
        // no block, each of the two, or both
        assertEquals(4, build(20, "Craw Wurm", 1, "Hill Giant", 2).size());
        assertEquals(4, builder.getNumScored());
    }

    @Test
    public void limited() {
        for (final int size : new int[] {8, 12, 20}) {
            build(20, "Hill Giant", size, "Grizzly Bears", size);
            final int scored = builder.getNumScored();
            assertTrue(size + " attackers: " + scored, scored <= MagicDeclareBlockersResultBuilder.MAX_SCORED + 1);
        }
        build(20, "Craw Wurm", 1, "Llanowar Elves", 24);
        assertTrue(builder.getNumScored() <= MagicDeclareBlockersResultBuilder.MAX_ALL);
    }

    /** Each attacker has to be blocked, by one creature only. */
    @Test
    public void survives() {
        for (final int size : new int[] {7, 12}) {
            final MagicDeclareBlockersResult best = build(1, "Craw Wurm", size, "Grizzly Bears", size).get(0);
            assertTrue("score " + best.getScore(), best.getScore() > ArtificialScoringSystem.LOSE_GAME_SCORE / 2);
            for (final MagicCombatCreature[] creatures : best) {
                assertEquals(2, creatures.length);
            }
        }
    }

    /** Finds one that is as good as this, which needs a blocker for an attacker that is less dangerous. */
    @Test
    public void improved() {
        final String[][] block = {
            {"Llanowar Elves", "Grizzly Bears"},
            {"Llanowar Elves"},
            {"Savannah Lions", "Giant Spider"},
            {"Typhoid Rats"},
            {"Scathe Zombies", "Typhoid Rats"},
            {"Giant Spider", "Air Elemental"},
            {"Air Elemental", "Air Elemental"},
            {"Air Elemental", "Serra Angel"},
            {"Serra Angel"},
        };
        final List<String> attackers = new ArrayList<>();
        final List<String> blockers = new ArrayList<>();
        for (final String[] names : block) {
            attackers.add(names[0]);
            blockers.addAll(Arrays.asList(names).subList(1, names.length));
        }
        final MagicGame game = createGame(18, attackers, blockers);

        final List<MagicPermanent> unusedAttackers = new ArrayList<>(game.getPlayer(1).getPermanents());
        final List<MagicPermanent> unusedBlockers = new ArrayList<>(game.getPlayer(0).getPermanents());
        final MagicDeclareBlockersResult expected = new MagicDeclareBlockersResult(0, 0);
        for (final String[] names : block) {
            final MagicCombatCreature[] creatures = new MagicCombatCreature[names.length];
            for (int i = 0; i < names.length; i++) {
                creatures[i] = new MagicCombatCreature(take(i == 0 ? unusedAttackers : unusedBlockers, names[i]));
            }
            expected.add(creatures);
        }
        final int score = new MagicGameCombatScore(game, game.getPlayer(1), game.getPlayer(0)).getScore(expected);

        final int best = build(game).get(0).getScore();
        assertTrue(best + " is less than " + score, best >= score);
    }

    private static MagicPermanent take(final List<MagicPermanent> permanents, final String name) {
        final MagicPermanent found = permanents.stream().filter(it -> it.getName().equals(name)).findFirst().get();
        permanents.remove(found);
        return found;
    }

    @Test
    public void eachBlockerOnceAndNoBlockTwice() {
        final Set<List<MagicPermanent>> seen = new HashSet<>();
        for (final MagicDeclareBlockersResult result : build(20, "Hill Giant", 7, "Grizzly Bears", 7)) {
            final List<MagicPermanent> all = new ArrayList<>();
            for (final MagicCombatCreature[] creatures : result) {
                for (final MagicCombatCreature creature : creatures) {
                    all.add(creature.permanent);
                }
            }
            assertEquals(all.size(), new HashSet<>(all).size());
            assertTrue(seen.add(all));
        }
        assertTrue(seen.size() > 1);
    }
}
