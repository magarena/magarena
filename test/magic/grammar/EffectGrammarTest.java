package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static magic.grammar.GrammarTesting.buildOrNull;
import static magic.grammar.GrammarTesting.inSmallStack;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.model.event.MagicRuleEventAction;
import magic.model.event.MagicSourceEvent;

public class EffectGrammarTest {

    private static Set<String> effects;

    @BeforeClass
    public static void loadEffects() {
        effects = GrammarTesting.loadEffects();
        // the ability that has the effect may need to change it first, or it is done by Groovy code
        effects.removeIf(text -> buildOrNull(() -> MagicRuleEventAction.create(text)) == null);
        assertTrue("found only " + effects.size() + " effects", effects.size() > 4000);
    }

    /** An effect that the regex reads as one of the actions in the grammar must be covered by it. */
    @Test
    public void everyEffectOfCoveredActionHasOneParse() {
        final Set<MagicRuleEventAction> covered = actions();
        final List<String> problems = new ArrayList<>();
        int single = 0;
        for (final String text : effects) {
            final List<ParseTree> trees = EffectBuilder.parse(text);
            // the grammar has no riders and conditions yet
            final boolean isPlain = !text.contains("~") && !text.toLowerCase(Locale.ENGLISH).startsWith("if ");
            final boolean isCovered = isPlain && covered.contains(regexRule(text));
            if (trees.size() > 1 || isCovered && trees.isEmpty()) {
                problems.add(regexRule(text) + " " + text + "\n    " + trees);
            }
            single += trees.size();
        }
        assertNone("not unique", problems);
        assertTrue("covers only " + single, single > 600);
    }

    /** Looks at all effects, so includes those that the regex reads as another action. */
    @Test
    public void builtEffectIsSameAsRegex() {
        final List<String> different = new ArrayList<>();
        for (final String text : effects) {
            final MagicSourceEvent viaGrammar = EffectBuilder.build(text);
            if (viaGrammar != null) {
                final String diff = ObjectGraph.diff(MagicRuleEventAction.create(text), viaGrammar);
                if (diff != null) {
                    different.add(text + "\n    " + regexRule(text) + " " + diff);
                }
            }
        }
        assertNone("different", different);
    }

    @Test
    public void generatedEffectHasOneParse() {
        GrammarTesting.assertGeneratedHaveOneParse(
            AbilityGrammar.getGrammar(), "EffectSentence", EffectBuilder::parse, text -> {}
        );
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedEffectIsSameAsRegex() {
        inSmallStack(() -> {
            final Random random = new Random(2);
            final Map<String, String> different = new TreeMap<>();
            final Set<MagicRuleEventAction> missing = actions();
            int compared = 0;
            for (int i = 0; i < 6000; i++) {
                final String text = MagicRuleEventAction.renameThisThat(AbilityGrammar.getGrammar().generate("EffectSentence", random, 5)
                    // the regex for choices ignores case, but the names of the arguments in it are only found in capitals
                    .replaceAll("\\bsn\\b", "SN").replaceAll("\\brn\\b", "RN").replaceAll("\\bpn\\b", "PN"));
                final MagicSourceEvent viaRegex = buildOrNull(() -> MagicRuleEventAction.create(text));
                // the grammar may accept more than the regex
                if (viaRegex == null) {
                    continue;
                }
                compared++;
                missing.remove(regexRule(text));
                final MagicSourceEvent viaGrammar = buildOrNull(() -> EffectBuilder.build(text));
                final String diff = ObjectGraph.diff(viaRegex, viaGrammar);
                if (diff != null) {
                    different.putIfAbsent(regexRule(text) + diff.replaceFirst(":.*", ""), text + "\n    " + regexRule(text) + " " + diff);
                }
            }
            assertNone("different", new ArrayList<>(different.values()));
            assertTrue("compared only " + compared, compared > 1500);
            assertEquals(EnumSet.noneOf(MagicRuleEventAction.class), missing);
        });
    }

    /** The other tests mean nothing if the comparison cannot tell effects apart. */
    @Test
    public void comparisonDetectsChanges() {
        final String text = "SN deals 2 damage to target creature.";
        assertNull(ObjectGraph.diff(MagicRuleEventAction.create(text), EffectBuilder.build(text)));
        for (final String other : Arrays.asList(
            "SN deals 3 damage to target creature.",
            "RN deals 2 damage to target creature.",
            "SN deals 2 damage to target creature or player.",
            "SN deals 2 damage to each creature.",
            "Destroy target creature."
        )) {
            assertNotNull(other, ObjectGraph.diff(MagicRuleEventAction.create(text), EffectBuilder.build(other)));
            assertNotNull(other, ObjectGraph.diff(MagicRuleEventAction.create(text), MagicRuleEventAction.create(other)));
        }
        assertNotNull(ObjectGraph.diff(
            MagicRuleEventAction.create("Destroy all creatures. They can't be regenerated."), EffectBuilder.build("Destroy all creatures.")
        ));
    }

    private static Set<MagicRuleEventAction> actions() {
        final Set<MagicRuleEventAction> actions = EnumSet.noneOf(MagicRuleEventAction.class);
        for (final Production production : AbilityGrammar.getGrammar().getProductions("<Effect>")) {
            actions.add((MagicRuleEventAction)production.getLabel());
        }
        return actions;
    }

    /** null if the game does not have the effect */
    private static MagicRuleEventAction regexRule(final String text) {
        return Arrays.stream(MagicRuleEventAction.values()).filter(action -> action.matches(text)).findFirst().orElse(null);
    }
}
