package magic.grammar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAbilityStore;
import magic.model.MagicColor;
import magic.model.MagicSubType;
import magic.model.RuleMatch;

/**
 * Grammar for "When/Whenever [event or state], [effect]".
 * <p>
 * Every sentence must have exactly one derivation. Alternatives are kept apart by
 * what they accept and never by their order, so when a new rule makes a sentence
 * ambiguous, narrow the rules involved.
 * <p>
 * Effects are not parsed yet, their text is handed as is to MagicRuleEventAction.
 */
public final class TriggerGrammar {

    private static final String START = "Trigger";

    // Text after the event that has a rule of its own. The effect terminal of the
    // same event excludes it. These go away once effects are part of the grammar.
    private static final Pattern PAID_KICKER = matching("if (it was kicked|its (surge|spectacle) cost was paid), .+");
    // same text as in MagicAbility.LeavesReturnExile
    private static final Pattern RETURN_EXILED = matching(
        "(each player returns|return) (the exiled card(s)? |all cards exiled with it |all cards exiled with SN )?to the battlefield (under (its|their) owner('s|s') control|all cards he or she owns exiled with SN).(\\.)?"
    );
    private static final Pattern SACRIFICE_IT = matching("sacrifice it\\.");

    private static final Grammar GRAMMAR = create();
    private static final EarleyParser PARSER = new EarleyParser(GRAMMAR, START);

    private TriggerGrammar() {}

    /**
     * Returns the only way to read the text, or null if the grammar does not cover it.
     * Throws ScriptParseException if there is more than one way.
     */
    public static Match match(final String text) {
        final List<ParseTree> trees = parse(text);
        if (trees.size() > 1) {
            throw new ScriptParseException("ambiguous trigger \"" + text + "\"\n  " + trees.get(0) + "\n  " + trees.get(1));
        }
        return trees.isEmpty() ? null : new Match(trees.get(0));
    }

    static List<ParseTree> parse(final String text) {
        return PARSER.parse(text);
    }

    static Grammar getGrammar() {
        return GRAMMAR;
    }

    public static final class Match implements RuleMatch {
        private final ParseTree tree;

        private Match(final ParseTree aTree) {
            tree = aTree;
        }

        public MagicAbility getAbility() {
            return (MagicAbility)tree.getProduction().getLabel();
        }

        public void addAbility(final MagicAbilityStore store) {
            getAbility().addAbility(store, this);
        }

        @Override
        public String group() {
            return tree.getText();
        }

        @Override
        public String group(final String name) {
            return tree.capture(name);
        }

        @Override
        public String toString() {
            return tree.toString();
        }
    }

    private static Pattern matching(final String regex) {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
    }

