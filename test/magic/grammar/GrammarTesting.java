package magic.grammar;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import magic.model.MagicAbility;
import magic.model.MagicCardDefinition;
import magic.model.choice.MagicTargetChoice;
import magic.model.event.MagicEventFactory;
import magic.model.event.MagicRuleEventAction;
import magic.utility.FileIO;

/** What the tests of all grammars have in common. */
final class GrammarTesting {

    private static final List<String> AMOUNTS = Arrays.asList("<AmountOrX>", "<Counted>", "<Amounts>");

    static final File SCRIPTS = new File("release/Magarena/scripts");

    /** The regex rules that {@link StaticGrammar} replaces. Which one was used makes no difference, as they all add 0 to the score of the AI. */
    static final Set<MagicAbility> REPLACED = EnumSet.of(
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

    /** The regex rules for the other clauses in {@link StaticGrammar}. */
    static final Set<MagicAbility> CLAUSES = EnumSet.of(
        MagicAbility.LordIs,
        MagicAbility.EntersTapped,
        MagicAbility.EntersTappedUnless,
        MagicAbility.OtherEntersTapped,
        MagicAbility.EntersWithCounter,
        MagicAbility.EntersWithCounterCond,
        MagicAbility.YourCardLessToCast,
        MagicAbility.YourCardMoreToCast,
        MagicAbility.CardMoreToCast,
        MagicAbility.SelfLessToCastEach,
        MagicAbility.SelfLessToCastCond,
        MagicAbility.AlternateCost2,
        MagicAbility.AlternateCostIf,
        MagicAbility.CDAPT,
        MagicAbility.CDAPower,
        MagicAbility.CDAToughness,
        MagicAbility.PreventDamageDealtTo,
        MagicAbility.PreventCombatDamageDealtTo,
        MagicAbility.PreventNonCombatDamageDealtTo,
        MagicAbility.CannotBeBlockedByPermanent2,
        MagicAbility.ControlEnchanted
    );

    private static final Pattern TRIGGER = Pattern.compile("(when|whenever|at) |[I, ]+ \u2014 ", Pattern.CASE_INSENSITIVE);
    private static final Pattern ACTIVATED = Pattern.compile("[^\"\u2018]+: .*");

    // the regex for a name accepts the rest of any sentence
    private static final Pattern MISREAD_NAME = Pattern.compile(" named .* (gets?|is|are|have|has|can't) |permanents? (not )?named .* control");
    private static final List<String> LOCATIONS = Arrays.asList(" from your graveyard", " from your library", " from your hand");

    private static final Pattern QUOTED = Pattern.compile("\"([^\"]+)\"");
    private static final Pattern ABILITY_IN_QUOTES = Pattern.compile("\"[^\"]+\"|\u2018.*?\\.'");

    private GrammarTesting() {}

    /** True if the text starts like a trigger, so it should be one that the grammar covers. */
    static boolean isTrigger(final String text) {
        return TRIGGER.matcher(text).lookingAt();
    }

    /** True if the text has a cost, so it should be an activated ability that the grammar covers. */
    static boolean isActivated(final String text) {
        return ACTIVATED.matcher(text).matches();
    }

    /** The first regex that matches, or null if there is none. */
    static MagicAbility regexRule(final String text) {
        return Arrays.stream(MagicAbility.values()).filter(ability -> ability.matches(text)).findFirst().orElse(null);
    }

    static MagicCardDefinition viaGrammar(final String text) {
        final MagicCardDefinition card = new MagicCardDefinition();
        if (!AbilityGrammar.addAbility(card, text)) {
            throw new IllegalArgumentException("not covered: " + text);
        }
        removeReplaced(card);
        return card;
    }

    /** Which of the replaced rules matched depends on details such as the final period, see REPLACED. */
    static void removeReplaced(final MagicCardDefinition card) {
        try {
            final Field flags = MagicCardDefinition.class.getDeclaredField("abilityFlags");
            flags.setAccessible(true);
            flags.set(card, card.getAbilityFlags().withoutAll(REPLACED));
        } catch (final ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    /** For the regex, whatever comes after "named" is part of the name. */
    static boolean hasMisreadName(final String text) {
        return text.matches("(?i).*\\bnamed [^.\"]* (or an?|blocking|defending|that player|target player|other than) .*");
    }

    /**
     * With SN and RN for "this creature" and "that creature", as the regex only knows those. The grammar has {@link ReferenceResolver}.
     * An ability in quotes is a text of its own, which is left out as nothing in front of it would be renamed.
     */
    static String rename(final String text) {
        final List<String> abilities = new ArrayList<>();
        final StringBuffer outside = new StringBuffer();
        final Matcher ability = ABILITY_IN_QUOTES.matcher(text);
        while (ability.find()) {
            ability.appendReplacement(outside, "@" + abilities.size() + "@");
            abilities.add(ability.group());
        }
        ability.appendTail(outside);
        // there is no card with "that enchantment", which is not renamed
        String renamed = MagicRuleEventAction.renameThisThat(
            MagicAbility.renameThis(outside.toString().replace("that enchantment", "that permanent"))
        );
        for (int i = 0; i < abilities.size(); i++) {
            renamed = renamed.replace("@" + i + "@", abilities.get(i));
        }
        return renamed;
    }

    /** True if the text is a sentence, but it is not clear what it refers to. The regex does not notice that. */
    static boolean isUnclear(final List<ParseTree> trees) {
        return trees.size() == 1 && buildOrNull(() -> ReferenceResolver.resolve(trees)) == null;
    }

    /** Every distinct ability of a card script, without those that are {@link OnlyInGrammar}. */
    static Set<String> loadAbilities() {
        // effects that create tokens load the script of the token
        System.setProperty("magarena.dir", "release");
        final Set<String> abilities = new TreeSet<>();
        for (final File file : SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt"))) {
            for (final String text : FileIO.toProp(file).getProperty("ability", "").split("\\s*;\\s*")) {
                if (!text.isEmpty()) {
                    abilities.add(text);
                }
            }
        }
        abilities.removeAll(OnlyInGrammar.getTexts());
        return abilities;
    }

    static void assertGeneratedHaveOneParse(final String start, final String... testedElsewhere) {
        final Set<Production> parts = AbilityGrammar.getGrammar().getReachable(start);
        for (final String other : testedElsewhere) {
            parts.removeAll(AbilityGrammar.getGrammar().getReachable(other));
        }
        assertGeneratedHaveOneParse(AbilityGrammar.getGrammar(), start, parts, AbilityGrammar::parseUnresolved, text -> {});
    }

    static void assertGeneratedHaveOneParse(
        final Grammar grammar,
        final String start,
        final Function<String, List<ParseTree>> parser,
        final Consumer<String> visitor
    ) {
        assertGeneratedHaveOneParse(grammar, start, grammar.getReachable(start), parser, visitor);
    }

    /**
     * Every distinct effect of a card script, including those of abilities that are given
     * by another ability or effect. Not all of them are given to MagicRuleEventAction like this.
     */
    static Set<String> loadEffects() {
        final Set<String> effects = new TreeSet<>();
        for (final File file : SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt"))) {
            final String effect = FileIO.toProp(file).getProperty("effect");
            if (effect != null && !OnlyInGrammar.getTexts().contains(effect)) {
                addEffect(effect, effects);
            }
        }
        for (final String text : loadAbilities()) {
            addEffectsOfAbility(text, effects);
        }
        return effects;
    }

    /** the names of all tokens, which describe what they are */
    static Set<String> loadTokens() {
        final Set<String> tokens = new TreeSet<>();
        for (final File file : SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt") && name.contains("token"))) {
            tokens.add(FileIO.toProp(file).getProperty("name"));
        }
        return tokens;
    }

    /** Every distinct amount in the abilities and effects of card scripts. */
    static Set<String> loadAmounts() {
        final Set<String> amounts = loadCaptured(tree -> AMOUNTS.contains(tree.getSymbol()));
        // only for an effect that is replaced by one for each player
        amounts.removeIf(text -> text.contains("that player controls"));
        return amounts;
    }

    /** the text of each captured part of an ability or effect of a card script for which the filter is true */
    private static Set<String> loadCaptured(final Predicate<ParseTree> filter) {
        final Set<String> captured = new TreeSet<>();
        for (final String text : loadAbilities()) {
            AbilityGrammar.parse(text).forEach(tree -> addCaptured(tree, filter, captured));
        }
        for (final String text : loadEffects()) {
            for (final ParseTree effect : EffectBuilder.parse(text)) {
                addCaptured(effect, filter, captured);
                EffectBuilder.parseRiders(effect).forEach(trees -> trees.forEach(tree -> addCaptured(tree, filter, captured)));
            }
        }
        return captured;
    }

    /** Every distinct description of a target in the abilities and effects of card scripts. */
    static Set<String> loadDescriptions() {
        final Set<String> captured = loadCaptured(tree -> true);
        addChoices(captured);
        // only part of the description of a card or spell, but the regex knows them without a noun
        captured.removeAll(Arrays.asList("instant", "sorcery", "blue and/or black"));
        final Set<String> descriptions = new TreeSet<>();
        for (final String text : captured) {
            final String description = text.replaceFirst("(?i)^((another|two|up to [a-z]+) )?target |^(twice )?the number of ", "");
            if (MISREAD_NAME.matcher(description).find()) {
                continue;
            }
            // for some the rule adds where the cards are
            final String withCards = description.replaceFirst("\\bspell(s?)$", "card$1");
            final boolean isWithoutLocation = withCards.matches(".*\\bcards?\\b.*") && !withCards.matches(".* (from|in) .*");
            for (final String location : isWithoutLocation ? LOCATIONS : Collections.<String>emptyList()) {
                if (buildOrNull(() -> RulesText.REGEX.targets(withCards + location)) != null) {
                    descriptions.add(withCards + location);
                }
            }
            if (buildOrNull(() -> RulesText.REGEX.targets(description)) != null) {
                descriptions.add(description);
            }
            // for a cost the rule adds this, but not all of them are still a sentence
            final String controlled = description + " you control";
            if (TargetBuilder.parse(controlled).size() == 1 && buildOrNull(() -> RulesText.REGEX.targets(controlled)) != null) {
                descriptions.add(controlled);
            }
        }
        return descriptions;
    }

    /** those in code, not all of which are used in the rules text of a card as well */
    private static void addChoices(final Set<String> captured) {
        try {
            for (final Field field : MagicTargetChoice.class.getFields()) {
                if (field.getType() == MagicTargetChoice.class) {
                    captured.add(((MagicTargetChoice)field.get(null)).getTargetDescription());
                }
            }
        } catch (final IllegalAccessException ex) {
            throw new AssertionError(ex);
        }
        captured.addAll(ScriptTexts.load().get(ScriptTexts.Kind.Target));
    }

    private static void addCaptured(final ParseTree tree, final Predicate<ParseTree> filter, final Set<String> captured) {
        for (final ParseTree child : tree.children().values()) {
            if (filter.test(child)) {
                captured.add(child.getText());
            }
            addCaptured(child, filter, captured);
        }
    }

    private static void addEffect(final String text, final Set<String> effects) {
        // only some triggers replace the text by its versions
        effects.add(MagicRuleEventAction.renameThisThat(text));
        for (final String version : MagicEventFactory.getVersions(text)) {
            effects.add(MagicRuleEventAction.renameThisThat(version));
        }
        addQuoted(text, effects);
    }

    private static void addQuoted(final String text, final Set<String> effects) {
        final Matcher quoted = QUOTED.matcher(text);
        while (quoted.find()) {
            addEffectsOfAbility(MagicAbility.renameThis(quoted.group(1)), effects);
        }
    }

    private static void addEffectsOfAbility(final String text, final Set<String> effects) {
        final List<ParseTree> trees = AbilityGrammar.parse(text);
        if (trees.isEmpty()) {
            // an ability inside of an effect may be one that the game does not have
            return;
        }
        final ParseTree ability = trees.get(0).child("ability");
        final ParseTree statement = ability.child("statement");
        final String effect = (statement != null ? statement : ability).capture("effect");
        if (effect != null) {
            addEffect(effect, effects);
        } else {
            addQuoted(text, effects);
        }
    }

    /**
     * Looks for ambiguity that no card shows yet, with a fixed seed to be repeatable.
     * The text can be from a part of the grammar, but is parsed as any ability.
     * Also fails if one of the parts was never used.
     */
    static void assertGeneratedHaveOneParse(
        final Grammar grammar,
        final String start,
        final Set<Production> parts,
        final Function<String, List<ParseTree>> parser,
        final Consumer<String> visitor
    ) {
        final Random random = new Random(1);
        final Set<Production> unused = new HashSet<>(parts);
        final List<String> failures = new ArrayList<>();
        final List<String> texts = new ArrayList<>();
        for (int i = 0; i < 30000; i++) {
            texts.add(grammar.generate(start, random));
        }
        for (final Production production : parts) {
            texts.add(grammar.generateWith(production, start, random, 5));
        }
        final List<List<ParseTree>> parsed = texts.parallelStream().map(parser).collect(Collectors.toList());
        for (int i = 0; i < texts.size(); i++) {
            final String text = texts.get(i);
            final List<ParseTree> trees = parsed.get(i);
            if (trees.size() != 1) {
                failures.add(text + "\n    " + trees);
            } else {
                final Set<Production> used = new HashSet<>();
                trees.get(0).collectProductions(used);
                unused.removeAll(used);
                visitor.accept(text);
            }
        }
        assertNone("not unique", failures);
        assertTrue("never generated: " + unused, unused.isEmpty());
    }

    /** All abilities that rules of the grammar are labelled with, except for those that can only be in an effect. */
    static Set<MagicAbility> labels(final Grammar grammar, final String start) {
        final Set<Production> parts = new HashSet<>();
        addParts(grammar, "<" + start + ">", parts);
        final Set<MagicAbility> labels = EnumSet.noneOf(MagicAbility.class);
        for (final Production production : parts) {
            if (production.getLabel() instanceof MagicAbility) {
                labels.add((MagicAbility)production.getLabel());
            }
        }
        return labels;
    }

    private static void addParts(final Grammar grammar, final String symbol, final Set<Production> parts) {
        for (final Production production : grammar.getProductions(symbol)) {
            if (!symbol.equals("<" + EffectGrammar.WITH_RIDERS + ">") && parts.add(production)) {
                production.getRhs().forEach(part -> addParts(grammar, part, parts));
            }
        }
    }

    static <T> T buildOrNull(final Supplier<T> builder) {
        try {
            return builder.get();
        } catch (final RuntimeException ex) {
            return null;
        }
    }

    /** Runs the code as the game would if it used the given parser. */
    static <T> T with(final RulesParser parser, final Callable<T> code) {
        final RulesParser before = RulesText.parser();
        RulesText.setParser(parser);
        try {
            return code.call();
        } catch (final RuntimeException ex) {
            throw ex;
        } catch (final Exception ex) {
            throw new RuntimeException(ex);
        } finally {
            RulesText.setParser(before);
        }
    }

    static void assertNone(final String problem, final List<String> texts) {
        assertTrue(
            texts.size() + " " + problem + ":\n  " + String.join("\n  ", texts.subList(0, Math.min(60, texts.size()))),
            texts.isEmpty()
        );
    }
}
