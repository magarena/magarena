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
import java.util.TreeSet;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardProperty;
import magic.model.MagicAbility;
import magic.model.MagicCardDefinition;

public class CastingGrammarTest {

    /** every distinct ability about casting in the card scripts */
    private static final Set<String> texts = new TreeSet<>();

    @BeforeClass
    public static void loadAbilities() {
        final Set<MagicAbility> casting = GrammarTesting.labels(CastingGrammar.getGrammar(), "Casting");
        for (final String text : GrammarTesting.loadAbilities()) {
            final MagicAbility rule = regexRule(text);
            if (casting.contains(rule)) {
                texts.add(text);
            }
        }
        assertTrue("only " + texts.size(), texts.size() > 200);
    }

    @Test
    public void everyAbilityHasOneParse() {
        final List<String> failures = new ArrayList<>();
        for (final String text : texts) {
            final List<ParseTree> trees = CastingGrammar.parse(text);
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
            final CastingGrammar.Match match = CastingGrammar.match(text);
            final String diff = match == null ? "unsupported" : ObjectGraph.diffCard(viaRegex(text), viaGrammar(match));
            if (diff != null) {
                different.add(text + "\n    " + diff);
            }
        }
        assertNone("different", different);
    }

    @Test
    public void generatedAbilityHasOneParse() {
        GrammarTesting.assertGeneratedHaveOneParse(CastingGrammar.getGrammar(), "Casting", CastingGrammar::parse, text -> {});
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedAbilityIsSameAsRegex() {
        inSmallStack(() -> {
            final Random random = new Random(2);
            final Map<String, String> different = new TreeMap<>();
            final Set<MagicAbility> compared = EnumSet.noneOf(MagicAbility.class);
            for (int i = 0; i < 4000; i++) {
                final String text = CastingGrammar.getGrammar().generate("Casting", random, 5);
                final MagicCardDefinition viaRegex = buildOrNull(() -> viaRegex(text));
                // the grammar may accept more than the regex
                if (viaRegex == null) {
                    continue;
                }
                final CastingGrammar.Match match = CastingGrammar.match(text);
                compared.add((MagicAbility)CastingGrammar.parse(text).get(0).child("sentence").getLabel());
                final MagicCardDefinition viaGrammar = buildOrNull(() -> viaGrammar(match));
                final String diff = viaGrammar == null ? "unsupported" : ObjectGraph.diffCard(viaRegex, viaGrammar);
                if (diff != null) {
                    different.putIfAbsent(diff.replaceAll("[0-9]+", "#"), text + "\n    " + diff);
                }
            }
            assertNone("different", new ArrayList<>(different.values()));
            final Set<MagicAbility> missing = GrammarTesting.labels(CastingGrammar.getGrammar(), "Casting");
            missing.removeAll(compared);
            assertEquals(EnumSet.noneOf(MagicAbility.class), missing);
        });
    }

    /** The other tests mean nothing if the comparison cannot tell abilities apart. */
    @Test
    public void comparisonDetectsChanges() {
        final String text = "If you control a Swamp, you may pay {1} and sacrifice a creature rather than pay this spell's mana cost.";
        assertNull(ObjectGraph.diffCard(viaRegex(text), viaRegex(text)));
        for (final String other : Arrays.asList(
            "If you control an Island, you may pay {1} and sacrifice a creature rather than pay this spell's mana cost.",
            "If you control a Swamp, you may pay {2} and sacrifice a creature rather than pay this spell's mana cost.",
            "If you control a Swamp, you may pay {1} and sacrifice a land rather than pay this spell's mana cost.",
            "If you control a Swamp, you may sacrifice a creature rather than pay this spell's mana cost.",
            "You may pay {1} and sacrifice a creature rather than pay this spell's mana cost."
        )) {
            assertNotNull(other, ObjectGraph.diffCard(viaRegex(text), viaRegex(other)));
        }
        assertNotNull(ObjectGraph.diffCard(
            viaRegex("Red spells you cast cost {1} less to cast."), viaRegex("Red spells you cast cost {1} more to cast.")
        ));
        assertNotNull(ObjectGraph.diffCard(
            viaRegex("Cast SN only if you control a creature."), viaRegex("Cast SN with AI only if you control a creature.")
        ));
    }

    private static MagicAbility regexRule(final String text) {
        return Arrays.stream(MagicAbility.values()).filter(ability -> ability.matches(text)).findFirst().orElse(null);
    }

    private static MagicCardDefinition viaRegex(final String text) {
        final MagicCardDefinition card = new MagicCardDefinition();
        CardProperty.LOAD_ABILITY.setProperty(card, text);
        return card;
    }

    private static MagicCardDefinition viaGrammar(final CastingGrammar.Match match) {
        final MagicCardDefinition card = new MagicCardDefinition();
        match.addAbility(card);
        return card;
    }
}
