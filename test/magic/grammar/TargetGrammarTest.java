package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static magic.grammar.GrammarTesting.buildOrNull;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;

public class TargetGrammarTest {

    /** If it is controlled by someone, "enchanted" is about any Aura, not just the source. */
    private static final Pattern WRONG_IN_REGEX = Pattern.compile(
        "enchanted (?!creature you control)[a-z]+ (you control|an opponent controls|you don't control|defending player controls|to sacrifice)"
        + "|enchanted"
    );
    // everything after "named" is part of the name for these
    private static final Pattern MISREAD_NAME = Pattern.compile(
        "permanent (not )?named .* (you control|controls|you don't control|to sacrifice)|(card|permanent) named .* or an? .*|.* named .* defending player controls"
    );

    /** No other permanent in the game has this subtype, so it makes no difference. */
    private static final List<String> CREATURES_ONLY_IN_REGEX = Arrays.asList("caribou token");

    private static final List<String> REPLACEABLE = Arrays.asList(
        "Color", "NonColor", "PermanentType", "PermanentTypes", "NonPermanentType", "SubType", "SubTypes", "Number", "Keyword"
    );

    private static final Pattern ANYTHING = Pattern.compile("((all|each|an?|the) )?(cards?|permanents?)( (from|in) .*)?", Pattern.CASE_INSENSITIVE);

    private static Set<String> descriptions;

    @BeforeClass
    public static void loadDescriptions() {
        descriptions = GrammarTesting.loadDescriptions();
        assertTrue("found only " + descriptions.size() + " descriptions", descriptions.size() > 1000);
    }

    @Test
    public void everyDescriptionHasOneParse() {
        final List<String> problems = new ArrayList<>();
        for (final String text : descriptions) {
            final List<ParseTree> trees = TargetBuilder.parse(text);
            if (trees.size() != 1) {
                problems.add(text + "\n    " + trees);
            }
        }
        assertNone("not unique", problems);
    }

    /** A filter can be put together in many ways, so this compares what they accept. */
    @Test
    public void builtFilterAcceptsSameAsRegex() {
        assertNone("different", descriptions.parallelStream()
            .filter(text -> !isKnownDifference(text))
            .map(text -> diff(text, 600, true))
            .filter(Objects::nonNull)
            .collect(Collectors.toList())
        );
    }

    /** To remove those that are fixed, and to show that a wrong filter does not go unnoticed. */
    @Test
    public void knownDifferencesAreFound() {
        for (final String text : CREATURES_ONLY_IN_REGEX) {
            assertNotNull(text, diff(text, 300, true));
        }
    }

    /** Both ways to build a filter start with this, so comparing them does not show it. */
    @Test
    public void nameIsNotChanged() {
        assertEquals(
            "creature or land named Eight-and-a-Half-Tails",
            MagicTargetFilterFactory.toSingular("creatures and lands named Eight-and-a-Half-Tails")
        );
    }

    @Test
    public void generatedDescriptionHasOneParse() {
        GrammarTesting.assertGeneratedHaveOneParse(
            AbilityGrammar.getGrammar(), DescriptionGrammar.START, TargetBuilder::parseSingular, text -> {}
        );
    }

