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
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.EnglishPlural;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.MagicSubType;
import magic.model.target.MagicPermanentFilterImpl;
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
        "permanent (not )?named .* (you control|controls|you don't control|to sacrifice)|(card|permanent) named .* or an? .*|.* named .* defending player controls|.* named .* other than .*"
    );

    /** No other permanent in the game has this subtype, so it makes no difference. */
    private static final List<String> CREATURES_ONLY_IN_REGEX = Arrays.asList("caribou token");

    private static final List<String> REPLACEABLE = Arrays.asList(
        "Color", "NonColor", "PermanentType", "PermanentTypes", "NonPermanentType", "SubType", "SubTypes", "Number", "KeywordWord"
    );

    private static final Pattern ANYTHING = Pattern.compile("((all|each|an?|the) )?(cards?|permanents?)( (from|in) .*)?", Pattern.CASE_INSENSITIVE);

    private static Set<String> descriptions;
    // those with "_" are never in rules text
    private static List<String> unusedSubTypes;

    @BeforeClass
    public static void loadDescriptions() {
        descriptions = GrammarTesting.loadDescriptions();
        assertTrue("found only " + descriptions.size() + " descriptions", descriptions.size() > 1000);
        unusedSubTypes = AbilityGrammar.getGrammar().getTerminal("<SubType>").getSamples().stream()
            .filter(type -> type.contains("_"))
            .collect(Collectors.toList());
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
            AbilityGrammar.getGrammar(), DescriptionGrammar.START, TargetBuilder::parseOne, text -> {}
        );
        GrammarTesting.assertGeneratedHaveOneParse(
            AbilityGrammar.getGrammar(), DescriptionGrammar.SEVERAL, TargetBuilder::parseSeveral, text -> {}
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

    /** An adjective is only about the others as well if it is a state and none of them has one. */
    @Test
    public void listOfSeveralHasFilter() {
        for (final String[] pair : new String[][]{
            {"red creatures, lands, and tokens", "red creature, land, or token"},
            {"untapped artifacts, creatures, and lands", "untapped artifact, untapped creature, or untapped land"},
            {"untapped artifacts, red creatures, and lands", "untapped artifact, red creature, or land"}
        }) {
            final List<MagicTargetFilter<MagicPermanent>> parts = Arrays.stream(pair[1].split(", or |, "))
                .map(RulesText.GRAMMAR::permanents).collect(Collectors.toList());
            final MagicTargetFilter<?> any = new MagicPermanentFilterImpl() {
                @Override
                public boolean accept(final MagicSource source, final MagicPlayer player, final MagicPermanent target) {
                    return parts.stream().anyMatch(part -> part.accept(source, player, target));
                }
            };
            final SampleTargets samples = new SampleTargets(pair[0], 400, new Random(1));
            assertNull(pair[0], samples.diff(any, TargetBuilder.buildOrThrow(pair[0])));
            assertTrue(pair[0], samples.countAccepted() > 0 && samples.countRejected() > 0);
        }
    }

    /** Several permanents are described like one, and the filter for them is the same. */
    @Test
    public void severalAreDescribedLikeOne() {
        final Grammar grammar = AbilityGrammar.getGrammar();
        final EarleyParser one = new EarleyParser(grammar, "Permanent");
        final EarleyParser several = new EarleyParser(grammar, "Permanents");
        for (final String[] pair : new String[][]{
            {"creature with flying", "creatures with flying"},
            {"creature you control with flying", "creatures you control with flying"},
            {"creature with power 3 or less you control", "creatures with power 3 or less you control"},
            {"creature with a +1/+1 counter on it", "creatures with a +1/+1 counter on them"},
            {"artifact or enchantment", "artifacts or enchantments"},
            {"red or green creature", "red and/or green creatures"},
            {"elf or soldier creature", "Elf or Soldier creatures"},
            {"merfolk or elf creature", "Merfolk or Elf creatures"},
            {"attacking elf", "attacking Elves"},
            {"wolf with flying", "Wolves with flying"},
            {"creature named Kookus", "creatures named Kookus"},
            {"token", "tokens"}
        }) {
            assertEquals(pair[0], 1, one.parse(pair[0]).size());
            assertEquals(pair[1], 1, several.parse(pair[1]).size());
            assertNull(pair[1], new SampleTargets(pair[0], 300, new Random(1)).diff(
                TargetBuilder.buildOrThrow(pair[0]), TargetBuilder.buildOrThrow(pair[1])
            ));
        }
        // for one the comma may end a condition, so only the filter has it
        assertEquals(1, several.parse("nonland, nonblack creatures with flying").size());
        assertEquals(1, TargetBuilder.parse("nonland, nonblack creatures with flying").size());
        assertEquals(0, one.parse("creatures with flying").size());
        assertEquals(0, several.parse("creature with flying").size());
    }

    /** Also those that end with "s" or have an irregular plural, and those that are the same for one and several. */
    @Test
    public void everySubTypeIsKnownForOneAndSeveral() {
        for (final MagicSubType subType : MagicSubType.values()) {
            final String one = subType.toString();
            if (unusedSubTypes.contains(one.toLowerCase(Locale.ENGLISH))) {
                continue;
            }
            final String several = EnglishPlural.plural(one);
            assertEquals(one.toLowerCase(Locale.ENGLISH), EnglishPlural.singular(several));
            final MagicTargetFilter<?> expected = TargetBuilder.buildOrThrow(one + " you control");
            for (final String text : Arrays.asList(several + " you control", "all " + several + " you control", "each " + one + " you control")) {
                final SampleTargets samples = new SampleTargets(one + " you control", 200, new Random(1));
                assertNull(text, samples.diff(expected, TargetBuilder.buildOrThrow(text)));
                // there are only samples of creatures and the like
                assertTrue(text, !MagicSubType.ALL_CREATURES.contains(subType) || samples.countAccepted() > 0 && samples.countRejected() > 0);
            }
        }
        for (final String text : Arrays.asList(
            "Sacrifice two Octopuses: Draw a card.", "Destroy all Sphinxes.", "Octopuses you control get +1/+1.", "Tap an untapped Cyclops you control: Draw a card."
        )) {
            GrammarTesting.viaGrammar(text.startsWith("Destroy") ? "{T}: " + text : text);
        }
    }

    /** What the player sees when choosing them one by one. */
    @Test
    public void severalAreShownAsOne() {
        for (final String[] pair : new String[][]{
            {"octopus", "Octopuses"},
            {"artifact, creature, or land", "artifacts, creatures, and lands"},
            {"creature with a +1/+1 counter on it", "creatures with a +1/+1 counter on them"},
            {"creature you control that shares a color with it", "creatures you control that each share a color with it"},
            {"creature named Kobolds of Kher Keep", "creatures named Kobolds of Kher Keep"},
            {"plains you both own and control", "Plains you both own and control"}
        }) {
            assertEquals(pair[0], EnglishPlural.describeOne(pair[1]));
        }
    }

    /** Every sentence has the same descriptions of cards, and each of them has a filter. */
    @Test
    public void cardIsDescribedTheSameEverywhere() {
        for (final String card : Arrays.asList(
            "creature card", "artifact or creature card", "nonbasic land card", "legendary creature card with flying",
            "creature card with converted mana cost 3 or less", "instant or sorcery card", "nonland, noncreature card", "card named Kookus"
        )) {
            assertNotNull(card, TargetBuilder.buildOrThrow(card + " from your graveyard"));
            for (final String text : Arrays.asList(
                "{T}: Return target " + card + " from your graveyard to your hand.",
                "{T}: Search your library for a " + card + ", reveal it, put it into your hand, then shuffle your library.",
                "Discard a " + card + ": Draw a card.",
                "Exile a " + card + " from your graveyard: Draw a card.",
                "SN gets +1/+1 as long as there is a " + card + " in your graveyard.",
                "SN gets +1/+1 for each " + card + " in your graveyard."
            )) {
                assertEquals(text, 1, AbilityGrammar.parse(text).size());
                GrammarTesting.viaGrammar(text);
            }
        }
    }

    /** The same for spells. */
    @Test
    public void spellIsDescribedTheSameEverywhere() {
        for (final String spell : Arrays.asList(
            "creature spell", "red or green spell", "nonlegendary spell", "noncreature, nonartifact spell", "spell with flying",
            "spell with converted mana cost 3", "creature spell with converted mana cost 3 or less", "spell with {X} in its mana cost",
            "spell that targets a creature you control", "spell that targets you"
        )) {
            for (final String text : Arrays.asList(
                "{T}: Counter target " + spell + ".",
                "{T}: Copy target " + spell + ". You may choose new targets for the copy.",
                "Whenever you cast a " + spell + ", draw a card.",
                "Whenever SN becomes the target of a " + spell + ", draw a card."
            )) {
                assertEquals(text, 1, AbilityGrammar.parse(text).size());
                GrammarTesting.viaGrammar(text);
            }
        }
        // those with another cost are still cards
        for (final String text : Arrays.asList(
            "Creature spells with flying you cast cost {1} less to cast.",
            "Creature spells you cast with power 4 or greater cost {2} less to cast.",
            "Noncreature spells with converted mana cost 3 or less cost {1} more to cast.",
            "Red or green spells you cast cost {1} less to cast."
        )) {
            assertEquals(text, 1, AbilityGrammar.parse(text).size());
            GrammarTesting.viaGrammar(text);
        }
    }

    /** Permanents, cards and spells can be described with every keyword. */
    @Test
    public void everyKeywordIsKnownInDescriptions() {
        for (final String keyword : KeywordGrammar.byName().keySet()) {
            for (final String target : Arrays.asList("creature with %s", "creatures with %s", "card with %s from your graveyard", "spell with %s")) {
                final String text = String.format(target, keyword);
                if (!keyword.equals("scavenge") || text.startsWith("card")) {
                    assertNotNull(text, TargetBuilder.buildOrThrow(text));
                }
            }
        }
        for (final String text : Arrays.asList(
            "Destroy target creature with first strike.", "Destroy target creature without first strike or double strike.",
            "Destroy target creature with flying, reach, or level up.", "Creatures with first strike get +1/+1.",
            "Whenever you cast a spell with split second, draw a card.", "Discard a card with cycling: Draw a card.",
            "SN gets +1/+1 as long as it has first strike."
        )) {
            final String ability = text.startsWith("Destroy") ? "{T}: " + text : text;
            assertEquals(ability, 1, AbilityGrammar.parse(ability).size());
            GrammarTesting.viaGrammar(ability);
        }
    }

    /** Whatever the other sentences accept as cards or spells must be known here. */
    @Test
    public void describedCardOrSpellHasFilter() {
        final Random random = new Random(4);
        final Set<String> unknown = new TreeSet<>();
        for (final String rule : Arrays.asList("Card", "Cards", "CastSpell", "Targeting", "ControlledSpell")) {
            for (int i = 0; i < 4000; i++) {
                final String text = AbilityGrammar.getGrammar().generate(rule, random) + (rule.startsWith("Card") ? " from your graveyard" : "");
                // the last one is only for an effect that is replaced by one for each player
                if (!hasUnusedSubType(text) && !text.contains("that player controls") &&
                    buildOrNull(() -> TargetBuilder.buildOrThrow(text)) == null) {
                    unknown.add(text);
                }
            }
        }
        assertNone("unknown", new ArrayList<>(unknown));
    }

    /** Whatever the other sentences accept as permanents must be known here. */
    @Test
    public void describedPermanentHasFilter() {
        final Grammar grammar = AbilityGrammar.getGrammar();
        final Random random = new Random(3);
        final Set<String> unknown = new TreeSet<>();
        int compared = 0;
        for (final String rule : Arrays.asList("Permanent", "Permanents", "SomeOfGroup", "EachOfGroup", "Targeted")) {
            for (int i = 0; i < 4000; i++) {
                final String text = grammar.generate(rule, random);
                // the last one is only for an effect that is replaced by one for each player
                if (hasUnusedSubType(text) || text.contains("that player controls")) {
                    continue;
                }
                compared++;
                if (buildOrNull(() -> TargetBuilder.buildOrThrow(text)) == null) {
                    unknown.add(rule + ": " + text);
                }
            }
        }
        assertTrue("compared only " + compared, compared > 10000);
        assertNone("unknown", new ArrayList<>(unknown));
    }

    private static boolean hasUnusedSubType(final String text) {
        return unusedSubTypes.stream().anyMatch(type -> (" " + text + " ").matches(".* (non-)?" + type + "s?[ ,].*"));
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
            generated.add(grammar.generate(DescriptionGrammar.SEVERAL, random, 4 + i % 5));
        }
        for (final String start : Arrays.asList(DescriptionGrammar.START, DescriptionGrammar.SEVERAL)) {
            for (final Production production : grammar.getReachable(start)) {
                for (int i = 0; i < 40; i++) {
                    generated.add(grammar.generateWith(production, start, random, 3));
                }
            }
        }
        for (final String text : descriptions) {
            for (int i = 0; i < 8; i++) {
                generated.add(replaceWords(grammar, text, random));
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
