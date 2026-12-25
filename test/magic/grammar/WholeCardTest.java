package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.Random;
import java.util.stream.Collectors;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.model.MagicAbility;
import magic.model.MagicCardDefinition;
import magic.utility.FileIO;

/**
 * Loads whole cards with the grammar alone, to compare them with the cards as
 * loaded with the regex. Leaves out Groovy code.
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
        for (final File script : GrammarTesting.SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt"))) {
            final String ability = FileIO.toProp(script).getProperty("ability");
            final String effect = FileIO.toProp(script).getProperty("effect");
            final String diff = diff(loadWithRegex(script, ability, effect), loadWithGrammar(script, ability, effect));
            if (diff != null) {
                different.add(script.getName() + " " + diff);
            }
            cards++;
        }
        assertNone("different", different);
        assertTrue("only " + cards + " cards", cards > 13000);
    }

    /** No ability may go back to the regex unnoticed. */
    @Test
    public void everyAbilityHasOneParse() {
        final List<String> failures = new ArrayList<>();
        for (final String text : GrammarTesting.loadAbilities()) {
            final int parses = AbilityGrammar.parse(text).size();
            if (parses != 1) {
                failures.add(parses + " for " + text);
            }
        }
        assertNone("not unique", failures);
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

    /** The game can load every card with the grammar, without leaving any part of the text to the regex. */
    @Test
    public void everyCardIsBuiltWithoutRegex() throws Exception {
        final List<String> failures = new ArrayList<>();
        final File[] scripts = GrammarTesting.SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt"));
        try (WithoutRegex withoutRegex = new WithoutRegex()) {
            withoutRegex.assertDisabled();
            for (final File script : scripts) {
                final Properties properties = FileIO.toProp(script);
                try {
                    loadWithGrammar(script, properties.getProperty("ability"), properties.getProperty("effect"));
                } catch (final Exception e) {
                    failures.add(script.getName() + " " + e + "\n    " + Arrays.stream(e.getStackTrace()).limit(6).collect(Collectors.toList()));
                }
            }
        }
        assertNone("uses the regex", failures);
        // the regex works again
        assertNotNull(MagicAbility.getAbility("flying"));
    }

    /** The comparison means nothing if it cannot tell cards apart. */
    @Test
    public void comparisonDetectsChanges() throws Exception {
        final File script = new File(GrammarTesting.SCRIPTS, "Hill_Giant.txt");
        final String trigger = "When SN dies, draw a card.";
        final String given = "Creatures you control get +1/+1.";
        final MagicCardDefinition card = loadWithRegex(script, trigger + ";" + given, null);
        assertNull(diff(card, loadWithGrammar(script, trigger + ";" + given, null)));
        for (final String other : Arrays.asList(
            trigger,
            given,
            trigger + ";" + given + ";flying",
            trigger + ";Creatures you control get +1/+2.",
            "When SN dies, draw two cards.;" + given
        )) {
            assertNotNull(other, diff(card, loadWithGrammar(script, other, null)));
        }
    }

    private static MagicCardDefinition loadWithRegex(final File script, final String abilities, final String effect) throws Exception {
        return load("false", script, abilities, effect);
    }

    private static MagicCardDefinition loadWithGrammar(final File script, final String abilities, final String effect) throws Exception {
        return load("true", script, abilities, effect);
    }

    /** Loads the card as the game does with the given setting. */
    private static MagicCardDefinition load(
        final String grammar, final File script, final String abilities, final String effect
    ) throws Exception {
        final String before = System.getProperty("grammar", "false");
        System.setProperty("grammar", grammar);
        try {
            return load(script, abilities, effect);
        } finally {
            System.setProperty("grammar", before);
        }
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
        GrammarTesting.removeReplaced(viaGrammar);
        return ObjectGraph.diffCard(viaRegex, viaGrammar);
    }
}
