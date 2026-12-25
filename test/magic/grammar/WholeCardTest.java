package magic.grammar;

import static magic.grammar.GrammarTesting.REPLACED;
import static magic.grammar.GrammarTesting.assertNone;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Field;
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
 * Builds whole cards with all grammars together, and the regex for what they do not cover,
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
    public void onlyOneGrammarCoversEachAbility() {
        final List<String> uncovered = new ArrayList<>();
        final List<String> both = new ArrayList<>();
        final Set<MagicAbility> replaced = GrammarTesting.labels(KeywordGrammar.getGrammar(), "Keywords");
        replaced.addAll(GrammarTesting.labels(CastingGrammar.getGrammar(), "Casting"));
        replaced.addAll(GrammarTesting.labels(EnteringGrammar.getGrammar(), "Entering"));
        replaced.addAll(REPLACED);
        for (final String text : GrammarTesting.loadAbilities()) {
            final int grammars = AbilityGrammar.match(text).size();
            final MagicAbility rule = Arrays.stream(MagicAbility.values()).filter(a -> a.matches(text)).findFirst().orElse(null);
            if (grammars == 0 && (TriggerGrammar.isTrigger(text) || ActivatedGrammar.isActivated(text) || rule == null || replaced.contains(rule))) {
                uncovered.add(text);
            } else if (grammars > 1) {
                both.add(text);
            }
        }
        assertNone("not covered", uncovered);
        assertNone("covered by both", both);
    }

    @Test
    public void generatedTextHasOneGrammar() {
        final Random random = new Random(3);
        final List<String> both = new ArrayList<>();
        for (int i = 0; i < 5000; i++) {
            for (final String text : Arrays.asList(
                TriggerGrammar.getGrammar().generate("Trigger", random),
                StaticGrammar.getGrammar().generate("Static", random),
                ActivatedGrammar.getGrammar().generate("Activated", random),
                KeywordGrammar.getGrammar().generate("Keywords", random),
                CastingGrammar.getGrammar().generate("Casting", random),
                EnteringGrammar.getGrammar().generate("Entering", random)
            )) {
                if (AbilityGrammar.match(text).size() > 1) {
                    both.add(text);
                }
            }
        }
        assertNone("covered by both", both);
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

    private static String diff(final MagicCardDefinition viaRegex, final MagicCardDefinition viaGrammar) throws Exception {
        final Field flags = MagicCardDefinition.class.getDeclaredField("abilityFlags");
        flags.setAccessible(true);
        ((Set<?>)flags.get(viaRegex)).removeAll(REPLACED);
        return ObjectGraph.diffCard(viaRegex, viaGrammar);
    }
}
