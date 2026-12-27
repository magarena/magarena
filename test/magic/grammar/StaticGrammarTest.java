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

import magic.model.MagicAbility;
import magic.model.MagicCardDefinition;

/** Tests the static abilities that are not fixed sentences, for those see StatementGrammarTest. */
public class StaticGrammarTest {

    /** the rules for all static abilities that the grammar covers */
    private static final Set<MagicAbility> RULES = EnumSet.copyOf(GrammarTesting.REPLACED);
    static {
        RULES.addAll(GrammarTesting.CLAUSES);
    }

    private static Set<String> abilities;
    private static Set<String> statics;

    @BeforeClass
    public static void loadStatics() {
        abilities = GrammarTesting.loadAbilities();
        statics = new TreeSet<>();
        for (final String text : abilities) {
            if (RULES.contains(regexRule(text))) {
                statics.add(text);
            }
        }
        assertTrue("found only " + statics.size() + " static abilities", statics.size() > 1300);
    }

    @Test
    public void everyStaticHasOneParse() {
        final List<String> problems = new ArrayList<>();
        for (final String text : statics) {
            final List<ParseTree> trees = AbilityGrammar.parse(text);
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
            final ParseTree tree = AbilityGrammar.match(text);
            if (tree != null && tree.getLabel() == AbilityGrammar.Form.Static) {
                final String diff = ObjectGraph.diffCard(viaRegex(text), viaGrammar(text));
                if (diff != null) {
                    different.add(text + "\n    " + regexRule(text) + " " + diff);
                }
            }
        }
        assertNone("different", different);
    }

