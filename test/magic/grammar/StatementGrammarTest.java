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
import java.util.EnumSet;
import java.util.List;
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

public class StatementGrammarTest {

    /** every distinct ability in the card scripts that is a fixed sentence */
    private static final Set<String> texts = new TreeSet<>();

    @BeforeClass
    public static void loadAbilities() {
        final Set<MagicAbility> statements = GrammarTesting.labels(AbilityGrammar.getGrammar(), "Statement");
        for (final String text : GrammarTesting.loadAbilities()) {
            final MagicAbility rule = regexRule(text);
            if (statements.contains(rule)) {
                texts.add(text);
            }
        }
        assertTrue("only " + texts.size(), texts.size() > 100);
    }

    @Test
    public void everyAbilityHasOneParse() {
        final List<String> failures = new ArrayList<>();
        for (final String text : texts) {
            final List<ParseTree> trees = AbilityGrammar.parse(text);
            if (trees.size() != 1) {
                failures.add(text + "\n    " + trees);
            }
        }
        assertNone("not unique", failures);
    }

    @Test
    public void builtAbilityIsSameAsRegex() {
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
    public void generatedAbilityHasOneParse() {
        GrammarTesting.assertGeneratedHaveOneParse("Statement");
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedAbilityIsSameAsRegex() {
        final Random random = new Random(2);
        final Map<String, String> different = new TreeMap<>();
        final Set<MagicAbility> compared = EnumSet.noneOf(MagicAbility.class);
        for (int i = 0; i < 4000; i++) {
            // some of the regex need the final period
            final String text = GrammarTesting.rename(AbilityGrammar.getGrammar().generate("Statement", random, 5))
                .replaceFirst("(?i)^sn can't be countered", "this spell can't be countered") + (i % 2 == 0 ? "" : ".");
            final MagicCardDefinition viaRegex = buildOrNull(() -> viaRegex(text));
            // the grammar may accept more than the regex
            if (viaRegex == null || GrammarTesting.hasMisreadName(text)) {
                continue;
            }
            compared.add((MagicAbility)AbilityGrammar.match(text).child("ability").child("statement").getLabel());
            final MagicCardDefinition viaGrammar = buildOrNull(() -> viaGrammar(text));
            final String diff = viaGrammar == null ? "unsupported" : ObjectGraph.diffCard(viaRegex, viaGrammar);
            if (diff != null) {
                different.putIfAbsent(diff.replaceAll("[0-9]+", "#"), text + "\n    " + diff);
            }
        }
        assertNone("different", new ArrayList<>(different.values()));
        final Set<MagicAbility> missing = GrammarTesting.labels(AbilityGrammar.getGrammar(), "Statement");
        missing.removeAll(compared);
        assertEquals(EnumSet.noneOf(MagicAbility.class), missing);
    }

    /** The other tests mean nothing if the comparison cannot tell abilities apart. */
    @Test
    public void comparisonDetectsChanges() {
        final String text = "As an additional cost to cast SN, sacrifice a creature.";
        assertNull(ObjectGraph.diffCard(viaRegex(text), viaRegex(text)));
        for (final String other : Arrays.asList(
            "As an additional cost to cast SN, sacrifice a land.",
            "As an additional cost to cast SN, sacrifice two creatures.",
            "As an additional cost to cast SN, discard a card."
        )) {
            assertNotNull(other, ObjectGraph.diffCard(viaRegex(text), viaRegex(other)));
        }
        assertNotNull(ObjectGraph.diffCard(
            viaRegex("Cast SN only if you control a creature."), viaRegex("Cast SN with AI only if you control a creature.")
        ));
    }

    private static MagicCardDefinition viaRegex(final String text) {
        return GrammarTesting.with(RulesText.REGEX, () -> {
            final MagicCardDefinition card = new MagicCardDefinition();
            CardProperty.LOAD_ABILITY.setProperty(card, text);
            return card;
        });
    }
}
