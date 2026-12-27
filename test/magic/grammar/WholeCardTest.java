package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

import org.junit.BeforeClass;
import org.junit.Test;

import groovy.lang.GroovyShell;
import groovy.lang.Script;
import magic.data.CardDefinitions;
import magic.model.MagicAbility;
import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicChangeCardDefinition;
import magic.model.MagicPayedCost;
import magic.model.MagicPermanent;
import magic.model.RuleMatch;
import magic.model.event.MagicPermanentActivation;
import magic.model.event.MagicRegularCostEvent;
import magic.model.event.MagicSourceEvent;
import magic.utility.FileIO;

/**
 * Loads whole cards with the grammar alone, to compare them with the cards as
 * loaded with the regex.
 */
public class WholeCardTest {

    /** rules text for the script in comparisonDetectsChangesInGroovy */
    public static String groovyText;

    private static final Map<String, Script> COMPILED = new HashMap<>();

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
    }

    @Test
    public void everyCardIsSameAsRegex() throws Exception {
        final List<String> different = new ArrayList<>();
        int cards = 0;
        int groovyCards = 0;
        for (final File script : GrammarTesting.SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt"))) {
            final String ability = OnlyInGrammar.removeFrom(FileIO.toProp(script).getProperty("ability"));
            final String effect = OnlyInGrammar.removeFrom(FileIO.toProp(script).getProperty("effect"));
            final List<Script> groovy = compileGroovy(script);
            final String diff = diff(loadWithRegex(script, ability, effect, groovy), loadWithGrammar(script, ability, effect, groovy));
            if (diff != null) {
                different.add(script.getName() + " " + diff);
            }
            cards++;
            groovyCards += groovy.isEmpty() ? 0 : 1;
        }
        assertNone("different", different);
        assertTrue("only " + cards + " cards", cards > 13000);
        assertTrue("only " + groovyCards + " cards with Groovy code", groovyCards > 1500);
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

    /** Such a card is loaded by the game, see everyCardIsBuiltWithoutRegex. */
    @Test
    public void onlyListedTextIsNotReadByRegex() {
        for (final String card : OnlyInGrammar.CARDS) {
            assertFalse(card + " does not have to be listed", OnlyInGrammar.getTexts(card).isEmpty());
        }
        for (final String text : OnlyInGrammar.getTexts()) {
            final int parses = AbilityGrammar.parse(text).size() + EffectBuilder.parse(text).size();
            assertTrue(parses + " for " + text, parses == 1);
        }
    }

    @Test
    public void generatedAbilityHasOneParse() {
        final Random random = new Random(3);
        final List<String> failures = new ArrayList<>();
        for (int i = 0; i < 5000; i++) {
            for (final String form : Arrays.asList("Trigger", "Sentence", "Activated", "Keywords", "Statement", "Ability")) {
                final String text = AbilityGrammar.getGrammar().generate(form, random);
                if (AbilityGrammar.parseUnresolved(text).size() != 1) {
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
                    loadWithGrammar(script, properties.getProperty("ability"), properties.getProperty("effect"), compileGroovy(script));
                } catch (final Exception e) {
                    failures.add(script.getName() + " " + e + "\n    " + Arrays.stream(e.getStackTrace()).limit(6).collect(Collectors.toList()));
                }
            }
        }
        assertNone("uses the regex", failures);
        // the regex works again
        assertNotNull(MagicAbility.getAbility("flying"));
    }

    /** Costs, effects and activations of a loaded card still work when nothing can read rules text. */
    @Test
    public void loadedCardDoesNotReadText() throws Exception {
        final Map<String, Supplier<Object>> uses = new LinkedHashMap<>();
        final List<String> keeps = new ArrayList<>();
        for (final File script : GrammarTesting.SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt"))) {
            final Properties properties = FileIO.toProp(script);
            final boolean isOnlyInGrammar = OnlyInGrammar.CARDS.contains(script.getName().replace(".txt", ""));
            final MagicCardDefinition card = load(
                isOnlyInGrammar ? RulesText.GRAMMAR : RulesText.REGEX,
                script, properties.getProperty("ability"), properties.getProperty("effect"), compileGroovy(script)
            );
            final String name = script.getName() + " ";
            if (!ObjectGraph.find(card, RuleMatch.class).isEmpty() || !ObjectGraph.find(card, Matcher.class).isEmpty()) {
                keeps.add(name);
            }
            for (final MagicRegularCostEvent cost : ObjectGraph.find(card, MagicRegularCostEvent.class)) {
                uses.put(name + "cost of permanent " + uses.size(), () -> cost.getEvent(MagicPermanent.NONE));
                uses.put(name + "cost of card " + uses.size(), () -> cost.getEvent(MagicCard.NONE));
            }
            for (final MagicSourceEvent effect : ObjectGraph.find(card, MagicSourceEvent.class)) {
                uses.put(name + "effect " + uses.size(), () -> effect.getEvent(MagicPermanent.NONE));
                uses.put(name + "action " + uses.size(), effect::getAction);
                uses.put(name + "choice " + uses.size(), effect::getChoice);
            }
            for (final MagicPermanentActivation activation : ObjectGraph.find(card, MagicPermanentActivation.class)) {
                uses.put(name + "activation cost " + uses.size(), () -> activation.getCostEvent(MagicPermanent.NONE));
                uses.put(name + "activation " + uses.size(), () -> activation.getPermanentEvent(MagicPermanent.NONE, MagicPayedCost.NO_COST));
            }
        }
        assertNone("could read rules text again", keeps);
        // some need a permanent, a card or a game
        uses.values().removeIf(use -> !works(use));
        assertTrue("only " + uses.size(), uses.size() > 60000);
        final List<String> failures = new ArrayList<>();
        try (WithoutRegex withoutRegex = new WithoutRegex()) {
            withoutRegex.assertDisabled();
            uses.forEach((name, use) -> {
                if (!works(use)) {
                    failures.add(name);
                }
            });
        }
        assertNone("reads rules text", failures);
    }

    private static boolean works(final Supplier<Object> use) {
        try {
            use.get();
            return true;
        } catch (final RuntimeException e) {
            return false;
        }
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

    /** The same for objects that are only reached through what a script or closure captured. */
    @Test
    public void comparisonDetectsChangesInGroovy() throws Exception {
        final File script = new File(GrammarTesting.SCRIPTS, "Hill_Giant.txt");
        for (final String captured : Arrays.asList(
            // by a class, by a closure used as an interface, and by a closure in a map
            "ability",
            "({ final MagicGame game, final MagicEvent event -> ability.toString() } as MagicEventAction)",
            "[key: { ability.toString() }]"
        )) {
            final List<Script> groovy = Collections.singletonList(getShell().parse(
                "def ability = MagicPermanentActivation.create(magic.grammar.WholeCardTest.groovyText);\n" +
                "def captured = " + captured + ";\n" +
                "[new MagicStatic(MagicLayer.Ability) { public String toString() { return captured.toString(); } }]"
            ));
            groovyText = "{1}: Draw a card.";
            final MagicCardDefinition card = loadWithRegex(script, null, null, groovy);
            assertNull(captured, diff(card, loadWithGrammar(script, null, null, groovy)));
            for (final String other : Arrays.asList("{2}: Draw a card.", "{1}: Draw two cards.", "{1}: Untap SN.")) {
                groovyText = other;
                assertNotNull(captured + " " + other, diff(card, loadWithGrammar(script, null, null, groovy)));
            }
        }
    }

    private static MagicCardDefinition loadWithRegex(
        final File script, final String abilities, final String effect, final List<Script> groovy
    ) throws Exception {
        return load(RulesText.REGEX, script, abilities, effect, groovy);
    }

    private static MagicCardDefinition loadWithRegex(final File script, final String abilities, final String effect) throws Exception {
        return loadWithRegex(script, abilities, effect, Collections.emptyList());
    }

    private static MagicCardDefinition loadWithGrammar(
        final File script, final String abilities, final String effect, final List<Script> groovy
    ) throws Exception {
        return load(RulesText.GRAMMAR, script, abilities, effect, groovy);
    }

    private static MagicCardDefinition loadWithGrammar(final File script, final String abilities, final String effect) throws Exception {
        return loadWithGrammar(script, abilities, effect, Collections.emptyList());
    }

    /** Loads the card as the game would if it used the given parser. */
    private static MagicCardDefinition load(
        final RulesParser parser, final File script, final String abilities, final String effect, final List<Script> groovy
    ) throws Exception {
        return GrammarTesting.with(parser, () -> load(script, abilities, effect, groovy));
    }

    private static MagicCardDefinition load(
        final File script, final String abilities, final String effect, final List<Script> groovy
    ) throws Exception {
        final Method toCard = CardDefinitions.class.getDeclaredMethod("prop2carddef", File.class, boolean.class);
        toCard.setAccessible(true);
        final MagicCardDefinition card = (MagicCardDefinition)toCard.invoke(null, script, false);
        // Groovy code comes before the abilities, as in the game
        card.setRequiresGroovy(null);
        card.setAbilityProperty(null);
        card.setEffectProperty(null);
        card.loadAbilities();
        for (final Script code : groovy) {
            for (final Object change : (List<?>)code.run()) {
                ((MagicChangeCardDefinition)change).change(card);
            }
        }
        card.setAbilityProperty(abilities);
        card.setEffectProperty(effect);
        card.loadAbilities();
        return card;
    }

    /** The game compiles the code each time, but only objects of the same classes can be compared. */
    private static List<Script> compileGroovy(final File script) throws Exception {
        final String value = FileIO.toProp(script).getProperty("requires_groovy_code");
        final List<Script> groovy = new ArrayList<>();
        if (value != null) {
            final String names = value.isEmpty() ? script.getName().replace(".txt", "") : value;
            for (final String name : names.split("\\s*;\\s*")) {
                final String file = CardDefinitions.getCanonicalName(name) + ".groovy";
                if (!COMPILED.containsKey(file)) {
                    COMPILED.put(file, getShell().parse(new File(GrammarTesting.SCRIPTS, file)));
                }
                groovy.add(COMPILED.get(file));
            }
        }
        return groovy;
    }

    private static GroovyShell getShell() throws ReflectiveOperationException {
        final Field shell = CardDefinitions.class.getDeclaredField("shell");
        shell.setAccessible(true);
        return (GroovyShell)shell.get(null);
    }

    private static String diff(final MagicCardDefinition viaRegex, final MagicCardDefinition viaGrammar) {
        GrammarTesting.removeReplaced(viaRegex);
        GrammarTesting.removeReplaced(viaGrammar);
        return ObjectGraph.diffCard(viaRegex, viaGrammar);
    }
}
