package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static magic.grammar.GrammarTesting.buildOrNull;
import static magic.grammar.GrammarTesting.regexRule;
import static magic.grammar.GrammarTesting.viaGrammar;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardProperty;
import magic.model.MagicAbility;
import magic.model.MagicCardDefinition;
import magic.model.event.MagicCostEvent;
import magic.model.event.MagicMatchedCostEvent;

public class KeywordGrammarTest {

    /** every distinct keyword and list of keywords in the card scripts */
    private static final Set<String> texts = new TreeSet<>();

    @BeforeClass
    public static void loadAbilities() {
        final Set<MagicAbility> keywords = GrammarTesting.labels(AbilityGrammar.getGrammar(), "Keywords");
        for (final String text : GrammarTesting.loadAbilities()) {
            final MagicAbility rule = regexRule(text);
            // only lists have no rule of their own
            if (rule == null || keywords.contains(rule)) {
                texts.add(text);
            }
        }
        assertTrue("only " + texts.size(), texts.size() > 800);
    }

    @Test
    public void everyKeywordHasOneParse() {
        final List<String> failures = new ArrayList<>();
        for (final String text : texts) {
            final List<ParseTree> trees = AbilityGrammar.parse(text);
            if (trees.size() != 1) {
                failures.add(text + "\n    " + trees);
            }
        }
        assertNone("not unique", failures);
    }

    /** A keyword is only added to MagicAbility, unless it has unusual arguments. */
    @Test
    public void everyKeywordOfAbilityIsKnown() {
        final Set<MagicAbility> known = GrammarTesting.labels(AbilityGrammar.getGrammar(), "Keywords");
        final Set<MagicAbility> missing = EnumSet.noneOf(MagicAbility.class);
        for (final MagicAbility ability : MagicAbility.values()) {
            final String firstWords = ability.getName().replaceAll("[ -]", "").toLowerCase(Locale.ENGLISH);
            if (firstWords.startsWith(ability.name().toLowerCase(Locale.ENGLISH)) && !known.contains(ability)) {
                missing.add(ability);
            }
        }
        // the only one that is a sentence
        assertEquals(EnumSet.of(MagicAbility.WheneverYouCycleOrDiscard), missing);
        assertTrue(known.containsAll(EnumSet.of(MagicAbility.Riot, MagicAbility.Afterlife, MagicAbility.Spectacle)));
    }

    @Test
    public void builtKeywordIsSameAsRegex() {
        final List<String> different = new ArrayList<>();
        for (final String text : texts) {
            final String diff = AbilityGrammar.match(text) == null ? "unsupported" : ObjectGraph.diffCard(viaRegex(text), viaGrammar(text));
            if (diff != null) {
                different.add(text + "\n    " + diff);
            }
        }
        assertNone("different", different);
    }

    @Test
    public void generatedKeywordHasOneParse() {
        GrammarTesting.assertGeneratedHaveOneParse("Keywords");
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedKeywordIsSameAsRegex() {
        final Random random = new Random(2);
        final Map<String, String> different = new TreeMap<>();
        final Set<MagicAbility> compared = EnumSet.noneOf(MagicAbility.class);
        for (int i = 0; i < 6000; i++) {
            final String text = AbilityGrammar.getGrammar().generate("Keywords", random, 5);
            // first read as a single keyword, which fails but leaves its marker behind, no card has such text
            if (text.matches("protection from [^,]*,.*")) {
                continue;
            }
            final MagicCardDefinition viaRegex = buildOrNull(() -> viaRegex(text));
            // the grammar may accept more than the regex
            if (viaRegex == null || GrammarTesting.hasMisreadName(text)) {
                continue;
            }
            keywords(text).forEach(keyword -> compared.add((MagicAbility)keyword.getLabel()));
            final MagicCardDefinition viaGrammar = buildOrNull(() -> viaGrammar(text));
            final String diff = viaGrammar == null ? "unsupported" : ObjectGraph.diffCard(viaRegex, viaGrammar);
            if (diff != null) {
                different.putIfAbsent(diff.replaceAll("[0-9]+", "#"), text + "\n    " + diff);
            }
        }
        assertNone("different", new ArrayList<>(different.values()));
        final Set<MagicAbility> missing = GrammarTesting.labels(AbilityGrammar.getGrammar(), "Keywords");
        missing.removeAll(compared);
        assertEquals(EnumSet.noneOf(MagicAbility.class), missing);
    }

    /** The abilities are given the text of their costs, which must mean the same to both parsers. */
    @Test
    public void costIsSameAsRegex() {
        final List<String> different = new ArrayList<>();
        int compared = 0;
        for (final String text : texts) {
            for (final ParseTree keyword : keywords(text)) {
                final List<MagicMatchedCostEvent> costs = costs(keyword.child("cost"));
                if (costs.isEmpty()) {
                    continue;
                }
                compared++;
                final String diff = ObjectGraph.diff(RulesText.REGEX.costs(keyword.capture("cost")), costs);
                if (diff != null) {
                    different.add(text + "\n    " + diff);
                }
            }
        }
        assertNone("different", different);
        assertTrue("compared only " + compared, compared > 15);
    }

    /** The other tests mean nothing if the comparison cannot tell keywords apart. */
    @Test
    public void comparisonDetectsChanges() {
        final String text = "Morph\u2014Discard a Zombie card.";
        assertNull(ObjectGraph.diffCard(viaRegex(text), viaRegex(text)));
        for (final String other : Arrays.asList(
            "Morph\u2014Discard a card.", "Morph\u2014Discard a Goblin card.", "Morph {2}", "Cycling\u2014Discard a Zombie card."
        )) {
            assertNotNull(other, ObjectGraph.diffCard(viaRegex(text), viaRegex(other)));
        }
        assertNotNull(ObjectGraph.diffCard(viaRegex("Flying, bushido 1"), viaRegex("Flying, bushido 2")));
        assertNotNull(ObjectGraph.diffCard(viaRegex("Flying, haste"), viaRegex("Flying")));
    }

    private static List<ParseTree> keywords(final String text) {
        return KeywordBuilder.inOrder(AbilityGrammar.match(text).child("ability"));
    }

    private static List<MagicMatchedCostEvent> costs(final ParseTree cost) {
        final List<MagicMatchedCostEvent> costs = new ArrayList<>();
        // an amount of mana by itself is not a cost in the grammar
        if (cost != null && (cost.getLabel() != null || cost.child("last") != null)) {
            final List<ParseTree> trees = cost.getLabel() instanceof MagicCostEvent ? Collections.singletonList(cost) : CostBuilder.inOrder(cost);
            trees.forEach(tree -> costs.add(CostBuilder.build(tree)));
        }
        return costs;
    }

    /** as the game does it, which tries to read the text as a list if it has no meaning by itself */
    private static MagicCardDefinition viaRegex(final String text) {
        return GrammarTesting.with(RulesText.REGEX, () -> {
            final MagicCardDefinition card = new MagicCardDefinition();
            CardProperty.LOAD_ABILITY.setProperty(card, text);
            return card;
        });
    }
}
