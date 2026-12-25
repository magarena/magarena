package magic.grammar;

import static magic.grammar.GrammarTesting.REPLACED;
import static magic.grammar.GrammarTesting.assertNone;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.CardProperty;
import magic.model.MagicAbility;
import magic.model.MagicCardDefinition;
import magic.utility.FileIO;

/**
 * Builds whole cards with the grammar, and the regex for what it does not cover,
 * to compare them with the cards as built by the regex alone. Leaves out Groovy code.
 */
public class WholeCardTest {

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
    }

    @Test
    public void everyCardIsSameAsRegex() throws Exception {
        final List<String> different = new ArrayList<>();
        int cards = 0;
        int withGrammar = 0;
        for (final File script : GrammarTesting.SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt"))) {
            final String ability = FileIO.toProp(script).getProperty("ability", "");
            final String effect = FileIO.toProp(script).getProperty("effect");
            final MagicCardDefinition viaGrammar = load(script, null, null);
            if (addAbilities(viaGrammar, ability) > 0) {
                withGrammar++;
            }
            if (effect != null) {
                CardProperty.LOAD_EFFECT.setProperty(viaGrammar, effect);
            }
            final String diff = diff(load(script, ability.isEmpty() ? null : ability, effect), viaGrammar);
            if (diff != null) {
                different.add(script.getName() + " " + diff);
            }
            cards++;
        }
        assertNone("different", different);
        assertTrue("only " + cards + " cards", cards > 13000);
        assertTrue("only " + withGrammar + " cards use a grammar", withGrammar > 7000);
    }

    /** A family must not go back to the regex unnoticed. */
    @Test
    public void everyFamilyIsCoveredInOneWay() {
        final List<String> uncovered = new ArrayList<>();
        final List<String> ambiguous = new ArrayList<>();
        final Set<MagicAbility> replaced = GrammarTesting.labels(AbilityGrammar.getGrammar(), "Keywords");
        replaced.addAll(GrammarTesting.labels(AbilityGrammar.getGrammar(), "Statement"));
        replaced.addAll(GrammarTesting.CLAUSES);
        replaced.addAll(REPLACED);
        for (final String text : GrammarTesting.loadAbilities()) {
            final int parses = AbilityGrammar.parse(text).size();
            final MagicAbility rule = GrammarTesting.regexRule(text);
            if (parses == 0 && (GrammarTesting.isTrigger(text) || GrammarTesting.isActivated(text) || rule == null || replaced.contains(rule))) {
                uncovered.add(text);
            } else if (parses > 1) {
                ambiguous.add(text);
            }
        }
        assertNone("not covered", uncovered);
        assertNone("ambiguous", ambiguous);
    }

    @Test
    public void generatedAbilityHasOneParse() {
        final Random random = new Random(3);
        final List<String> failures = new ArrayList<>();
        for (int i = 0; i < 5000; i++) {
            for (final String form : Arrays.asList("Trigger", "Sentence", "Activated", "Keywords", "Statement", "Ability")) {
                final String text = AbilityGrammar.getGrammar().generate(form, random);
                if (AbilityGrammar.parse(text).size() != 1) {
                    failures.add(text);
                }
            }
        }
        assertNone("not unique", failures);
    }

    /** The comparison means nothing if it cannot tell cards apart. */
    @Test
    public void comparisonDetectsChanges() throws Exception {
        final File script = new File(GrammarTesting.SCRIPTS, "Hill_Giant.txt");
        final String trigger = "When SN dies, draw a card.";
        final String given = "Creatures you control get +1/+1.";
        final MagicCardDefinition card = load(script, trigger + ";" + given, null);
        final MagicCardDefinition same = load(script, null, null);
        assertEquals(2, addAbilities(same, trigger + ";" + given));
        assertNull(diff(card, same));
        for (final String other : Arrays.asList(
            trigger,
            given,
            trigger + ";" + given + ";flying",
            trigger + ";Creatures you control get +1/+2.",
            "When SN dies, draw two cards.;" + given
        )) {
            assertNotNull(other, diff(card, load(script, other, null)));
        }
    }

    /** In the same order as MagicCardDefinition.loadAbilities. Returns how many were added by a grammar. */
    private static int addAbilities(final MagicCardDefinition card, final String abilities) {
        int added = 0;
        for (final String text : abilities.split("\\s*;\\s*")) {
            if (text.isEmpty()) {
                continue;
            }
            if (AbilityGrammar.addAbility(card, text)) {
                added++;
            } else {
                CardProperty.LOAD_ABILITY.setProperty(card, text);
            }
        }
        return added;
    }

    private static MagicCardDefinition load(final File script, final String abilities, final String effect) throws Exception {
        final Method toCard = CardDefinitions.class.getDeclaredMethod("prop2carddef", File.class, boolean.class);
        toCard.setAccessible(true);
        final MagicCardDefinition card = (MagicCardDefinition)toCard.invoke(null, script, false);
        card.setRequiresGroovy(null);
        card.setAbilityProperty(abilities);
        card.setEffectProperty(effect);
        card.loadAbilities();
        return card;
    }

    private static String diff(final MagicCardDefinition viaRegex, final MagicCardDefinition viaGrammar) {
        GrammarTesting.removeReplaced(viaRegex);
        return ObjectGraph.diffCard(viaRegex, viaGrammar);
    }
}