    /** The regex only has lists of some lengths. */
    @Test
    public void listCanHaveAnyLength() {
        final String few = "artifact, creature, or enchantment";
        for (final String text : Arrays.asList(
            "artifact, creature or enchantment",
            "artifact, creature, enchantment, or artifact",
            "enchantment, artifact, creature, enchantment, or artifact",
            "artifact, artifact, creature, enchantment, creature, or enchantment"
        )) {
            assertEquals(text, 1, TargetBuilder.parse(text).size());
            assertNull(new SampleTargets(few, 300, new Random(1)).diff(TargetBuilder.buildOrThrow(few), TargetBuilder.buildOrThrow(text)));
        }
        assertNotNull(new SampleTargets(few, 300, new Random(1)).diff(
            TargetBuilder.buildOrThrow(few), TargetBuilder.buildOrThrow("artifact, creature, enchantment, or land")
        ));
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedDescriptionAcceptsSameAsRegex() {
        final Grammar grammar = AbilityGrammar.getGrammar();
        final Random random = new Random(1);
        final Set<String> generated = new TreeSet<>();
        for (int i = 0; i < 40000; i++) {
            // the regex knows only few of the longer ones
            generated.add(grammar.generate(DescriptionGrammar.START, random, 4 + i % 5));
        }
        for (final Production production : grammar.getReachable(DescriptionGrammar.START)) {
            for (int i = 0; i < 40; i++) {
                generated.add(grammar.generateWith(production, DescriptionGrammar.START, random, 3));
            }
        }
        for (final String text : descriptions) {
            for (int i = 0; i < 8; i++) {
                generated.add(replaceWords(grammar, MagicTargetFilterFactory.toSingular(text), random));
            }
        }
        final List<String> known = generated.parallelStream()
            .filter(text -> !isKnownDifference(text) && buildOrNull(() -> viaRegex(text)) != null)
            .collect(Collectors.toList());
        assertNone("different", known.parallelStream()
            .map(text -> diff(text, 100, false))
            .filter(Objects::nonNull)
            .collect(Collectors.toList())
        );
        assertTrue("compared only " + known.size(), known.size() > 2500);
    }

    /** The same sentence with another color, type, number and so on, which often is one that the regex knows as well. */
    static String replaceWords(final Grammar grammar, final String text, final Random random) {
        final String[] words = text.split(" named ")[0].split(" ");
        for (int i = 0; i < words.length; i++) {
            final String word = words[i];
            final Tokens token = new Tokens(word.replaceFirst(",$", ""));
            if (grammar.getTerminal("<SubType>").match(token, 0) == 1 && grammar.getTerminal("<SubTypes>").match(token, 0) == 1) {
                // "Equipment" is both one and several, so it does not tell which of them is needed
                continue;
            }
            for (final String kind : REPLACEABLE) {
                final Terminal terminal = grammar.getTerminal("<" + kind + ">");
                if (terminal.match(token, 0) == 1 && random.nextBoolean()) {
                    final List<String> samples = terminal.getSamples();
                    words[i] = samples.get(random.nextInt(samples.size())) + (word.endsWith(",") ? "," : "");
                    break;
                }
            }
        }
        return String.join(" ", words);
    }

    static boolean isKnownDifference(final String text) {
        final String singular = MagicTargetFilterFactory.toSingular(text).replaceFirst("^(another|other|an|a) ", "");
        return WRONG_IN_REGEX.matcher(singular).matches()
            || MISREAD_NAME.matcher(singular).matches()
            || CREATURES_ONLY_IN_REGEX.contains(singular.replaceFirst(
                " (you control|an opponent controls|you don't control|defending player controls|to sacrifice)$", ""
            ));
    }

    private static MagicTargetFilter<?> viaRegex(final String text) {
        // for a player "other" is not relative to the source
        final MagicTargetFilter<?> player = text.endsWith("player") ? buildOrNull(() -> RulesText.REGEX.players(text)) : null;
        return player != null ? player : RulesText.REGEX.targets(text);
    }

    /** What is wrong with the filter that the grammar builds, or null if nothing is. */
    static String diff(final String text, final int amount, final boolean isBothNeeded) {
        final MagicTargetFilter<?> expected = viaRegex(text);
        final MagicTargetFilter<?> filter = buildOrNull(() -> TargetBuilder.buildOrThrow(text));
        if (filter == null) {
            return text + "\n    not built";
        }
        if (filter == expected) {
            return null;
        }
        final SampleTargets samples = new SampleTargets(text, amount, new Random(text.hashCode()));
        final String diff = samples.diff(expected, filter);
        if (diff != null) {
            return text + "\n    " + diff;
        }
        // if all of them are treated the same, the comparison shows nothing
        final boolean canTell = samples.countAccepted() > 0 && (samples.countRejected() > 0 || ANYTHING.matcher(text).matches());
        return canTell || !isBothNeeded ? null
            : text + "\n    accepts " + samples.countAccepted() + " rejects " + samples.countRejected();
    }
}