    @Test
    public void generatedStaticHasOneParse() {
        // the keywords that it can give are those of KeywordGrammarTest
        GrammarTesting.assertGeneratedHaveOneParse("Static", "Keywords");
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedStaticIsSameAsRegex() {
        final Random random = new Random(2);
        final Map<String, String> different = new TreeMap<>();
        final Set<MagicAbility> rules = EnumSet.noneOf(MagicAbility.class);
        int compared = 0;
        for (final String generated : generate(random)) {
            final String text = GrammarTesting.rename(generated);
            final MagicCardDefinition viaRegex = buildOrNull(() -> viaRegex(text));
            // the grammar may accept more than the regex, which has no "[condition] and [condition]" here
            if (viaRegex == null || hasTwoConditions(text) || isMisreadByRegex(text) || GrammarTesting.hasMisreadName(text)) {
                continue;
            }
            compared++;
            rules.add(regexRule(text));
            final MagicCardDefinition viaGrammar = buildOrNull(() -> viaGrammar(text));
            final String diff = viaGrammar == null ? "unsupported" : ObjectGraph.diffCard(viaRegex, viaGrammar);
            if (diff != null) {
                different.putIfAbsent(regexRule(text).name(), text + "\n    " + regexRule(text).name() + " " + diff);
            }
        }
        assertNone("different", new ArrayList<>(different.values()));
        assertTrue("compared only " + compared, compared > 800);
        final Set<MagicAbility> missing = EnumSet.copyOf(RULES);
        missing.removeAll(rules);
        assertEquals(EnumSet.noneOf(MagicAbility.class), missing);
    }

    private static List<String> generate(final Random random) {
        final Grammar grammar = AbilityGrammar.getGrammar();
        final List<String> texts = new ArrayList<>();
        // simple text, as the regex does not support most of the longer descriptions
        for (int i = 0; i < 7000; i++) {
            // most of the regex need the final period
            texts.add(grammar.generate("Sentence", random, 5) + (i % 4 == 0 ? "" : "."));
        }
        // most of the regex are for these, a single kind of clause
        for (int i = 0; i < 1500; i++) {
            final String clause = grammar.generate("Affected", random, 5) + " " + grammar.generate("Change", random, 5);
            final String condition = grammar.generate("Conditions", random, 5);
            texts.add(clause + ".");
            // the others mostly exist without a condition
            texts.add(grammar.generate("Clause", random, 5) + ".");
            texts.add(clause + " as long as " + condition + ".");
            texts.add("As long as " + condition + ", " + clause + ".");
            texts.add(clause + " unless " + condition + ".");
        }
        // the game only has these with certain amounts of mana, which are rare in the text above
        for (int i = 0; i < 300; i++) {
            texts.add("SN costs {1} less to cast for each " + grammar.generate("Counted", random, 5) + ".");
            texts.add("SN costs {2} less to cast if " + grammar.generate("Conditions", random, 5) + ".");
        }
        // the regex supports few of the groups that are generated
        for (int i = 0; i < 300; i++) {
            texts.add(grammar.generate("SomeOfGroup", random, 5) + " can't block it.");
        }
        return texts;
    }

    /** Whatever else changes is the same as without "is a ...". */
    @Test
    public void lordIs() {
        for (final String text : Arrays.asList(
            "Enchanted creature gets +1/+2, has flying, and is an Angel in addition to its other types.",
            "Equipped creature gets +2/+2, has flying, and is a white Angel in addition to its other colors and types.",
            "Equipped creature gets +2/+0, has vigilance, and is a Pirate in addition to its other creature types.",
            "Equipped creature gets +1/+1 and is an artifact in addition to its other types.",
            "Enchanted creature can't block and is a black Zombie in addition to its other colors and types.",
            "Enchanted permanent is an artifact in addition to its other types.",
            "Enchanted artifact is a creature with base power and toughness 5/5 in addition to its other types.",
            "Enchanted land is every basic land type in addition to its other types.",
            "Enchanted land is a 5/6 green Treefolk creature that's still a land.",
            "Enchanted Mountain is a 7/7 red Giant creature with haste. It's still a land.",
            "Enchanted creature has base power and toughness 8/8 and has trample.",
            "Enchanted creature gets +3/-1 and is black.",
            "All Slivers are colorless.",
            "All Mountains are Plains.",
            "Nonbasic lands are Mountains.",
            "Lands you control are Plains.",
            "Enchanted land is an Island.",
            "Enchanted permanent is a Forest land.",
            "Enchanted permanent is a colorless Forest land.",
            "Enchanted land is a Mountain, Forest, and Plains.",
            "Enchanted creature is a Treefolk with base power and toughness 0/4 and loses all abilities.",
            "Enchanted creature is a blue Frog with base power and toughness 1/1 and loses all abilities.",
            "Enchanted creature is an Insect artifact creature with base power and toughness 0/1 and has indestructible, and it loses all other abilities, card types, and creature types.",
            "Enchanted creature loses all abilities and has base power and toughness 1/1.",
            "All creatures lose all abilities and have base power and toughness 1/1.",
            "Creatures you control are Slivers in addition to their other creature types.",
            "All Goblins are black and are Zombies in addition to their other creature types.",
            "Each land is a Swamp in addition to its other land types.",
            "Lands you control are every basic land type in addition to their other types.",
            "Forests you control are 1/1 green Elf creatures that are still lands.",
            "Lands you control are 2/2 creatures with first strike. They're still lands.",
            "Each creature with a gold counter on it is a Wall in addition to its other creature types and has defender.",
            "Each creature you control is a Vampire in addition to its other creature types and has \"When SN dies, draw a card.\""
        )) {
            assertEquals(text, 1, AbilityGrammar.parse(text).size());
            assertEquals(text, MagicAbility.LordIs, regexRule(text));
            assertNull(text, ObjectGraph.diffCard(viaRegex(text), viaGrammar(text)));
        }
        final String wall = "Enchanted creature is a Wall in addition to its other types.";
        for (final String other : Arrays.asList("a Knight", "a blue Wall", "a Wall artifact", "a Wall with base power and toughness 0/4")) {
            assertNotNull(other, ObjectGraph.diffCard(viaGrammar(wall), viaGrammar(wall.replace("a Wall", other))));
        }
    }

    /** The order of the condition and the effect does not matter. */
    @Test
    public void conditionMayComeFirstOrLast() {
        assertNull(ObjectGraph.diffCard(
            viaGrammar("As long as you control an artifact, SN gets +1/+1 and has flying."),
            viaGrammar("SN gets +1/+1 and has flying as long as you control an artifact.")
        ));
    }

    @Test
    public void quotedTextIsOneAbility() {
        final String text = "Enchanted creature has flying and \"When SN enters the battlefield, draw three cards, then discard two cards.\"";
        assertEquals(1, AbilityGrammar.parse(text).size());
        assertNull(ObjectGraph.diffCard(viaRegex(text), viaGrammar(text)));
    }

    /** The other tests mean nothing if the comparison cannot tell abilities apart. */
    @Test
    public void comparisonDetectsChanges() {
        final String text = "Creatures you control get +1/+1 and have flying.";
        assertNull(ObjectGraph.diffCard(viaRegex(text), viaRegex(text)));
        for (final String other : Arrays.asList(
            "Creatures you control get +1/+2 and have flying.",
            "Creatures you control get +1/+1 and have trample.",
            "Creatures you control get +1/+1.",
            "Creatures your opponents control get +1/+1 and have flying.",
            "Creatures you control get +1/+1 and have \"{T}: Draw a card.\""
        )) {
            assertNotNull(other, ObjectGraph.diffCard(viaRegex(text), viaRegex(other)));
        }
    }

    @Test
    public void comparisonDetectsChangesOfCosts() {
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
    }

    @Test
    public void comparisonDetectsChangesOfEntering() {
        final String text = "SN enters the battlefield with two charge counters on it if you control a Swamp.";
        assertNull(ObjectGraph.diffCard(viaRegex(text), viaRegex(text)));
        for (final String other : Arrays.asList(
            "SN enters the battlefield with three charge counters on it if you control a Swamp.",
            "SN enters the battlefield with two ice counters on it if you control a Swamp.",
            "SN enters the battlefield with two charge counters on it if you control an Island.",
            "SN enters the battlefield with two charge counters on it."
        )) {
            assertNotNull(other, ObjectGraph.diffCard(viaRegex(text), viaRegex(other)));
        }
        assertNotNull(ObjectGraph.diffCard(
            viaRegex("SN enters the battlefield tapped unless you control a Forest or an Island."),
            viaRegex("SN enters the battlefield tapped unless you control a Forest or a Plains.")
        ));
        assertNotNull(ObjectGraph.diffCard(
            viaRegex("Creatures enter the battlefield tapped."), viaRegex("Creatures your opponents control enter the battlefield tapped.")
        ));
    }

    /** The regex has none of these, so they can only be compared with each other. */
    @Test
    public void kicked() {
        final String text = "If SN was kicked, it enters the battlefield with two +1/+1 counters on it and with flying.";
        assertBuiltOnlyFrom(text,
            text.replace("two", "three"),
            text.replace("+1/+1", "time"),
            text.replace("flying", "haste"),
            text.replace(" and with flying", ""),
            text.replace("If SN was kicked", "If you control an Island").replace(" and with flying", "")
        );
        assertSame("If SN was kicked, it enters the battlefield with three additional time counters on it.",
            "If SN was kicked, it enters the battlefield with three time counters on it.");
        // only being kicked gives abilities
        assertNull(buildOrNull(() -> viaGrammar(text.replace("SN was kicked", "you control an Island"))));
    }

    @Test
    public void maximumHandSize() {
        assertBuiltOnlyFrom("Your maximum hand size is reduced by two.",
            "Your maximum hand size is reduced by three.",
            "Your maximum hand size is increased by two.",
            "Your maximum hand size is two.",
            "Your maximum hand size is equal to the number of hour counters on SN.",
            "Each opponent's maximum hand size is reduced by two.",
            "The chosen player's maximum hand size is two.",
            "You have no maximum hand size."
        );
        assertBuiltOnlyFrom("You have no maximum hand size.", "Players have no maximum hand size.");
    }

    private static void assertSame(final String text, final String other) {
        assertEquals(text, 1, AbilityGrammar.parse(text).size());
        assertNull(text, ObjectGraph.diffCard(viaGrammar(text), viaGrammar(other)));
    }

    private static void assertBuiltOnlyFrom(final String text, final String... others) {
        assertSame(text, text);
        for (final String other : others) {
            assertEquals(other, 1, AbilityGrammar.parse(other).size());
            assertNotNull(other, ObjectGraph.diffCard(viaGrammar(text), viaGrammar(other)));
        }
    }

    /** "Creatures you control have cycling {2}" is taken for cycling of a type with a long name. No card has such text. */
    private static boolean isMisreadByRegex(final String text) {
        if (regexRule(text) == MagicAbility.TypeCycling) {
            return true;
        }
        // these cannot have a condition in the game, which the regex takes for part of something else
        final ParseTree sentence = AbilityGrammar.match(text).child("ability").child("sentence");
        final ParseTree clause = sentence.child("clause");
        return clause != null &&
            sentence.getLabel() != StaticBuilder.Modifier.Always &&
            EnumSet.of(StaticBuilder.Clause.CantBlockSelf, StaticBuilder.Clause.ControlsEnchanted, StaticBuilder.Clause.HasCharacteristic).contains(clause.getLabel());
    }

    private static boolean hasTwoConditions(final String text) {
        final ParseTree condition = AbilityGrammar.match(text).child("ability").child("sentence").child("condition");
        return condition != null && condition.getLabel() == ConditionBuilder.Kind.Both;
    }

    private static MagicCardDefinition viaRegex(final String text) {
        final MagicCardDefinition card = new MagicCardDefinition();
        MagicAbility.getAbility(text).addAbility(card, text);
        GrammarTesting.removeReplaced(card);
        return card;
    }
}
