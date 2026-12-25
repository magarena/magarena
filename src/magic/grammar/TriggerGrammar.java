package magic.grammar;

import java.util.Locale;

import magic.model.MagicAbility;

/**
 * Grammar for "When/Whenever [event or state], [effect]", "At [time], [effect]"
 * and "[chapters of a saga] \u2014 [effect]".
 * <p>
 * This only describes the sentence, {@link TriggerBuilder} decides what it means.
 * <p>
 * The effect is a sentence of its own, see {@link EffectBuilder}.
 */
final class TriggerGrammar {

    static final String ABILITY_EFFECT = "AbilityEffect";

    private TriggerGrammar() {}

    /** Adds "Trigger". */
    static void addTo(final Grammar g) {
        g.terminal("When", CommonRules.words("when", "whenever"));
        spells(g);
        events(g);
        verbs(g);
        actions(g);
        times(g);
        effects(g);
        g.rule("Trigger",
            "<When> <event:Event> , <effect:ConditionalEffect>",
            "<When> <event:Event> , if <paid:Paid> , <effect:TriggerEffect>",
            "at <time:Time> , <effect:ConditionalEffect>",
            "<chapters:Chapters> \u2014 <effect:ConditionalEffect>"
        );
        g.terminal("Chapter", CommonRules.words("i", "ii", "iii"));
        g.rule("Chapters", "<Chapter>", "<Chapters> , <Chapter>");
        g.rule("ConditionalEffect", "<TriggerEffect>", "if <Conditions> , <TriggerEffect>");
        // the effect is a sentence of its own, only a condition in front of it is read here
        g.terminal("TriggerEffect", Terminal.tail(
            s -> !s.toLowerCase(Locale.ENGLISH).startsWith("if "),
            "draw a card.", "SN deals 1 damage to each creature, then you gain 1 life."
        ));
        g.labelled("Paid", MagicAbility.EntersKickedEffect, "it was kicked");
        g.labelled("Paid", MagicAbility.EntersSurgeEffect, "its surge cost was paid");
        g.labelled("Paid", MagicAbility.EntersSpectacleEffect, "its spectacle cost was paid");
    }

    /** Effects that are part of an ability of their own if they follow a certain event or time, see TriggerBuilder. */
    private static void effects(final Grammar g) {
        g.labelled(ABILITY_EFFECT, MagicAbility.LeavesReturnExile, "return <ExiledWithIt> to the battlefield under <ExiledOwners> control .");
        g.labelled(ABILITY_EFFECT, MagicAbility.LeavesReturnExile,
            "each player returns to the battlefield all cards he or she owns exiled with sn ."
        );
        g.rule("ExiledOwners", "its owner's", "their owner's", "their owners'");
        g.rule("ExiledWithIt", "the exiled card", "the exiled cards", "all cards exiled with it", "all cards exiled with sn");
        g.labelled(ABILITY_EFFECT, MagicAbility.RecoverGraveyard, "its owner shuffles his or her graveyard into his or her library .");
        g.labelled(ABILITY_EFFECT, MagicAbility.GraveyardToLibrary, "shuffle it into its owner's library .");
        g.labelled(ABILITY_EFFECT, MagicAbility.Kinship,
            "you may look at the top card of your library . if it shares a creature type with sn , you may reveal it . if you do , <effect:TriggerEffect>"
        );
    }

    private static void spells(final Grammar g) {
        g.rule("Spell", "<SpellCore>", "<SpellCore> <SpellQualifier>");
        g.rule("SpellCore", "<head:SpellWord>", "<adjectives:SpellAdjectives> <head:SpellWord>");
        g.terminal("SpellWord", CommonRules.words("spell"));
        g.rule("SpellAdjectives", "<is:SpellAdjective>", "<others:SpellAdjectives> <is:SpellAdjective>");
        g.rule("SpellAdjective", "<is:SpellQuality>");
        g.labelled("SpellAdjective", Quality.EITHER, "<is:SpellQuality> or <or:SpellQuality>");
        g.labelled("SpellAdjective", Quality.EITHER, "<is:SpellQuality> , <or:SpellSeries>");
        g.labelled("SpellSeries", Quality.EITHER, "<is:SpellQuality> , or <or:SpellQuality>");
        g.labelled("SpellSeries", Quality.EITHER, "<is:SpellQuality> or <or:SpellQuality>");
        g.labelled("SpellSeries", Quality.EITHER, "<is:SpellQuality> , <or:SpellSeries>");
        g.rule("SpellQuality",
            "<is:Color>", "<is:NonColor>", "<is:SubType>", "<is:NonSubType>",
            "<is:PermanentType>", "<is:NonPermanentType>", "<is:SpellType>", "<is:Quality>", "historic"
        );
        g.labelled("SpellQualifier", Quality.MANA_COST, "with converted mana cost <number:Number> <bound:Bound>");
        g.labelled("SpellQualifier", Quality.WITH, "with <keyword:Keyword>");
        g.labelled("SpellQualifier", Quality.YOUR_TURN, "during your turn");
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
