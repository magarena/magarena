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
import java.util.HashSet;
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
import magic.model.MagicAbilityStore;
import magic.model.MagicChangeCardDefinition;

public class StaticGrammarTest {

    /** The regex rules that the grammar replaces. */
    private static final Set<MagicAbility> REPLACED = EnumSet.of(
        MagicAbility.PairedPump,
        MagicAbility.PairedGain,
        MagicAbility.ConditionPumpGainGroup,
        MagicAbility.ConditionPumpGroup,
        MagicAbility.ConditionPumpGroupAlt,
        MagicAbility.ConditionPumpGain,
        MagicAbility.ConditionPumpGainAlt,
        MagicAbility.ConditionPumpGainUnless,
        MagicAbility.ConditionGainGroup,
        MagicAbility.ConditionGainGroupAlt,
        MagicAbility.LordPumpGain,
        MagicAbility.LordPump,
        MagicAbility.LordPumpEach,
        MagicAbility.LordPumpX,
        MagicAbility.LordGain,
        MagicAbility.LordGainCan
    );

    private static Set<String> abilities;
    private static Set<String> statics;

    @BeforeClass
    public static void loadStatics() {
        abilities = GrammarTesting.loadAbilities();
        statics = new TreeSet<>();
        for (final String text : abilities) {
            if (REPLACED.contains(regexRule(text))) {
                statics.add(text);
            }
        }
        assertTrue("found only " + statics.size() + " static abilities", statics.size() > 1000);
    }

    @Test
    public void everyStaticHasOneParse() {
        final List<String> problems = new ArrayList<>();
        for (final String text : statics) {
            final List<ParseTree> trees = StaticGrammar.parse(text);
            if (trees.size() != 1) {
                problems.add(text + "\n    " + trees);
            }
        }
        assertNone("not unique", problems);
    }

    /** Includes other abilities that happen to be covered by the grammar. */
    @Test
    public void builtAbilityIsSameAsRegex() {
        final List<String> different = new ArrayList<>();
        for (final String text : abilities) {
            final StaticGrammar.Match match = StaticGrammar.match(text);
            if (match != null) {
                final String diff = ObjectGraph.diff(viaRegex(text), viaGrammar(match));
                if (diff != null) {
                    different.add(text + "\n    " + regexRule(text) + " " + diff);
                }
            }
        }
        assertNone("different", different);
    }

    @Test
    public void generatedStaticHasOneParse() {
        GrammarTesting.assertGeneratedHaveOneParse(StaticGrammar.getGrammar(), "Static", StaticGrammar::parse, text -> {});
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedStaticIsSameAsRegex() {
        inSmallStack(() -> {
            final Random random = new Random(2);
            final Map<String, String> different = new TreeMap<>();
            final Set<Object> kinds = new HashSet<>();
            int compared = 0;
            for (int i = 0; i < 4500; i++) {
                // simple text, as the regex does not support most of the longer descriptions
                final String text = StaticGrammar.getGrammar().generate("Static", random, 5);
                final MagicAbilityList viaRegex = buildOrNull(() -> viaRegex(text));
                // the grammar may accept more than the regex, which has no "[condition] and [condition]" here
                if (viaRegex == null || hasTwoConditions(text)) {
                    continue;
                }
                compared++;
                kinds.add(StaticGrammar.parse(text).get(0).child("sentence").getLabel());
                final String diff = ObjectGraph.diff(viaRegex, buildOrNull(() -> viaGrammar(StaticGrammar.match(text))));
                if (diff != null) {
                    different.putIfAbsent(regexRule(text).name(), text + "\n    " + regexRule(text).name() + " " + diff);
                }
            }
            assertTrue("compared only " + compared, compared > 800);
            assertEquals(StaticBuilder.Kind.values().length, kinds.size());
            assertNone("different", new ArrayList<>(different.values()));
        });
    }

    /** The order of the condition and the effect does not matter. */
    @Test
    public void conditionMayComeFirstOrLast() {
        assertNull(ObjectGraph.diff(
            viaGrammar(StaticGrammar.match("As long as you control an artifact, SN gets +1/+1 and has flying.")),
            viaGrammar(StaticGrammar.match("SN gets +1/+1 and has flying as long as you control an artifact."))
        ));
    }

    @Test
    public void quotedTextIsOneAbility() {
        final String text = "Enchanted creature has flying and \"When SN enters the battlefield, draw three cards, then discard two cards.\"";
        assertEquals(1, StaticGrammar.parse(text).size());
        assertNull(ObjectGraph.diff(viaRegex(text), viaGrammar(StaticGrammar.match(text))));
    }

    /** The other tests mean nothing if the comparison cannot tell abilities apart. */
    @Test
    public void comparisonDetectsChanges() {
        final String text = "Creatures you control get +1/+1 and have flying.";
        assertNull(ObjectGraph.diff(viaRegex(text), viaRegex(text)));
        for (final String other : Arrays.asList(
            "Creatures you control get +1/+2 and have flying.",
            "Creatures you control get +1/+1 and have trample.",
            "Creatures you control get +1/+1.",
            "Creatures your opponents control get +1/+1 and have flying.",
            "Creatures you control get +1/+1 and have \"{T}: Draw a card.\""
        )) {
            assertNotNull(other, ObjectGraph.diff(viaRegex(text), viaRegex(other)));
        }
    }

    private static boolean hasTwoConditions(final String text) {
        final ParseTree condition = StaticGrammar.parse(text).get(0).child("sentence").child("condition");
        return condition != null && condition.getLabel() == ConditionBuilder.Kind.Both;
    }

    private static MagicAbility regexRule(final String text) {
        return Arrays.stream(MagicAbility.values()).filter(ability -> ability.matches(text)).findFirst().orElse(null);
    }

    /**
     * Leaves out which of the replaced rules matched, which depends on details such as the
     * final period. Nothing in the game looks at it.
     */
    private static MagicAbilityList viaRegex(final String text) {
        final MagicAbilityList list = new MagicAbilityList();
        MagicAbility.getAbility(text).addAbility(new MagicAbilityStore() {
            @Override
            public void add(final MagicChangeCardDefinition change) {
                list.add(change);
            }
            @Override
            public void addAbility(final MagicAbility ability) {
                if (!REPLACED.contains(ability)) {
                    list.addAbility(ability);
                }
            }
        }, text);
        return list;
    }

    private static MagicAbilityList viaGrammar(final StaticGrammar.Match match) {
        final MagicAbilityList list = new MagicAbilityList();
        match.addAbility(list);
        return list;
    }
}
