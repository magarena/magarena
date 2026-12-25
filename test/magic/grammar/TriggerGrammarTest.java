package magic.grammar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.Supplier;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.model.MagicAbility;
import magic.model.MagicAbilityList;
import magic.model.RuleMatch;
import magic.utility.FileIO;

public class TriggerGrammarTest {

    private static final File SCRIPTS = new File("release/Magarena/scripts");

    // Lower this when the grammar covers more, never raise it.
    private static final int MAX_UNSUPPORTED = 0;

    private static Set<String> triggers;

    @BeforeClass
    public static void loadTriggers() {
        // effects that create tokens load the script of the token
        System.setProperty("magarena.dir", "release");
        triggers = new TreeSet<>();
        for (final File file : SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt"))) {
            for (final String text : FileIO.toProp(file).getProperty("ability", "").split("\\s*;\\s*")) {
                if (text.matches("(?i)when(ever)? .*")) {
                    triggers.add(text);
                }
            }
        }
        assertTrue("found only " + triggers.size() + " triggers", triggers.size() > 2000);
    }

    @Test
    public void everyTriggerHasOneParse() {
        final List<String> ambiguous = new ArrayList<>();
        final List<String> unsupported = new ArrayList<>();
        for (final String text : triggers) {
            final List<ParseTree> trees = TriggerGrammar.parse(text);
            if (trees.size() > 1) {
                ambiguous.add(text + "\n    " + trees.get(0) + "\n    " + trees.get(1));
            } else if (TriggerGrammar.match(text) == null) {
                unsupported.add(text);
            }
        }
        assertNone("ambiguous", ambiguous);
        if (unsupported.size() > MAX_UNSUPPORTED) {
            assertNone("unsupported", unsupported);
        }
    }

    @Test
    public void builtAbilityIsSameAsRegex() {
        final List<String> different = new ArrayList<>();
        for (final String text : triggers) {
            final TriggerGrammar.Match match = TriggerGrammar.match(text);
            if (match != null) {
                final String diff = ObjectGraph.diff(viaRegex(text), viaGrammar(match));
                if (diff != null) {
                    different.add(text + "\n    " + MagicAbility.getAbility(text).name() + " vs " + names(match) + " " + diff);
                }
            }
        }
        assertNone("different", different);
    }

