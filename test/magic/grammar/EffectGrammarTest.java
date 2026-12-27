package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static magic.grammar.GrammarTesting.buildOrNull;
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
import java.util.stream.Collectors;
import java.util.TreeSet;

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
        effects.removeIf(text -> buildOrNull(() -> RulesText.REGEX.effect(text)) == null);
        assertTrue("found only " + effects.size() + " effects", effects.size() > 4000);
    }

    @Test
    public void everyActionIsInGrammar() {
        final Set<MagicRuleEventAction> missing = EnumSet.allOf(MagicRuleEventAction.class);
        missing.removeAll(actions());
        missing.removeAll(labels("<WholeEffect>"));
        missing.removeAll(labels("<UnlessPaid>"));
        assertEquals(EnumSet.noneOf(MagicRuleEventAction.class), missing);
    }

    @Test
    public void everyEffectHasOneParse() {
        final List<String> problems = new ArrayList<>();
        for (final String text : effects) {
            final List<List<ParseTree>> parts = new ArrayList<>();
            parts.add(EffectBuilder.parse(text));
            parts.get(0).forEach(effect -> parts.addAll(EffectBuilder.parseRiders(effect)));
            for (final List<ParseTree> trees : parts) {
                if (trees.size() != 1) {
                    problems.add(text + "\n    " + trees);
                }
            }
        }
        assertNone("not unique", problems);
    }

    @Test
    public void builtEffectIsSameAsRegex() {
        final List<String> different = new ArrayList<>();
        for (final String text : effects) {
            final String diff = ObjectGraph.diff(RulesText.REGEX.effect(text), EffectBuilder.build(text));
            if (diff != null) {
                different.add(text + "\n    " + regexRule(text) + " " + diff);
            }
        }
        assertNone("different", different);
    }

    @Test
    public void generatedEffectHasOneParse() {
        GrammarTesting.assertGeneratedHaveOneParse(
            AbilityGrammar.getGrammar(), EffectGrammar.WITH_RIDERS, EffectBuilder::parse, text -> {}
        );
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedEffectIsSameAsRegex() {
        final Random random = new Random(2);
        final Map<String, String> different = new TreeMap<>();
        final Set<MagicRuleEventAction> missing = actions();
        // a generated token is hardly ever one that the game has
        missing.remove(MagicRuleEventAction.CreateTokens);
        final Set<MagicRuleEventAction> wrappers = labels("<WholeEffect>");
        wrappers.addAll(labels("<UnlessPaid>"));
        int compared = 0;
        final Grammar grammar = AbilityGrammar.getGrammar();
        final List<String> generated = new ArrayList<>();
        for (int i = 0; i < 12000; i++) {
            generated.add(grammar.generate("EffectSentence", random, 5));
        }
        for (int i = 0; i < 4000; i++) {
            generated.add(grammar.generate(EffectGrammar.CONTINUED, random, 5) + "~draw a card.");
        }
        for (final Production production : grammar.getReachable("EffectSentence")) {
            for (int i = 0; i < 5; i++) {
                generated.add(grammar.generateWith(production, "EffectSentence", random, 4));
            }
        }
        for (final String sentence : generated) {
            final String text = GrammarTesting.rename(sentence
                .replace("\u2014(1)", " \u2014 (1)")
                // the regex for choices ignores case, but the names of the arguments in it are only found in capitals
                .replaceAll("\\bsn\\b", "SN").replaceAll("\\brn\\b", "RN").replaceAll("\\bpn\\b", "PN"));
            final MagicSourceEvent viaRegex = buildOrNull(() -> RulesText.REGEX.effect(text));
            // the grammar may accept more than the regex
            if (viaRegex == null || isMisreadByRegex(text) || GrammarTesting.hasMisreadName(text) || GrammarTesting.isUnclear(EffectBuilder.parse(text))) {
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
    }

    @Test
    public void commaNeedsMoreAfterIt() {
        assertNotNull(EffectBuilder.build("Draw a card,~then discard a card."));
        assertNull(EffectBuilder.build("Draw a card,"));
        assertNull(buildOrNull(() -> EffectBuilder.build("Draw a card,~then discard a card,")));
    }

    /**
     * The regex takes "reveal that card" as part of the name, so this compares with a wording that it can read.
     * Only the text that is shown differs, which is compared last.
     */
    @Test
    public void revealThatCardIsSameAsRevealIt() {
        for (final String card : Arrays.asList("a creature card", "a card named Forest")) {
            final String text = "Search your library for " + card + ", reveal it, then shuffle your library and put that card on top of it.";
            final MagicSourceEvent viaRegex = RulesText.REGEX.effect(text);
            final String diff = ObjectGraph.diff(viaRegex, EffectBuilder.build(text.replace("reveal it", "reveal that card")));
            assertTrue(diff, diff.startsWith(".text: "));
            final String hidden = ObjectGraph.diff(viaRegex, EffectBuilder.build(text.replace(", reveal it", "")));
            assertTrue(hidden, hidden.startsWith(".parsed.action"));
        }
    }

    /** No card has these yet, and the samples for generated text have only few quotes. */
    @Test
    public void quotedAbilityIsSameAsRegex() {
        for (final String text : Arrays.asList(
            "You get an emblem with \"Other creatures you control get +1/+1.\"",
            "Target creature gains \"Whenever SN attacks, draw a card.\" until end of turn.",
            "Creatures you control gain \"{T}: Draw a card.\" and flying until end of turn.",
            "You get an emblem with \"At the beginning of your upkeep, draw a card.\" and \"Creatures you control have haste.\""
        )) {
            final MagicSourceEvent viaRegex = RulesText.REGEX.effect(text);
            assertNull(text, ObjectGraph.diff(viaRegex, EffectBuilder.build(text)));
        }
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
                final MagicSourceEvent viaRegex = buildOrNull(() -> RulesText.REGEX.effect(effect));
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

    /** Whatever a token can be, a permanent can become. */
    @Test
    public void everyTokenCanBeBecome() {
        final List<String> different = new ArrayList<>();
        final Set<String> looks = GrammarTesting.loadTokens().stream()
            // the game cannot give changeling to a permanent
            .filter(name -> !name.matches(".* with (Creatures you control .*|changeling)"))
            .map(name -> name.replaceFirst(" named .*", "").replaceFirst(" token\\b", ""))
            .collect(Collectors.toCollection(TreeSet::new));
        looks.addAll(Arrays.asList(
            "legendary Angel creature", "3/3 colorless Golem artifact creature", "white, blue, and black Zombie enchantment"
        ));
        for (final String look : looks) {
            final String effect = "SN becomes " + (look.matches("(?i)([aeiou]|8|11/|18/).*") ? "an " : "a ") + look + " until end of turn.";
            final String diff = ObjectGraph.diff(RulesText.REGEX.effect(effect), EffectBuilder.build(effect));
            if (diff != null) {
                different.add(effect + "\n    " + diff);
            }
        }
        for (final String effect : Arrays.asList(
            "SN becomes colorless until end of turn.", "Target creature becomes white, blue, and black until end of turn.",
            "Lands you control become 2/2 green Elemental creatures until end of turn. They're still lands."
        )) {
            final String diff = ObjectGraph.diff(RulesText.REGEX.effect(effect), EffectBuilder.build(effect));
            if (diff != null) {
                different.add(effect + "\n    " + diff);
            }
        }
        assertNone("different", different);
        assertTrue("only " + looks.size(), looks.size() > 200);
        // the same for something that is put onto the battlefield
        for (final String is : Arrays.asList(
            "That creature is a black Zombie in addition to its other colors and types.",
            "It is black and is a Nightmare in addition to its other creature types.",
            "That creature is a Nightmare in addition to its other types.",
            "It's an artifact in addition to its other types. It gains haste.",
            "It is white, blue, and black and is a Spirit Warrior enchantment in addition to its other types."
        )) {
            final String effect = "Return target creature card from your graveyard to the battlefield. " + is;
            final MagicSourceEvent viaGrammar = EffectBuilder.build(effect);
            final String diff = ObjectGraph.diff(RulesText.REGEX.effect(effect), viaGrammar);
            if (diff != null) {
                different.add(effect + "\n    " + diff);
            }
            assertNotNull(effect, ObjectGraph.diff(viaGrammar, EffectBuilder.build(effect.replaceFirst("Zombie|Nightmare|artifact|Spirit", "land"))));
        }
        assertNone("different", different);
        // colorless is a change, unlike no color at all
        assertNotNull(ObjectGraph.diff(
            EffectBuilder.build("SN becomes a 3/3 colorless Golem creature."), EffectBuilder.build("SN becomes a 3/3 Golem creature.")
        ));
    }

    /** The other tests mean nothing if the comparison cannot tell effects apart. */
    @Test
    public void comparisonDetectsChanges() {
        final String text = "SN deals 2 damage to target creature.";
        assertNull(ObjectGraph.diff(RulesText.REGEX.effect(text), EffectBuilder.build(text)));
        for (final String other : Arrays.asList(
            "SN deals 3 damage to target creature.",
            "RN deals 2 damage to target creature.",
            "SN deals 2 damage to target creature or player.",
            "SN deals 2 damage to each creature.",
            "Destroy target creature."
        )) {
            assertNotNull(other, ObjectGraph.diff(RulesText.REGEX.effect(text), EffectBuilder.build(other)));
            assertNotNull(other, ObjectGraph.diff(RulesText.REGEX.effect(text), RulesText.REGEX.effect(other)));
        }
        assertNotNull(ObjectGraph.diff(
            RulesText.REGEX.effect("Destroy all creatures. They can't be regenerated."), EffectBuilder.build("Destroy all creatures.")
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

    /**
     * For the regex everything after "still" is part of what it still is, and "reveal that card"
     * is part of the name of the card to search for. No card has such a text.
     */
    private static boolean isMisreadByRegex(final String text) {
        return text.matches("(?i).* still [^.]* unless you .*|.* named [^.]*, reveal that card, then shuffle .*");
    }

    /** null if the game does not have the effect */
    private static MagicRuleEventAction regexRule(final String text) {
        return Arrays.stream(MagicRuleEventAction.values()).filter(action -> action.matches(text)).findFirst().orElse(null);
    }
}
