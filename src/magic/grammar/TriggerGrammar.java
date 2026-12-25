package magic.grammar;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAbilityStore;

/**
 * Grammar for "When/Whenever [event or state], [effect]" and "At [time], [effect]".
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

    private static final Pattern TRIGGER = Pattern.compile("(when|whenever|at) ", Pattern.CASE_INSENSITIVE);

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

    /** True if the text starts like a trigger, so it should be one that the grammar covers. */
    static boolean isTrigger(final String text) {
        return TRIGGER.matcher(text).lookingAt();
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

    private static Grammar create() {
        final Grammar g = new Grammar();
        CommonRules.addTo(g);
        ConditionGrammar.addTo(g);
        g.terminal("When", CommonRules.words("when", "whenever"));
        spells(g);
        events(g);
        verbs(g);
        actions(g);
        times(g);
        g.rule(START,
            "<When> <event:Event> , <effect:ConditionalEffect>",
            "<When> <event:Event> , if <paid:Paid> , <effect:Effect>",
            "at <time:Time> , <effect:ConditionalEffect>"
        );
        g.rule("ConditionalEffect", "<Effect>", "if <Conditions> , <Effect>");
        // effects are not part of the grammar yet, only a condition in front of them is
        g.terminal("Effect", Terminal.tail(
            s -> !s.toLowerCase(Locale.ENGLISH).startsWith("if "),
            "draw a card.", "SN deals 1 damage to each creature, then you gain 1 life."
        ));
        g.labelled("Paid", MagicAbility.EntersKickedEffect, "it was kicked");
        g.labelled("Paid", MagicAbility.EntersSurgeEffect, "its surge cost was paid");
        g.labelled("Paid", MagicAbility.EntersSpectacleEffect, "its spectacle cost was paid");
        return g.validate();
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

    private static void events(final Grammar g) {
        g.labelled("Subject", TriggerBuilder.Subject.Self, "sn");
        g.labelled("Subject", TriggerBuilder.Subject.SelfOrAnother, "sn or another <another:Permanent>");
        g.labelled("Subject", TriggerBuilder.Subject.Other, "<OtherPermanent>");
        g.rule("Event", "<subject:Subject> <verb:Verb>", "<subject:Subject> <verb:Verb> or <verb2:Verb>");
        g.labelled("Event", TriggerBuilder.Player.You, "you <action:YouDo>");
        g.labelled("Event", TriggerBuilder.Player.Opponent, "an opponent <action:PlayerDoes>");
        g.labelled("Event", TriggerBuilder.Player.Any, "a player <action:PlayerDoes>");
        g.labelled("Event", MagicAbility.WhenConditionEffect, "<cond:Condition>");

        g.labelled("Event", MagicAbility.WhenACounterIsPutOnPermanent, "a <word1:CounterType> counter is put on <wordrun:SinglePermanent>");
        g.labelled("Event", MagicAbility.WhenOneOrMoreCountersArePutOnPermanent, "one or more <word1:CounterType> counters are put on <wordrun:SinglePermanent>");
        g.labelled("Event", MagicAbility.BattalionEffect, "sn and at least two other creatures attack");
        g.labelled("Event", MagicAbility.WhenTransform, "this creature transforms into sn");
        g.labelled("Event", MagicAbility.HauntAbility, "sn enters the battlefield or the creature it haunts dies");
        g.labelled("Event", MagicAbility.HauntSpell, "the creature sn haunts dies");
    }

    private static void times(final Grammar g) {
        g.rule("Time", "the beginning of <whose:Whose> <step:Step>");
        g.labelled("Time", MagicAbility.EndStepEffect, "the beginning of the end step");
        g.labelled("Time", MagicAbility.BeginCombatEffect, "the beginning of combat on your turn");
        g.labelled("Time", MagicAbility.EndCombatEffect, "end of combat");
        g.labelled("Whose", TriggerBuilder.Player.You, "your");
        g.labelled("Whose", TriggerBuilder.Player.Opponent, "each opponent's");
        g.labelled("Whose", TriggerBuilder.Player.Opponent, "each other player's");
        g.labelled("Whose", TriggerBuilder.Player.Any, "each player's");
        g.labelled("Whose", TriggerBuilder.Player.Any, "each");
        g.labelled("Step", TriggerBuilder.Step.Upkeep, "upkeep");
        g.labelled("Step", TriggerBuilder.Step.DrawStep, "draw step");
        g.labelled("Step", TriggerBuilder.Step.EndStep, "end step");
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
