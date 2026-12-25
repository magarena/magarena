package magic.grammar;

import magic.model.event.MagicRuleEventAction;

/**
 * Grammar for what a spell or ability does, labelled with the action it stands for.
 * <p>
 * An effect may have a condition, and be optional or have a cost, no matter which action it is.
 * <p>
 * Only covers some of the actions. The parts of {@link AbilityGrammar} that end with an
 * effect do not look into it yet.
 * <p>
 * The text is that of MagicRuleEventAction.renameThisThat, in which RN stands for "that creature" or "that player".
 */
final class EffectGrammar {

    static final String START = "EffectSentence";

    private EffectGrammar() {}

    /** Adds "EffectSentence". Needs {@link StaticGrammar} for groups of permanents and amounts. */
    static void addTo(final Grammar g) {
        g.rule(START, "<main:WholeEffect>", "if <condition:Conditions> , <main:WholeEffect>");
        g.rule("WholeEffect", "<effect:EndedEffect>");
        g.labelled("WholeEffect", MagicRuleEventAction.OptionalEffect, "you may <effect:MayEffect>");
        g.labelled("WholeEffect", MagicRuleEventAction.MayPayEffect, "you may <cost:Cost> . if you do , <effect:EndedEffect>");
        g.labelled("WholeEffect", MagicRuleEventAction.MayPayPenalty, "you may <cost:Cost> . if you don't , <effect:EndedEffect>");
        g.labelled("WholeEffect", MagicRuleEventAction.MustPayEffect, "<cost:Cost> . if you do , <effect:EndedEffect>");
        g.labelled("WholeEffect", MagicRuleEventAction.MustPayPenalty, "<cost:Cost> . if you can't , <effect:EndedEffect>");
        g.labelled("WholeEffect", MagicRuleEventAction.UnlessYou, "<wordrun:UnendedEffect> unless you <cost:EndedCost>");
        g.rule("MayEffect", "<ended:EndedEffect>", "have <ended:EndedEffect>");
        g.rule("EndedEffect", "<action:Effect>", "<action:Effect> .", "<action:Effect> ,");
        g.rule("UnendedEffect", "<action:Effect>");
        g.rule("EndedCost", "<cost:Cost>", "<cost:Cost> .");
        players(g);
        permanents(g);
        targets(g);

        forPlayers(g, MagicRuleEventAction.Draw, "draw", "draws", "<what:CardsToDraw>");
        forPlayers(g, MagicRuleEventAction.GainLife, "gain", "gains", "<what:Life>");
        forPlayers(g, MagicRuleEventAction.LoseLife, "lose", "loses", "<what:Life>");
        amounts(g);

        g.terminal("Deal", CommonRules.words("deal", "deals"));
        effect(g, MagicRuleEventAction.DamageGroup, "<it:SelfOrThat> <Deal> <amount:AmountOrX> damage to <targets:Damaged>");

        effect(g, MagicRuleEventAction.Destroy, "destroy <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.Destroy, "destroy <permanents:AffectedPermanents> . <noregen:NoRegeneration>");
        g.rule("NoRegeneration", "they can't be regenerated", "it can't be regenerated", "that creature can't be regenerated");
        effect(g, MagicRuleEventAction.Tap, "tap <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.Untap, "untap <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.Regenerate, "regenerate <permanents:AffectedPermanents>");
    }

    private static void effect(final Grammar g, final MagicRuleEventAction action, final String alternative) {
        g.labelled("Effect", action, alternative);
    }

    /** What you do is also written without "you". */
    private static void forPlayers(final Grammar g, final MagicRuleEventAction action, final String you, final String player, final String what) {
        effect(g, action, you + " " + what);
        // either form of the verb is used after "have", as in "you may have target player lose 1 life"
        g.rule(action + "Verb", you, player);
        effect(g, action, "<players:AffectedPlayers> <" + action + "Verb> " + what);
    }

    /** Labelled with the argument that stands for this kind of player. */
    private static void players(final Grammar g) {
        g.labelled("AffectedPlayers", EffectBuilder.Target.RN, "rn");
        g.labelled("AffectedPlayers", EffectBuilder.Target.PN, "you");
        g.labelled("AffectedPlayers", EffectBuilder.Target.PN, "pn");
        g.labelled("AffectedPlayers", EffectBuilder.Target.RNC, "rn's controller");
        g.labelled("AffectedPlayers", EffectBuilder.Target.TNC, "<TargetsController>");
        g.labelled("AffectedPlayers", EffectBuilder.Target.CHOICE, "<TargetPlayer>");
        // a rider that refers to the target, see MagicRuleEventAction.getRider
        g.labelled("AffectedPlayers", EffectBuilder.Target.CHOICE, "target permanent");
        g.labelled("AffectedPlayers", EffectBuilder.Target.GROUP, "<EachPlayer>");
        g.rule("TargetsController", "its controller", "that <Thing> controller", "its controller or that player");
        g.terminal("Thing", CommonRules.words("creature's", "permanent's", "artifact's", "land's", "enchantment's", "spell's"));
        g.rule("TargetPlayer", "target player", "target opponent", "target player who lost life this turn");
        g.rule("EachPlayer", "each player", "each opponent", "each other player", "defending player");
    }

    private static void permanents(final Grammar g) {
        g.labelled("AffectedPermanents", EffectBuilder.Target.RN, "rn");
        g.labelled("AffectedPermanents", EffectBuilder.Target.SN, "sn");
        g.labelled("AffectedPermanents", EffectBuilder.Target.CHOICE, "<TargetPermanent>");
        g.labelled("AffectedPermanents", EffectBuilder.Target.GROUP, "<AllPermanents>");
        g.labelled("AffectedPermanents", EffectBuilder.Target.TPGROUP, "all <BarePermanents> <tpchoice:TargetPlayer> controls");

        g.rule("TargetPermanent", "target <Targeted>", "another target <Targeted>");
        g.rule("Targeted",
            "<Permanent>",
            "<Type> , <Type> , or <Type>",
            "<Type> , <Type> , or <Type> <Control>",
            "<Type> , <Type> , <Type> , or <Type>",
            "<PermanentCores> <TargetQualifier>",
            "<NonAdjective> , <NonAdjective> <PermanentHead>",
            "<NonAdjective> , <NonAdjective> , <NonAdjective> <PermanentHead>"
        );
        g.rule("Type", "<PermanentType>", "<SubType>");
        g.rule("TargetQualifier",
            "defending player controls",
            "blocking sn",
            "blocking it",
            "blocking or blocked by sn",
            "that's attacking or blocking",
            "attached to a creature",
            "that was dealt damage this turn",
            "that has <An> <CounterType> counter on it",
            "that isn't enchanted",
            "that's one or more colors",
            "with a counter on it",
            "with power less than sn's power",
            "you own"
        );
        g.rule("AllPermanents",
            "it",
            "<Attached>",
            "<Group>",
            "all other <SomeOfGroup>",
            "<Every> defending player controls",
            "<Every> blocking it",
            "each <PermanentCores> that isn't enchanted"
        );
        g.rule("Every", "all <BarePermanents>", "each <BarePermanent>");
    }

    private static void targets(final Grammar g) {
        g.labelled("SelfOrThat", EffectBuilder.Target.SN, "sn");
        g.labelled("SelfOrThat", EffectBuilder.Target.RN, "rn");

        // the same arguments as for players and permanents, but with other names
        g.labelled("Damaged", EffectBuilder.Target.RN1, "rn");
        g.labelled("Damaged", EffectBuilder.Target.SN1, "sn");
        g.labelled("Damaged", EffectBuilder.Target.PN1, "you");
        g.labelled("Damaged", EffectBuilder.Target.RNC1, "rn's controller");
        g.labelled("Damaged", EffectBuilder.Target.TNC1, "<TargetsController>");
        g.labelled("Damaged", EffectBuilder.Target.CHOICE, "<TargetPlayer>");
        g.labelled("Damaged", EffectBuilder.Target.CHOICE, "<TargetPermanent>");
        g.labelled("Damaged", EffectBuilder.Target.CHOICE, "<PlayerOrPermanent>");
        g.labelled("Damaged", EffectBuilder.Target.GROUP1, "<EachPlayer>");
        g.labelled("Damaged", EffectBuilder.Target.GROUP1, "<AllPermanents>");
        g.rule("PlayerOrPermanent",
            "target creature or player",
            "another target creature or player",
            "target player or planeswalker",
            "target opponent or planeswalker"
        );
    }

    private static void amounts(final Grammar g) {
        g.rule("CardsToDraw",
            "<amount:An> card",
            "<amount:An> additional card",
            "<amount:An> card for each <wordrun:Counted>",
            "<amount:AmountOrX> cards",
            "<amount:AmountOrX> additional cards",
            "<amount:AmountOrX> cards for each <wordrun:Counted>",
            "<amount:AmountOrX> cards , where x is <wordrun:Amounts>",
            "cards equal to <wordrun:Amounts>"
        );
        g.rule("Life",
            "<amount:AmountOrX> life",
            "<amount:AmountOrX> life for each <wordrun:Counted>",
            "<amount:AmountOrX> life , where x is <wordrun:Amounts>",
            "life equal to <wordrun:Amounts>"
        );
    }
}