    /** Looks for ambiguity that no card shows yet, with a fixed seed to be repeatable. */
    @Test
    public void generatedTriggerHasOneParse() {
        final Random random = new Random(1);
        final Set<Production> unused = TriggerGrammar.getGrammar().getReachable("Trigger");
        final List<String> failures = new ArrayList<>();
        for (int i = 0; i < 30000; i++) {
            final String text = TriggerGrammar.getGrammar().generate("Trigger", random);
            final List<ParseTree> trees = TriggerGrammar.parse(text);
            if (trees.size() != 1) {
                failures.add(text + "\n    " + trees);
            } else {
                final Set<Production> used = new HashSet<>();
                trees.get(0).collectProductions(used);
                unused.removeAll(used);
            }
        }
        assertNone("not unique", failures);
        assertTrue("never generated: " + unused, unused.isEmpty());
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedTriggerIsSameAsRegex() throws Exception {
        final FutureTask<Void> task = new FutureTask<>(this::compareGeneratedTriggers, null);
        // a small stack, as it is slow to run out of a large one: see buildOrNull
        new Thread(null, task, "generated triggers", 256 * 1024).start();
        try {
            task.get();
        } catch (final ExecutionException ex) {
            throw new AssertionError(ex.getCause().getMessage(), ex.getCause());
        }
    }

    private void compareGeneratedTriggers() {
        final Random random = new Random(2);
        final Map<String, String> different = new TreeMap<>();
        int compared = 0;
        for (int i = 0; i < 8000; i++) {
            final String text = TriggerGrammar.getGrammar().generate("Trigger", random);
            final TriggerGrammar.Match match = TriggerGrammar.match(text);
            if (match == null || !regexCovers(text)) {
                continue;
            }
            compared++;
            final MagicAbility expected = MagicAbility.getAbility(text);
            final TriggerBuilder.Part part = match.getParts().get(0);
            // same builder with the same arguments, no need to build
            if (match.getParts().size() == 1 &&
                expected == part.getAbility() &&
                arguments(RuleMatch.of(expected.matched(text))).equals(arguments(part))) {
                continue;
            }
            final MagicAbilityList viaRegex = buildOrNull(() -> viaRegex(text));
            // the grammar may accept more than the regex
            if (viaRegex == null) {
                continue;
            }
            final String diff = ObjectGraph.diff(viaRegex, buildOrNull(() -> viaGrammar(match)));
            if (diff != null) {
                different.putIfAbsent(expected.name() + " vs " + names(match), text + "\n    " + expected.name() + " vs " + names(match) + " " + diff);
            }
        }
        assertTrue("compared only " + compared, compared > 1000);
        assertNone("different", new ArrayList<>(different.values()));
    }

    @Test
    public void wheneverIsSameAsWhen() {
        for (final String text : Arrays.asList(
            " SN enters the battlefield, draw a card.",
            " SN becomes the target of a spell or ability, sacrifice it."
        )) {
            assertNull(ObjectGraph.diff(viaRegex("When" + text), viaRegex("Whenever" + text)));
            assertNull(ObjectGraph.diff(
                viaGrammar(TriggerGrammar.match("When" + text)),
                viaGrammar(TriggerGrammar.match("Whenever" + text))
            ));
        }
    }

    /** Verbs can be combined freely, not only in the ways that have an ability of their own. */
    @Test
    public void verbsCombine() {
        final MagicAbilityList both = new MagicAbilityList();
        for (final String text : Arrays.asList("Whenever SN attacks, draw a card.", "Whenever SN dies, draw a card.")) {
            MagicAbility.getAbility(text).addAbility(both, text);
        }
        assertNull(ObjectGraph.diff(both, viaGrammar(TriggerGrammar.match("Whenever SN attacks or dies, draw a card."))));
    }

    /** The other tests mean nothing if the comparison cannot tell abilities apart. */
    @Test
    public void comparisonDetectsChanges() {
        final String text = "Whenever a creature you control attacks, you gain 1 life.";
        assertNull(ObjectGraph.diff(viaRegex(text), viaRegex(text)));
        for (final String other : Arrays.asList(
            "Whenever a creature you control attacks, you gain 2 life.",
            "Whenever a creature you control attacks, you lose 1 life.",
            "Whenever a creature an opponent controls attacks, you gain 1 life.",
            "Whenever a creature you control blocks, you gain 1 life."
        )) {
            assertNotNull(other, ObjectGraph.diff(viaRegex(text), viaRegex(other)));
        }
    }

    @Test
    public void parserReportsAmbiguity() {
        final Grammar grammar = new Grammar()
            .rule("List", "<Item>", "<List> or <List>")
            .rule("Item", "a")
            .validate();
        final EarleyParser parser = new EarleyParser(grammar, "List");
        assertEquals(0, parser.parse("a or").size());
        assertEquals(1, parser.parse("a or a").size());
        assertEquals(2, parser.parse("a or a or a").size());
    }

    private static String names(final TriggerGrammar.Match match) {
        final List<String> names = new ArrayList<>();
        for (final TriggerBuilder.Part part : match.getParts()) {
            names.add(part.getAbility().name());
        }
        return String.join(" and ", names);
    }

    private static boolean regexCovers(final String text) {
        return Arrays.stream(MagicAbility.values()).anyMatch(ability -> ability.matches(text));
    }

    private static Map<String, String> arguments(final RuleMatch match) {
        final Map<String, String> arguments = new TreeMap<>();
        for (final String name : Arrays.asList("effect", "wordrun", "wordrun2", "word1", "cond", "combat")) {
            try {
                final String argument = match.group(name);
                if (argument != null) {
                    arguments.put(name, argument.trim());
                }
            } catch (final IllegalArgumentException ex) {
                // the regex has no such group
            }
        }
        return arguments;
    }

    private static MagicAbilityList buildOrNull(final Supplier<MagicAbilityList> builder) {
        try {
            return builder.get();
        } catch (final RuntimeException | StackOverflowError ex) {
            // some unknown filters make MagicTargetFilterFactory recurse without end
            return null;
        }
    }

    private static MagicAbilityList viaRegex(final String text) {
        final MagicAbilityList list = new MagicAbilityList();
        MagicAbility.getAbility(text).addAbility(list, text);
        return list;
    }

    private static MagicAbilityList viaGrammar(final TriggerGrammar.Match match) {
        final MagicAbilityList list = new MagicAbilityList();
        match.addAbility(list);
        return list;
    }

    private static void assertNone(final String problem, final List<String> texts) {
        assertTrue(
            texts.size() + " " + problem + ":\n  " + String.join("\n  ", texts.subList(0, Math.min(60, texts.size()))),
            texts.isEmpty()
        );
    }
}
