package magic.grammar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAbilityStore;
import magic.model.MagicColor;
import magic.model.MagicSubType;

/**
 * Grammar for "When/Whenever [event or state], [effect]".
 * <p>
 * This only describes the sentence, {@link TriggerBuilder} decides what it means.
 * <p>
 * Every sentence must have exactly one derivation. Alternatives are kept apart by
 * what they accept and never by their order, so when a new rule makes a sentence
 * ambiguous, narrow the rules involved.
 * <p>
 * Effects are not parsed yet, their text is handed as is to MagicRuleEventAction.
 */
public final class TriggerGrammar {

    private static final String START = "Trigger";

    // Effects are not part of the grammar yet, so keep them apart from the conditions that are.
    private static final Pattern PAID = Pattern.compile(
        "if (it was kicked|its (surge|spectacle) cost was paid), .+", Pattern.CASE_INSENSITIVE
    );

    private static final Grammar GRAMMAR = create();
    private static final EarleyParser PARSER = new EarleyParser(GRAMMAR, START);

    private TriggerGrammar() {}

    /**
     * Returns the only way to read the text, or null if there is no ability for it.
     * Throws ScriptParseException if there is more than one way.
     */
    public static Match match(final String text) {
        final List<ParseTree> trees = parse(text);
        if (trees.size() > 1) {
            throw new ScriptParseException("ambiguous trigger \"" + text + "\"\n  " + trees.get(0) + "\n  " + trees.get(1));
        }
        final List<TriggerBuilder.Part> parts = trees.isEmpty() ?
            Collections.<TriggerBuilder.Part>emptyList() :
            TriggerBuilder.build(trees.get(0));
        return parts.isEmpty() ? null : new Match(parts);
    }

    static List<ParseTree> parse(final String text) {
        return PARSER.parse(text);
    }

    static Grammar getGrammar() {
        return GRAMMAR;
    }

    public static final class Match {
        private final List<TriggerBuilder.Part> parts;

        private Match(final List<TriggerBuilder.Part> aParts) {
            parts = aParts;
        }

        List<TriggerBuilder.Part> getParts() {
            return parts;
        }

        public void addAbility(final MagicAbilityStore store) {
            for (final TriggerBuilder.Part part : parts) {
                part.addAbility(store);
            }
        }
    }

    private static Terminal words(final String... words) {
        return Terminal.words(Arrays.asList(words));
    }

    private static List<String> subTypes() {
        final List<String> names = new ArrayList<>();
        for (final MagicSubType subType : MagicSubType.values()) {
            names.add(subType.toString());
        }
        return names;
    }

    private static List<String> colors(final String prefix) {
        final List<String> names = new ArrayList<>();
        for (final MagicColor color : MagicColor.values()) {
            names.add(prefix + color.getName());
        }
        return names;
    }

    private static List<String> prefixed(final String prefix, final List<String> words) {
        final List<String> names = new ArrayList<>();
        for (final String word : words) {
            names.add(prefix + word);
        }
        return names;
    }

    private static List<String> plurals(final List<String> singulars) {
        final List<String> names = new ArrayList<>();
        for (final String word : singulars) {
            if (word.endsWith("s")) {
                names.add(word);
            } else if (word.matches("Dwarf|Elf|Wolf|Werewolf")) {
                names.add(word.substring(0, word.length() - 1) + "ves");
            } else if (word.matches("Ally|Mercenary")) {
                names.add(word.substring(0, word.length() - 1) + "ies");
            } else {
                names.add(word + "s");
            }
        }
        return names;
    }

    private static Grammar create() {
        final Grammar g = new Grammar();
        vocabulary(g);
        permanents(g);
        spells(g);
        states(g);
        events(g);
        verbs(g);
        actions(g);
        g.rule(START,
            "<When> <event:Event> , <effect:Effect>",
            "<When> <event:Event> , <paid:Paid> , <effect:Effect>"
        );
        g.labelled("Paid", MagicAbility.EntersKickedEffect, "if it was kicked");
        g.labelled("Paid", MagicAbility.EntersSurgeEffect, "if its surge cost was paid");
        g.labelled("Paid", MagicAbility.EntersSpectacleEffect, "if its spectacle cost was paid");
        return g.validate();
    }

