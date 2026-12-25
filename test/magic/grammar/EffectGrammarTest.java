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
            for (final String part : EffectBuilder.getParts(text)) {
                final List<ParseTree> trees = EffectBuilder.parse(part);
                // a modal effect is covered if all of its modes are
                final boolean isCovered = Arrays.stream(part.split("(?i) ?\\([1-4]\\) | ?if you win, | ?if you (win|lose) the flip, ")).allMatch(mode -> {
                    final MagicSourceEvent viaRegex = buildOrNull(() -> MagicRuleEventAction.create(mode));
                    return mode.matches("(?i).*(choose one \u2014|clash with an opponent\\.|flip a coin\\.)") || viaRegex != null && covered.contains(viaRegex.getRule());
                });
                if (trees.size() > 1 || isCovered && trees.isEmpty()) {
                    problems.add(part + "\n    " + trees);
                }
            }
            single += EffectBuilder.build(text) == null ? 0 : 1;
        }
        assertNone("not unique", problems);
        assertTrue("covers only " + single, single > 4100);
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
            // a generated token is hardly ever one that the game has
            missing.remove(MagicRuleEventAction.CreateTokens);
            final Set<MagicRuleEventAction> wrappers = labels("<WholeEffect>");
            int compared = 0;
            final Grammar grammar = AbilityGrammar.getGrammar();
            final List<String> generated = new ArrayList<>();
            for (int i = 0; i < 12000; i++) {
                generated.add(grammar.generate("EffectSentence", random, 5));
            }
            for (final Production production : grammar.getReachable("EffectSentence")) {
                for (int i = 0; i < 5; i++) {
                    generated.add(grammar.generateWith(production, "EffectSentence", random, 4));
                }
            }
            for (final String sentence : generated) {
                final String text = MagicRuleEventAction.renameThisThat(sentence
                    .replace("\u2014(1)", " \u2014 (1)")
                    // the regex for choices ignores case, but the names of the arguments in it are only found in capitals
                    .replaceAll("\\bsn\\b", "SN").replaceAll("\\brn\\b", "RN").replaceAll("\\bpn\\b", "PN"));
                final MagicSourceEvent viaRegex = buildOrNull(() -> MagicRuleEventAction.create(text));
                // the grammar may accept more than the regex
                if (viaRegex == null || isMisreadByRegex(text)) {
                    continue;
                }
                compared++;
                missing.remove(viaRegex.getRule());
                wrappers.remove(regexRule(text));
                final MagicSourceEvent viaGrammar = buildOrNull(() -> EffectBuilder.build(text));
                final String diff = ObjectGraph.diff(viaRegex, viaGrammar);
                if (diff != null) {
                    different.putIfAbsent(regexRule(text) + diff.replaceFirst(":.*", ""), text + "\n    " + regexRule(text) + " " + diff);
                }
            }
            assertNone("different", new ArrayList<>(different.values()));
            assertTrue("compared only " + compared, compared > 1500);
            assertEquals(EnumSet.noneOf(MagicRuleEventAction.class), missing);
            assertEquals(EnumSet.noneOf(MagicRuleEventAction.class), wrappers);
        });
    }

    /** Creates every token of the game in all the ways that the regex knows. */
    @Test
    public void everyTokenIsSameAsRegex() {
        final List<String> different = new ArrayList<>();
        int compared = 0;
        final Set<String> tokens = GrammarTesting.loadTokens();
        // only created by Groovy code, rules text would have its ability in quotes
        assertTrue(tokens.remove("1/1 red Goblin creature token with Creatures you control attack each combat if able"));
        for (final String name : tokens) {
            final String article = name.matches("(?i)([aeiou]|8|11/|18/).*") ? "an " : "a ";
            final String several = name.replaceFirst("\\btoken\\b", "tokens");
            for (final String effect : Arrays.asList(
                "create " + article + name + ".",
                "target opponent creates " + article + name + " that's tapped.",
                "RN creates two " + several + ".",
                "create " + article + name + " for each creature you control.",
                "create X " + several + ", where X is your life total.",
                "create " + article + name + " that's tapped and attacking. Exile that token at end of combat.",
                "create two " + several + ". Exile them at the beginning of the next end step."
            )) {
                final MagicSourceEvent viaRegex = buildOrNull(() -> MagicRuleEventAction.create(effect));
                if (viaRegex != null) {
                    compared++;
                    final String diff = ObjectGraph.diff(viaRegex, buildOrNull(() -> EffectBuilder.build(effect)));
                    if (diff != null) {
                        different.add(effect + "\n    " + diff);
                    }
                }
            }
        }
        assertNone("different", different);
        assertTrue("compared only " + compared, compared > 1500);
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
        final Set<MagicRuleEventAction> actions = labels("<Effect>");
        actions.addAll(labels("<Modal>"));
        return actions;
    }

    private static Set<MagicRuleEventAction> labels(final String symbol) {
        final Set<MagicRuleEventAction> labels = EnumSet.noneOf(MagicRuleEventAction.class);
        for (final Production production : AbilityGrammar.getGrammar().getProductions(symbol)) {
            if (production.getLabel() != null) {
                labels.add((MagicRuleEventAction)production.getLabel());
            }
        }
        return labels;
    }

    /** For the regex everything after "still" is part of what it still is, no card has such a text. */
    private static boolean isMisreadByRegex(final String text) {
        return text.matches("(?i).* still [^.]* unless you .*");
    }

    /** null if the game does not have the effect */
    private static MagicRuleEventAction regexRule(final String text) {
        return Arrays.stream(MagicRuleEventAction.values()).filter(action -> action.matches(text)).findFirst().orElse(null);
    }
}
