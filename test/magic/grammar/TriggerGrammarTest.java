package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static magic.grammar.GrammarTesting.buildOrNull;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.model.MagicAbility;
import magic.model.MagicAbilityList;
import magic.model.RuleMatch;

public class TriggerGrammarTest {

    // Lower this when the grammar covers more, never raise it.
    private static final int MAX_UNSUPPORTED = 0;

    private static Set<String> triggers;

    @BeforeClass
    public static void loadTriggers() {
        triggers = GrammarTesting.loadAbilities();
        triggers.removeIf(text -> !GrammarTesting.isTrigger(text));
        assertTrue("found only " + triggers.size() + " triggers", triggers.size() > 2800);
    }

    @Test
    public void everyTriggerHasOneParse() {
        final List<String> ambiguous = new ArrayList<>();
        final List<String> unsupported = new ArrayList<>();
        for (final String text : triggers) {
            final List<ParseTree> trees = AbilityGrammar.parse(text);
            if (trees.size() > 1) {
                ambiguous.add(text + "\n    " + trees.get(0) + "\n    " + trees.get(1));
            } else if (trees.isEmpty() || parts(text).isEmpty()) {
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
            final List<TriggerBuilder.Part> parts = parts(text);
            if (!parts.isEmpty()) {
                final String diff = ObjectGraph.diff(viaRegex(text), viaGrammar(text));
                if (diff != null) {
                    different.add(text + "\n    " + MagicAbility.getAbility(text).name() + " vs " + names(parts) + " " + diff);
                }
            }
        }
        assertNone("different", different);
    }

    @Test
    public void generatedTriggerHasOneParse() {
        GrammarTesting.assertGeneratedHaveOneParse("Trigger");
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedTriggerIsSameAsRegex() {
        compareGeneratedTriggers();
    }

    private void compareGeneratedTriggers() {
        final Random random = new Random(2);
        final Map<String, String> different = new TreeMap<>();
        int compared = 0;
        for (int i = 0; i < 8000; i++) {
            final String text = GrammarTesting.rename(AbilityGrammar.getGrammar().generate("Trigger", random));
            if (GrammarTesting.isUnclear(AbilityGrammar.parseUnresolved(text))) {
                continue;
            }
            final List<TriggerBuilder.Part> parts = parts(text);
            if (parts.isEmpty() || !regexCovers(text)) {
                continue;
            }
            compared++;
            final MagicAbility expected = MagicAbility.getAbility(text);
            final TriggerBuilder.Part part = parts.get(0);
            // same builder with the same arguments, no need to build
            if (parts.size() == 1 &&
                expected == part.getAbility() &&
                arguments(RuleMatch.of(expected.matched(text))).equals(arguments(part))) {
                continue;
            }
            final MagicAbilityList viaRegex = buildOrNull(() -> viaRegex(text));
            // the grammar may accept more than the regex
            if (viaRegex == null) {
                continue;
            }
            final String diff = ObjectGraph.diff(viaRegex, buildOrNull(() -> viaGrammar(text)));
            if (diff != null) {
                different.putIfAbsent(expected.name() + " vs " + names(parts), text + "\n    " + expected.name() + " vs " + names(parts) + " " + diff);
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
                viaGrammar("When" + text),
                viaGrammar("Whenever" + text)
            ));
        }
    }

    /** They are not effects by themselves, so other events cannot have them. */
    @Test
    public void effectsOfAnAbilityAreSameAsRegex() {
        final Map<MagicAbility, String> events = new EnumMap<>(MagicAbility.class);
        events.put(MagicAbility.LeavesReturnExile, "When SN leaves the battlefield, ");
        events.put(MagicAbility.RecoverGraveyard, "When SN is put into a graveyard from anywhere, ");
        events.put(MagicAbility.GraveyardToLibrary, "When SN is put into a graveyard from anywhere, ");
        events.put(MagicAbility.Kinship, "At the beginning of your upkeep, ");

        final EarleyParser parser = new EarleyParser(AbilityGrammar.getGrammar(), TriggerGrammar.ABILITY_EFFECT);
        final Random random = new Random(4);
        final Set<MagicAbility> compared = EnumSet.noneOf(MagicAbility.class);
        for (int i = 0; i < 200; i++) {
            final String effect = AbilityGrammar.getGrammar().generate(TriggerGrammar.ABILITY_EFFECT, random, 2);
            final MagicAbility ability = (MagicAbility)parser.parse(effect).get(0).getLabel();
            final String text = GrammarTesting.rename(events.get(ability) + effect);
            assertEquals(text, ability, MagicAbility.getAbility(text));
            assertEquals(text, ability, parts(text).get(0).getAbility());
            final MagicAbilityList viaRegex = buildOrNull(() -> viaRegex(text));
            // the grammar may accept more than the regex
            if (viaRegex != null) {
                assertNull(text, ObjectGraph.diff(viaRegex, viaGrammar(text)));
                compared.add(ability);
            }

            final String other = "When SN dies, " + effect;
            assertEquals(other, Collections.emptyList(), parts(other));
        }
        assertEquals(events.keySet(), compared);
    }

    /** Verbs can be combined freely, not only in the ways that have an ability of their own. */
    @Test
    public void verbsCombine() {
        final MagicAbilityList both = new MagicAbilityList();
        for (final String text : Arrays.asList("Whenever SN attacks, draw a card.", "Whenever SN dies, draw a card.")) {
            MagicAbility.getAbility(text).addAbility(both, text);
        }
        assertNull(ObjectGraph.diff(both, viaGrammar("Whenever SN attacks or dies, draw a card.")));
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

    /** Rules with the same name would become one rule without notice. */
    @Test(expected = IllegalArgumentException.class)
    public void partsCannotShareRuleName() {
        new Grammar().include(g -> g.rule("Item", "a")).include(g -> g.rule("Item", "b"));
    }

    private static String names(final List<TriggerBuilder.Part> parts) {
        final List<String> names = new ArrayList<>();
        for (final TriggerBuilder.Part part : parts) {
            names.add(part.getAbility().name());
        }
        return String.join(" and ", names);
    }

    private static boolean regexCovers(final String text) {
        return Arrays.stream(MagicAbility.values()).anyMatch(ability -> ability.matches(text));
    }

    private static Map<String, String> arguments(final RuleMatch match) {
        final Map<String, String> arguments = new TreeMap<>();
        for (final String name : Arrays.asList("effect", "wordrun", "wordrun2", "word1", "cond", "combat", "chapters")) {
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

    private static MagicAbilityList viaRegex(final String text) {
        final MagicAbilityList list = new MagicAbilityList();
        MagicAbility.getAbility(text).addAbility(list, text);
        return list;
    }

    /** what the trigger consists of, empty if the grammar does not cover it */
    private static List<TriggerBuilder.Part> parts(final String text) {
        final ParseTree tree = AbilityGrammar.match(text);
        return tree == null ? Collections.emptyList() : TriggerBuilder.parts(tree.child("ability"));
    }

    private static MagicAbilityList viaGrammar(final String text) {
        final MagicAbilityList list = new MagicAbilityList();
        assertTrue(text, AbilityGrammar.addAbility(list, text));
        return list;
    }
}