    private static void vocabulary(final Grammar g) {
        final List<String> types = Arrays.asList("artifact", "creature", "enchantment", "land", "planeswalker");
        g.terminal("When", words("when", "whenever"));
        g.terminal("An", words("a", "an"));
        g.terminal("Color", Terminal.words(colors("")));
        g.terminal("NonColor", Terminal.words(colors("non")));
        g.terminal("SubType", Terminal.words(subTypes()));
        g.terminal("SubTypes", Terminal.words(plurals(subTypes())));
        g.terminal("NonSubType", Terminal.words(prefixed("non-", subTypes())));
        g.terminal("PermanentType", Terminal.words(types));
        g.terminal("PermanentTypes", Terminal.words(plurals(types)));
        g.terminal("NonPermanentType", Terminal.words(prefixed("non", types)));
        g.terminal("SpellType", words("instant", "sorcery"));
        g.terminal("Quality", words("legendary", "snow", "multicolored", "colorless"));
        g.terminal("Status", words("nontoken", "face-down", "equipped", "enchanted"));
        g.terminal("Keyword", words(
            "flying", "trample", "infect", "shadow", "defender", "haste", "vigilance", "reach",
            "deathtouch", "lifelink", "menace", "hexproof", "indestructible", "horsemanship", "fear"
        ));
        g.terminal("Number", Terminal.token(s -> s.matches("[0-9]+"), "0", "3", "20"));
        g.terminal("Count", words("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "twenty"));
        g.terminal("CounterType", Terminal.token(
            s -> s.matches("[+-][0-9]+/[+-][0-9]+|[a-z]+"), "+1/+1", "-1/-1", "ice", "loyalty"
        ));
        g.terminal("Pronoun", words("it", "him", "her"));
        g.terminal("Effect", Terminal.tail(
            s -> !PAID.matcher(s).matches(), "draw a card.", "SN deals 1 damage to each creature, then you gain 1 life."
        ));
    }

    private static void permanents(final Grammar g) {
        g.labelled("Subject", TriggerBuilder.Subject.Self, "sn");
        g.labelled("Subject", TriggerBuilder.Subject.SelfOrAnother, "sn or another <another:Permanent>");
        g.labelled("Subject", TriggerBuilder.Subject.Other, "<OtherPermanent>");
        g.rule("OtherPermanent", "this creature", "<Attached>", "<APermanent>");
        g.rule("SinglePermanent", "sn", "<OtherPermanent>");
        g.rule("Attached", "equipped creature", "enchanted <PermanentNoun>");
        g.rule("APermanent", "<An> <Permanent>", "another <Permanent>");

        // "you control" may come before or after the other qualifier
        g.rule("Permanent",
            "<BarePermanent>",
            "<PermanentCores> <Control>",
            "<PermanentCores> <Control> <PermanentQualifier>",
            "<PermanentCores> <PermanentQualifier> <Control>"
        );
        g.rule("BarePermanent", "<PermanentCores>", "<PermanentCores> <PermanentQualifier>");
        // the only place where nouns are joined, so "Wolf or Werewolf" is always two whole descriptions
        g.rule("PermanentCores", "<PermanentCore>", "<PermanentCore> or <PermanentCore>");
        g.rule("PermanentCore", "<PermanentHead>", "<PermanentAdjectives> <PermanentHead>");
        g.rule("PermanentHead", "<PermanentNoun>", "<SubType>", "<PermanentType> token", "<SubType> token");
        g.rule("PermanentNoun", "permanent", "<PermanentType>");
        g.rule("PermanentAdjectives", "<PermanentAdjective>", "<PermanentAdjectives> <PermanentAdjective>");
        g.rule("PermanentAdjective",
            "<Color>", "<Color> or <Color>", "<NonColor>", "<SubType>", "<NonSubType>",
            "<PermanentType>", "<NonPermanentType>", "<Quality>", "<Status>"
        );
        g.rule("PermanentQualifier",
            "with power <Number> <Bound>",
            "with toughness <Number> <Bound>",
            "with converted mana cost <Number> <Bound>",
            "with <Keyword>",
            "without <Keyword>",
            "with a <CounterType> counter on it"
        );
        g.rule("Control", "you control", "an opponent controls");
        g.rule("Bound", "or less", "or greater");

        g.rule("Permanents",
            "<PermanentsHead>",
            "<PermanentAdjectives> <PermanentsHead>",
            "<Color> and/or <Color> <PermanentsHead>"
        );
        g.rule("PermanentsHead", "permanents", "<PermanentTypes>", "<SubTypes>");
    }

    private static void spells(final Grammar g) {
        g.rule("Spell", "<SpellCore>", "<SpellCore> <SpellQualifier>");
        g.rule("SpellCore", "spell", "<SpellAdjectives> spell");
        g.rule("SpellAdjectives", "<SpellAdjective>", "<SpellAdjectives> <SpellAdjective>");
        g.rule("SpellAdjective",
            "<SpellQuality>",
            "<SpellQuality> or <SpellQuality>",
            "<SpellQuality> , <SpellSeries>"
        );
        g.rule("SpellSeries", "<SpellQuality> , or <SpellQuality>", "<SpellQuality> , <SpellSeries>");
        g.rule("SpellQuality",
            "<Color>", "<NonColor>", "<SubType>", "<PermanentType>", "<NonPermanentType>", "<SpellType>", "<Quality>", "historic"
        );
        g.rule("SpellQualifier",
            "with converted mana cost <Number> <Bound>",
            "with <Keyword>",
            "during your turn"
        );
        g.rule("SpellOrAbility", "<An> <SpellCore>", "<An> <SpellCore> <Control>", "a spell or ability", "a spell or ability <Control>");
    }

    // something that is true for a while, unlike an event that happens at one moment
    private static void states(final Grammar g) {
        g.rule("State",
            "sn has <Keyword>",
            "sn has no <CounterType> counters on <Pronoun>",
            "sn has <Count> <CountBound> <CounterType> counters on <Pronoun>",
            "there are <Count> <CountBound> <CounterType> counters on sn",
            "there are no <Permanents> on the battlefield",
            "no <Permanents> are on the battlefield",
            "you have <Number> <LifeBound> life",
            "an opponent has <Number> <LifeBound> life",
            "a player has no cards in hand",
            "you control no <Permanents>",
            "you control no other <Permanents>",
            "you control <Count> or more <Permanents>",
            "you control <An> <BarePermanent>",
            "an opponent controls <An> <BarePermanent>"
        );
        g.rule("CountBound", "or more", "or fewer");
        g.rule("LifeBound", "or more", "or less");
    }

    private static void events(final Grammar g) {
        g.rule("Event", "<subject:Subject> <verb:Verb>", "<subject:Subject> <verb:Verb> or <verb2:Verb>");
        g.labelled("Event", TriggerBuilder.Player.You, "you <action:YouDo>");
        g.labelled("Event", TriggerBuilder.Player.Opponent, "an opponent <action:PlayerDoes>");
        g.labelled("Event", TriggerBuilder.Player.Any, "a player <action:PlayerDoes>");
        g.labelled("Event", MagicAbility.WhenConditionEffect, "<cond:State>");

        g.labelled("Event", MagicAbility.WhenACounterIsPutOnPermanent, "a <word1:CounterType> counter is put on <wordrun:SinglePermanent>");
        g.labelled("Event", MagicAbility.WhenOneOrMoreCountersArePutOnPermanent, "one or more <word1:CounterType> counters are put on <wordrun:SinglePermanent>");
        g.labelled("Event", MagicAbility.BattalionEffect, "sn and at least two other creatures attack");
        g.labelled("Event", MagicAbility.WhenTransform, "this creature transforms into sn");
        g.labelled("Event", MagicAbility.HauntAbility, "sn enters the battlefield or the creature it haunts dies");
        g.labelled("Event", MagicAbility.HauntSpell, "the creature sn haunts dies");
    }

    private static void verb(final Grammar g, final TriggerBuilder.Verb verb, final String... alternatives) {
        for (final String alternative : alternatives) {
            g.labelled("Verb", verb, alternative);
        }
    }

    private static void verbs(final Grammar g) {
        verb(g, TriggerBuilder.Verb.Enters, "enters the battlefield");
        verb(g, TriggerBuilder.Verb.EntersUnderYourControl, "enters the battlefield under your control");
        verb(g, TriggerBuilder.Verb.EntersUnderOpponentsControl, "enters the battlefield under an opponent's control");
        verb(g, TriggerBuilder.Verb.Leaves, "leaves the battlefield");
        verb(g, TriggerBuilder.Verb.Dies, "dies", "is put into a graveyard from the battlefield");
        verb(g, TriggerBuilder.Verb.PutIntoGraveyardFromAnywhere, "is put into a graveyard from anywhere");

        verb(g, TriggerBuilder.Verb.Attacks, "attacks");
        verb(g, TriggerBuilder.Verb.AttacksAlone, "attacks alone");
        verb(g, TriggerBuilder.Verb.AttacksYou, "attacks you", "attacks you or a planeswalker you control");
        verb(g, TriggerBuilder.Verb.AttacksAndIsNotBlocked, "attacks and isn't blocked");
        verb(g, TriggerBuilder.Verb.Blocks, "blocks");
        verb(g, TriggerBuilder.Verb.BlocksPermanent, "blocks <wordrun:APermanent>");
        verb(g, TriggerBuilder.Verb.BecomesBlocked, "becomes blocked");
        verb(g, TriggerBuilder.Verb.BecomesBlockedBy, "becomes blocked by <wordrun:APermanent>");
        verb(g, TriggerBuilder.Verb.BecomesBlockedByOneOrMore, "becomes blocked by one or more <wordrun:Permanents>");

        g.rule("Combat", "combat");
        g.rule("DamageTarget", "a player", "an opponent", "defending player", "<APermanent>");
        verb(g, TriggerBuilder.Verb.DealsDamage, "deals damage", "deals <combat:Combat> damage");
        verb(g, TriggerBuilder.Verb.DealsDamageToYou, "deals damage to you", "deals <combat:Combat> damage to you");
        verb(g, TriggerBuilder.Verb.DealsDamageToTarget,
            "deals damage to <wordrun2:DamageTarget>",
            "deals <combat:Combat> damage to <wordrun2:DamageTarget>"
        );
        verb(g, TriggerBuilder.Verb.IsDealtDamage, "is dealt damage");

        verb(g, TriggerBuilder.Verb.BecomesTapped, "becomes tapped");
        verb(g, TriggerBuilder.Verb.BecomesUntapped, "becomes untapped");
        verb(g, TriggerBuilder.Verb.BecomesTarget, "becomes the target of <wordrun:SpellOrAbility>");
        verb(g, TriggerBuilder.Verb.BecomesMonstrous, "becomes monstrous");
        verb(g, TriggerBuilder.Verb.BecomesRenowned, "becomes renowned");
        verb(g, TriggerBuilder.Verb.IsTurnedFaceUp, "is turned face up");
        verb(g, TriggerBuilder.Verb.Explores, "explores");
        verb(g, TriggerBuilder.Verb.Exploits, "exploits a creature");
    }

    /** the same action as in "you draw a card" and "a player draws a card" */
    private static void action(final Grammar g, final TriggerBuilder.Action action, final String you, final String player, final String... objects) {
        for (final String object : objects) {
            g.labelled("YouDo", action, you + " " + object);
            g.labelled("PlayerDoes", action, player + " " + object);
        }
    }

    private static void actions(final Grammar g) {
        action(g, TriggerBuilder.Action.CastsSelf, "cast", "casts", "sn");
        action(g, TriggerBuilder.Action.CastsSpellThatTargetsSelf, "cast", "casts", "a spell that targets sn");
        action(g, TriggerBuilder.Action.CastsSpell, "cast", "casts", "<An> <wordrun:Spell>");
        action(g, TriggerBuilder.Action.Sacrifices, "sacrifice", "sacrifices", "<wordrun:SinglePermanent>");
        action(g, TriggerBuilder.Action.GainsLife, "gain", "gains", "life");
        action(g, TriggerBuilder.Action.Draws, "draw", "draws", "a card");
        action(g, TriggerBuilder.Action.CyclesSelf, "cycle", "cycles", "sn");
        action(g, TriggerBuilder.Action.Cycles, "cycle", "cycles", "a card");
        action(g, TriggerBuilder.Action.Discards, "discard", "discards", "a card");
        action(g, TriggerBuilder.Action.CyclesOrDiscards, "cycle or discard", "cycles or discards", "a card", "another card");
        action(g, TriggerBuilder.Action.Scries, "scry", "scries", "");
        action(g, TriggerBuilder.Action.Surveils, "surveil", "surveils", "");
        action(g, TriggerBuilder.Action.Exerts, "exert", "exerts", "a creature");
        action(g, TriggerBuilder.Action.PutsCounters, "put", "puts", "one or more <word1:CounterType> counters on <wordrun:SinglePermanent>");
        action(g, TriggerBuilder.Action.BecomesTarget, "become", "becomes", "the target of <wordrun:SpellOrAbility>");
    }
}
