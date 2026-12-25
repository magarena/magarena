package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static magic.grammar.GrammarTesting.buildOrNull;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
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

import magic.model.MagicAmount;
import magic.model.MagicAmountFactory;
import magic.model.MagicAmountParser;

/** Compares the amounts built by the grammar with those built by the regex. */
public class AmountGrammarTest {

    /** has a trigger of its own instead of an amount */
    private static final String TIMES_KICKED = "time it was kicked";

    private static Set<String> amounts;

    @BeforeClass
    public static void loadAmounts() {
        amounts = GrammarTesting.loadAmounts();
        assertTrue("found only " + amounts.size() + " amounts", amounts.size() > 200);
    }

    @Test
    public void everyAmountHasOneParse() {
        final List<String> problems = new ArrayList<>();
        for (final String text : amounts) {
            final List<ParseTree> trees = AmountBuilder.parse(text);
            if (trees.size() != 1) {
                problems.add(text + "\n    " + trees);
            }
        }
        assertNone("not unique", problems);
    }

    @Test
    public void builtAmountIsSameAsRegex() {
        final List<String> different = new ArrayList<>();
        for (final String text : amounts) {
            if (text.equals(TIMES_KICKED)) {
                assertNull(buildOrNull(() -> viaRegex(text)));
                assertNull(buildOrNull(() -> viaGrammar(text)));
                continue;
            }
            final String diff = ObjectGraph.diff(viaRegex(text), viaGrammar(text));
            if (diff != null) {
                different.add(text + "\n    " + diff);
            }
        }
        assertNone("different", different);
    }

    @Test
    public void generatedAmountHasOneParse() {
        final Set<MagicAmountParser> unusedRegex = EnumSet.allOf(MagicAmountParser.class);
        GrammarTesting.assertGeneratedHaveOneParse(
            AbilityGrammar.getGrammar(), AmountGrammar.START, AmountBuilder::parse, text -> unusedRegex.remove(regexRule(text))
        );
        assertEquals(EnumSet.noneOf(MagicAmountParser.class), unusedRegex);
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedAmountIsSameAsRegex() {
        final Grammar grammar = AbilityGrammar.getGrammar();
        final Random random = new Random(2);
        final Set<String> generated = new TreeSet<>();
        for (int i = 0; i < 20000; i++) {
            generated.add(grammar.generate(AmountGrammar.START, random, 4 + i % 6));
        }
        // the regex knows only few of the above
        for (final String text : amounts) {
            for (int i = 0; i < 80; i++) {
                generated.add(TargetGrammarTest.replaceWords(grammar, text, random));
            }
        }
        final Map<MagicAmountParser, String> different = new TreeMap<>();
        int compared = 0;
        for (final String text : generated) {
            final MagicAmount viaRegex = buildOrNull(() -> viaRegex(text));
            // the grammar may accept more than the regex
            if (viaRegex == null || GrammarTesting.hasMisreadName(text)) {
                continue;
            }
            compared++;
            final String diff = ObjectGraph.diff(viaRegex, buildOrNull(() -> viaGrammar(text)));
            if (diff != null) {
                different.putIfAbsent(regexRule(text), text + "\n    " + regexRule(text) + " " + diff);
            }
        }
        assertNone("different", new ArrayList<>(different.values()));
        assertTrue("compared only " + compared, compared > 1500);
    }

    /** Some effects check if it is this object. */
    @Test
    public void nothingIsOne() {
        assertSame(MagicAmountFactory.One, viaGrammar(null));
        assertSame(MagicAmountFactory.One, viaGrammar(""));
    }

    /** The other tests mean nothing if the comparison cannot tell amounts apart. */
    @Test
    public void comparisonDetectsChanges() {
        final List<String> texts = Arrays.asList(
            "2", "three", "x", "-x", "your life total", "its power", "its toughness", "rn's power",
            "+1/+1 counter on SN", "age counter on SN", "your devotion to black", "your devotion to blue",
            "creature you control", "other creature you control", "the number of artifacts you control"
        );
        for (final String text : texts) {
            for (final String other : texts) {
                final String diff = ObjectGraph.diff(viaRegex(text), viaGrammar(other));
                if (text.equals(other)) {
                    assertNull(text, diff);
                } else {
                    assertNotNull(text + " and " + other, diff);
                }
            }
        }
    }

    private static MagicAmount viaRegex(final String text) {
        return MagicAmountParser.build(text);
    }

    private static MagicAmount viaGrammar(final String text) {
        return AmountBuilder.buildOrThrow(text);
    }

    private static MagicAmountParser regexRule(final String text) {
        final String counted = text.replaceFirst("^the number of ", "");
        return Arrays.stream(MagicAmountParser.values()).filter(rule -> rule.matcher(counted).matches()).findFirst().get();
    }
}