    private static Terminal effect(final Pattern... excluded) {
        final Predicate<String> accepts = text -> Arrays.stream(excluded).noneMatch(p -> p.matcher(text).matches());
        return Terminal.tail(accepts, "draw a card.", "SN deals 1 damage to each creature, then you gain 1 life.");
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

    private static void trigger(final Grammar g, final MagicAbility ability, final String... events) {
        for (final String event : events) {
            sentence(g, ability, event + " , <effect:Effect>");
        }
    }

    private static void sentence(final Grammar g, final MagicAbility ability, final String text) {
        g.labelled(START, ability, "<When> " + text);
    }

    private static Grammar create() {
        final Grammar g = new Grammar();
        vocabulary(g);
        permanents(g);
        spells(g);
        states(g);
        events(g);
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
        g.terminal("Effect", effect());
        g.terminal("EnterEffect", effect(PAID_KICKER));
        g.terminal("LeaveEffect", effect(RETURN_EXILED));
        g.terminal("TargetedEffect", effect(SACRIFICE_IT));
        g.terminal("ReturnExiled", Terminal.tail(
            s -> RETURN_EXILED.matcher(s).matches(), "return the exiled card to the battlefield under its owner's control."
        ));
    }

    private static void permanents(final Grammar g) {
        g.rule("Subject", "sn", "this creature", "<Attached>", "<APermanent>");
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
        g.rule("SpellOrAbility", "<AnySpellOrAbility>", "<SomeSpellOrAbility>");
        g.rule("AnySpellOrAbility", "a spell or ability");
        g.rule("SomeSpellOrAbility", "<An> <SpellCore>", "<An> <SpellCore> <Control>", "a spell or ability <Control>");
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
        trigger(g, MagicAbility.WhenConditionEffect, "<cond:State>");

        // enters and leaves the battlefield
        sentence(g, MagicAbility.EntersEffect, "sn enters the battlefield , <effect:EnterEffect>");
        trigger(g, MagicAbility.EntersKickedEffect, "sn enters the battlefield , if it was kicked");
        trigger(g, MagicAbility.EntersSurgeEffect, "sn enters the battlefield , if its surge cost was paid");
        trigger(g, MagicAbility.EntersSpectacleEffect, "sn enters the battlefield , if its spectacle cost was paid");
        trigger(g, MagicAbility.EntersDiesEffect, "sn enters the battlefield or dies");
        trigger(g, MagicAbility.EntersAttackEffect, "sn enters the battlefield or attacks");
        trigger(g, MagicAbility.HauntAbility, "sn enters the battlefield or the creature it haunts dies");
        trigger(g, MagicAbility.HauntSpell, "the creature sn haunts dies");
        trigger(g, MagicAbility.OtherEntersEffect, "<wordrun:OtherSubject> enters the battlefield");
        g.rule("OtherSubject", "this creature", "<Attached>", "<APermanent>");
        g.rule("ABarePermanent", "<An> <BarePermanent>", "another <BarePermanent>");
        trigger(g, MagicAbility.OtherYouControlEntersEffect, "<wordrun:ABarePermanent> enters the battlefield under your control");
        trigger(g, MagicAbility.OtherOppControlEntersEffect, "<wordrun:ABarePermanent> enters the battlefield under an opponent's control");
        trigger(g, MagicAbility.SelfOrAnotherEntersEffect, "sn or another <wordrun:Permanent> enters the battlefield");
        trigger(g, MagicAbility.SelfOrAnotherYouControlEntersEffect, "sn or another <wordrun:BarePermanent> enters the battlefield under your control");
        sentence(g, MagicAbility.LeavesEffect, "<wordrun:Subject> leaves the battlefield , <effect:LeaveEffect>");
        sentence(g, MagicAbility.LeavesReturnExile, "sn leaves the battlefield , <ReturnExiled>");
        trigger(g, MagicAbility.SelfOrAnotherLeavesEffect, "sn or another <wordrun:Permanent> leaves the battlefield");

        // dies
        g.rule("Dies", "dies", "is put into a graveyard from the battlefield");
        trigger(g, MagicAbility.OtherDiesEffect, "<wordrun:Subject> <Dies>");
        trigger(g, MagicAbility.SelfOrAnotherDiesEffect, "sn or another <wordrun:Permanent> <Dies>");
        sentence(g, MagicAbility.RecoverGraveyard,
            "sn is put into a graveyard from anywhere , its owner shuffles his or her graveyard into his or her library .");
        sentence(g, MagicAbility.GraveyardToLibrary,
            "sn is put into a graveyard from anywhere , shuffle it into its owner's library .");
        g.rule("SacrificedByYou", "sn", "<ABarePermanent>");
        trigger(g, MagicAbility.YouSacrificeEffect, "you sacrifice <wordrun:SacrificedByYou>");
        trigger(g, MagicAbility.PlayerSacrificeEffect, "a player sacrifices <wordrun:APermanent>");

        // combat
        trigger(g, MagicAbility.AnyAttacksEffect, "<wordrun:Subject> attacks");
        trigger(g, MagicAbility.AnyAttacksAloneEffect, "<wordrun:Subject> attacks alone");
        trigger(g, MagicAbility.AnyAttacksYouEffect,
            "<wordrun:Subject> attacks you",
            "<wordrun:Subject> attacks you or a planeswalker you control"
        );
        trigger(g, MagicAbility.AnyAttacksNotBlockedEffect, "<wordrun:Subject> attacks and isn't blocked");
        trigger(g, MagicAbility.CreatureAttacksOrBlocksEffect, "<wordrun:Subject> attacks or blocks");
        trigger(g, MagicAbility.BattalionEffect, "sn and at least two other creatures attack");
        trigger(g, MagicAbility.CreatureBlocksEffect, "<wordrun:Subject> blocks");
        trigger(g, MagicAbility.BlocksCreatureEffect, "sn blocks <wordrun:APermanent>");
        trigger(g, MagicAbility.BecomesBlockedEffect, "<wordrun:Subject> becomes blocked");
        trigger(g, MagicAbility.BecomesBlockedByEffect, "sn becomes blocked by <wordrun:APermanent>");
        trigger(g, MagicAbility.BlocksOrBlockedEffect, "<wordrun:Subject> blocks or becomes blocked");
        trigger(g, MagicAbility.BlocksOrBlockedByEffect, "sn blocks or becomes blocked by <wordrun:APermanent>");
        trigger(g, MagicAbility.BlocksOrBecomesBlockedByOneOrMoreEffect, "sn blocks or becomes blocked by one or more <wordrun:Permanents>");
        trigger(g, MagicAbility.WhenTrigger, "you exert a creature");

        // damage
        g.rule("Combat", "combat");
        g.rule("DamageTarget", "a player", "an opponent", "defending player", "<APermanent>");
        for (final String damage : Arrays.asList("deals damage", "deals <combat:Combat> damage")) {
            trigger(g, MagicAbility.DamageToAny, "<wordrun:Subject> " + damage);
            trigger(g, MagicAbility.DamageToYou, "<wordrun:Subject> " + damage + " to you");
            trigger(g, MagicAbility.DamageToTarget, "<wordrun:Subject> " + damage + " to <wordrun2:DamageTarget>");
        }
        trigger(g, MagicAbility.DealtDamage, "<wordrun:Subject> is dealt damage");

        // permanent changes state
        trigger(g, MagicAbility.AnyTappedEffect, "<wordrun:Subject> becomes tapped");
        trigger(g, MagicAbility.UntappedEffect, "<wordrun:Subject> becomes untapped");
        trigger(g, MagicAbility.WhenOtherFaceUpEffect, "<wordrun:Subject> is turned face up");
        trigger(g, MagicAbility.ExploreTrigger, "<wordrun:Subject> explores");
        trigger(g, MagicAbility.WhenMonstrous, "sn becomes monstrous");
        trigger(g, MagicAbility.WhenRenowned, "sn becomes renowned");
        trigger(g, MagicAbility.WhenExploit, "sn exploits a creature");
        trigger(g, MagicAbility.WhenTransform, "this creature transforms into sn");
        trigger(g, MagicAbility.WhenACounterIsPutOnPermanent, "a <word1:CounterType> counter is put on <wordrun:Subject>");
        trigger(g, MagicAbility.WhenOneOrMoreCountersArePutOnPermanent, "one or more <word1:CounterType> counters are put on <wordrun:Subject>");
        trigger(g, MagicAbility.WhenYouPutOneOrMoreCountersOnPermanent, "you put one or more <word1:CounterType> counters on <wordrun:Subject>");

        // spells and targets
        trigger(g, MagicAbility.YouCastSN, "you cast sn");
        trigger(g, MagicAbility.HeroicEffect, "you cast a spell that targets sn");
        trigger(g, MagicAbility.YouCastSpellEffect, "you cast <An> <wordrun:Spell>");
        trigger(g, MagicAbility.OpponentCastSpellEffect, "an opponent casts <An> <wordrun:Spell>");
        trigger(g, MagicAbility.PlayerCastSpellEffect, "a player casts <An> <wordrun:Spell>");
        trigger(g, MagicAbility.WhenSNTargeted, "sn becomes the target of <wordrun:SomeSpellOrAbility>");
        sentence(g, MagicAbility.WhenSNTargeted, "sn becomes the target of <wordrun:AnySpellOrAbility> , <effect:TargetedEffect>");
        sentence(g, MagicAbility.SacWhenTargeted, "sn becomes the target of a spell or ability , sacrifice it .");
        trigger(g, MagicAbility.WhenYouTargeted, "you become the target of <wordrun:SpellOrAbility>");
        trigger(g, MagicAbility.WhenTargeted, "<wordrun2:OtherSubject> becomes the target of <wordrun:SpellOrAbility>");

        // players
        trigger(g, MagicAbility.WhenGainLife, "you gain life");
        trigger(g, MagicAbility.WhenDrawCard, "you draw a card");
        trigger(g, MagicAbility.WhenOppDrawCard, "an opponent draws a card");
        trigger(g, MagicAbility.WhenPlayerDrawCard, "a player draws a card");
        trigger(g, MagicAbility.CycleEffect, "you cycle sn");
        trigger(g, MagicAbility.CycleOtherEffect, "a player cycles a card");
        trigger(g, MagicAbility.WheneverYouCycleOrDiscard, "you cycle or discard a card", "you cycle or discard another card");
        trigger(g, MagicAbility.WheneverPlayerDiscard, "a player discards a card");
        trigger(g, MagicAbility.WheneverOpponentDiscard, "an opponent discards a card");
        trigger(g, MagicAbility.WhenYouScry, "you scry");
        trigger(g, MagicAbility.WhenYouSurveil, "you surveil");
    }
}
