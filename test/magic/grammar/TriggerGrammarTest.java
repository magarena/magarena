package magic.grammar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.model.MagicAbility;
import magic.model.MagicAbilityList;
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
            } else if (trees.isEmpty()) {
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
                    different.add(text + "\n    " + MagicAbility.getAbility(text).name() + " vs " + match.getAbility().name() + " " + diff);
                }
            }
        }
        assertNone("different", different);
    }

    /** Looks for ambiguity that no card shows yet, with a fixed seed to be repeatable. */
    @Test
    public void generatedTriggerHasOneParse() {
        final Random random = new Random(1);
        final Map<String, String> failures = new TreeMap<>();
        final List<Production> rules = TriggerGrammar.getGrammar().getProductions("<Trigger>");
        for (final Production rule : rules) {
            for (int i = 0; i < 300; i++) {
                final String text = TriggerGrammar.getGrammar().generate(rule, random, 8);
                final List<ParseTree> trees = TriggerGrammar.parse(text);
                if (trees.size() != 1) {
                    failures.putIfAbsent(rule.toString(), text + "\n    " + trees);
                }
            }
        }
        assertNone("not unique", new ArrayList<>(failures.values()));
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
