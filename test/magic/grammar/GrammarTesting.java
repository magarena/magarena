package magic.grammar;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.ArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import magic.model.MagicAbility;
import magic.utility.FileIO;

/** What the tests of all grammars have in common. */
final class GrammarTesting {

    static final File SCRIPTS = new File("release/Magarena/scripts");

    /** The regex rules that {@link StaticGrammar} replaces. Which one was used makes no difference, as they all add 0 to the score of the AI. */
    static final Set<MagicAbility> REPLACED = EnumSet.of(
        MagicAbility.PairedPump,
        MagicAbility.PairedGain,
        MagicAbility.ConditionPumpGainGroup,
        MagicAbility.ConditionPumpGroup,
        MagicAbility.ConditionPumpGroupAlt,
        MagicAbility.ConditionPumpGain,
        MagicAbility.ConditionPumpGainAlt,
        MagicAbility.ConditionPumpGainUnless,
        MagicAbility.ConditionGainGroup,
        MagicAbility.ConditionGainGroupAlt,
        MagicAbility.LordPumpGain,
        MagicAbility.LordPump,
        MagicAbility.LordPumpEach,
        MagicAbility.LordPumpX,
        MagicAbility.LordGain,
        MagicAbility.LordGainCan
    );

    private GrammarTesting() {}

    /** Every distinct ability of a card script. */
    static Set<String> loadAbilities() {
        // effects that create tokens load the script of the token
        System.setProperty("magarena.dir", "release");
        final Set<String> abilities = new TreeSet<>();
        for (final File file : SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt"))) {
            for (final String text : FileIO.toProp(file).getProperty("ability", "").split("\\s*;\\s*")) {
                if (!text.isEmpty()) {
                    abilities.add(text);
                }
            }
        }
        return abilities;
    }

    /**
     * Looks for ambiguity that no card shows yet, with a fixed seed to be repeatable.
     * Also fails if a part of the grammar was never used.
     */
    static void assertGeneratedHaveOneParse(
        final Grammar grammar,
        final String start,
        final Function<String, List<ParseTree>> parser,
        final Consumer<String> visitor
    ) {
        final Random random = new Random(1);
        final Set<Production> unused = grammar.getReachable(start);
        final List<String> failures = new ArrayList<>();
        for (int i = 0; i < 30000; i++) {
            final String text = grammar.generate(start, random);
            final List<ParseTree> trees = parser.apply(text);
            if (trees.size() != 1) {
                failures.add(text + "\n    " + trees);
            } else {
                final Set<Production> used = new HashSet<>();
                trees.get(0).collectProductions(used);
                unused.removeAll(used);
                visitor.accept(text);
            }
        }
        assertNone("not unique", failures);
        assertTrue("never generated: " + unused, unused.isEmpty());
    }

    /** All abilities that rules of the grammar are labelled with. */
    static Set<MagicAbility> labels(final Grammar grammar, final String start) {
        final Set<MagicAbility> labels = EnumSet.noneOf(MagicAbility.class);
        for (final Production production : grammar.getReachable(start)) {
            if (production.getLabel() instanceof MagicAbility) {
                labels.add((MagicAbility)production.getLabel());
            }
        }
        return labels;
    }

    static <T> T buildOrNull(final Supplier<T> builder) {
        try {
            return builder.get();
        } catch (final RuntimeException | StackOverflowError ex) {
            // some unknown filters make MagicTargetFilterFactory recurse without end
            return null;
        }
    }

    /** It is slow to run out of a large stack, see buildOrNull. */
    static void inSmallStack(final Runnable runnable) {
        final FutureTask<Void> task = new FutureTask<>(runnable, null);
        new Thread(null, task, "small stack", 256 * 1024).start();
        try {
            task.get();
        } catch (final InterruptedException | ExecutionException ex) {
            throw new AssertionError(ex.getCause() == null ? ex.toString() : ex.getCause().getMessage(), ex);
        }
    }

    static void assertNone(final String problem, final List<String> texts) {
        assertTrue(
            texts.size() + " " + problem + ":\n  " + String.join("\n  ", texts.subList(0, Math.min(60, texts.size()))),
            texts.isEmpty()
        );
    }
}
