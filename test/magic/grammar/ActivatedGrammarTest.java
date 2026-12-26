package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static magic.grammar.GrammarTesting.buildOrNull;
import static magic.grammar.GrammarTesting.viaGrammar;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.model.MagicAbility;
import magic.model.MagicCardDefinition;
import magic.model.event.MagicCostEvent;
import magic.utility.FileIO;

public class ActivatedGrammarTest {

    private static final Pattern QUOTED = Pattern.compile("\"([^\"]+)\"");

    /** activated abilities of all card scripts, including those that are given by another ability or effect */
    private static final Set<String> activated = new TreeSet<>();

    @BeforeClass
    public static void loadAbilities() {
        activated.addAll(GrammarTesting.loadAbilities());
        for (final File file : GrammarTesting.SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt"))) {
            final Properties script = FileIO.toProp(file);
            final Matcher quoted = QUOTED.matcher(script.getProperty("ability", "") + "\n" + script.getProperty("effect", ""));
            while (quoted.find()) {
                activated.add(MagicAbility.renameThis(quoted.group(1)));
            }
        }
        activated.removeIf(text -> !GrammarTesting.isActivated(text));
        assertTrue("only " + activated.size(), activated.size() > 2800);
    }

    @Test
    public void everyActivatedAbilityHasOneParse() {
        final List<String> failures = new ArrayList<>();
        for (final String text : activated) {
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
        for (final String text : activated) {
            final String diff = AbilityGrammar.match(text) == null ? "unsupported" : ObjectGraph.diffCard(viaRegex(text), viaGrammar(text));
            if (diff != null) {
                different.add(text + "\n    " + diff);
            }
        }
        assertNone("different", different);
    }

    @Test
    public void generatedAbilityHasOneParse() {
        GrammarTesting.assertGeneratedHaveOneParse("Activated");
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedAbilityIsSameAsRegex() {
        final Random random = new Random(2);
        final Map<String, String> different = new TreeMap<>();
        final Set<MagicCostEvent> costs = EnumSet.noneOf(MagicCostEvent.class);
        int compared = 0;
        for (int i = 0; i < 4000; i++) {
            // simple text, as the regex does not support most of the longer descriptions
            final String text = AbilityGrammar.getGrammar().generate("Activated", random, 5)
                // the regex only looks for these with a capital
                .replace("activate this ability", "Activate this ability")
                .replaceAll("\\bsn\\b", "SN");
            if (!GrammarTesting.isRenamed(text) || GrammarTesting.hasMisreadName(text) || isMisreadByRegex(AbilityGrammar.match(text).child("ability"))) {
                continue;
            }
            final MagicCardDefinition viaRegex = buildOrNull(() -> viaRegex(text));
            // the grammar may accept more than the regex
            if (viaRegex == null) {
                continue;
            }
            compared++;
            addCosts(AbilityGrammar.match(text).child("ability"), costs);
            final MagicCardDefinition viaGrammar = buildOrNull(() -> viaGrammar(text));
            final String diff = viaGrammar == null ? "unsupported" : ObjectGraph.diffCard(viaRegex, viaGrammar);
            if (diff != null) {
                different.putIfAbsent(diff.replaceAll("[0-9]+", "#"), text + "\n    " + diff);
            }
        }
        assertNone("different", new ArrayList<>(different.values()));
        assertTrue("compared only " + compared, compared > 800);
        // this is not used by any activated ability
        assertEquals(EnumSet.of(MagicCostEvent.AltManaCost), EnumSet.complementOf(EnumSet.copyOf(costs)));
    }

    /** The other tests mean nothing if the comparison cannot tell abilities apart. */
    @Test
    public void comparisonDetectsChanges() {
        final String text = "{2}, Sacrifice a creature: Draw a card. Activate this ability only during combat.";
        assertNull(ObjectGraph.diffCard(viaRegex(text), viaRegex(text)));
        for (final String other : Arrays.asList(
            "{3}, Sacrifice a creature: Draw a card. Activate this ability only during combat.",
            "{2}, Sacrifice two creatures: Draw a card. Activate this ability only during combat.",
            "{2}, Sacrifice an artifact: Draw a card. Activate this ability only during combat.",
            "{2}, Sacrifice another creature: Draw a card. Activate this ability only during combat.",
            "Sacrifice a creature, {2}: Draw a card. Activate this ability only during combat.",
            "{2}, Sacrifice a creature: Draw two cards. Activate this ability only during combat.",
            "{2}, Sacrifice a creature: Draw a card. Activate this ability only during your turn.",
            "{2}, Sacrifice a creature: Draw a card."
        )) {
            assertNotNull(other, ObjectGraph.diffCard(viaRegex(text), viaRegex(other)));
        }
    }

    /** Also for abilities that are used from the hand or graveyard, which few of the generated ones are. */
    @Test
    public void everyRestrictionIsKept() {
        for (final String ability : Arrays.asList(
            "{2}: Draw a card.",
            "{2}, Discard SN: Draw a card.",
            "{2}, Exile SN from your graveyard: Draw a card.",
            "{2}: Return SN from your graveyard to your hand."
        )) {
            final String one = ability + " Activate this ability only during your turn.";
            final String two = one + " Activate this ability only once each turn.";
            assertNull(two, ObjectGraph.diffCard(viaRegex(two), viaGrammar(two)));
            assertNotNull(two, ObjectGraph.diffCard(viaRegex(one), viaRegex(two)));
        }
    }

    /** Only a restriction of the ability itself ends the effect. */
    @Test
    public void restrictionInQuotesIsPartOfEffect() {
        final String effect = "SN gains \"{T}: Draw a card. Activate this ability only once each turn.\" until end of turn.";
        final ParseTree tree = AbilityGrammar.match("{1}: " + effect + " Activate this ability only during combat.").child("ability");
        assertEquals(effect, tree.capture("effect"));
        assertEquals("Activate this ability only during combat.", tree.capture("limits"));
    }

    /**
     * The regex only sees that an ability is used from the hand or graveyard if the cost that says so
     * is the last one. No card has such text.
     */
    private static boolean isMisreadByRegex(final ParseTree ability) {
        final Set<MagicCostEvent> fromElsewhere = EnumSet.of(MagicCostEvent.DiscardSelf, MagicCostEvent.ExileCardSelf);
        final ParseTree costs = ability.child("costs");
        if (costs == null) {
            return false;
        }
        for (ParseTree tree = costs.child("costs"); tree != null; tree = tree.child("costs")) {
            if (fromElsewhere.contains(tree.child("last").getLabel())) {
                return true;
            }
        }
        return false;
    }

    private static void addCosts(final ParseTree ability, final Set<MagicCostEvent> costs) {
        for (ParseTree tree = ability.child("costs"); tree != null; tree = tree.child("costs")) {
            costs.add((MagicCostEvent)tree.child("last").getLabel());
        }
        if (ability.child("also") != null) {
            costs.add((MagicCostEvent)ability.child("also").getLabel());
        }
    }

    private static MagicCardDefinition viaRegex(final String text) {
        final MagicCardDefinition card = new MagicCardDefinition();
        MagicAbility.getAbility(text).addAbility(card, text);
        return card;
    }
}
