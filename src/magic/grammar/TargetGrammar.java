package magic.grammar;

/**
 * Grammar for who or what an effect is about, labelled with the argument that stands for it,
 * and for how often it happens.
 */
final class TargetGrammar {

    private TargetGrammar() {}

    /** Adds the rules shared by the effects. Needs {@link StaticGrammar} for groups of permanents and amounts. */
    static void addTo(final Grammar g) {
        players(g);
        permanents(g);
        targets(g);
        g.rule("Multiplier", "for each <wordrun:Counted>", ", where x is <wordrun:Amounts>");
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
        g.rule("TargetsController",
            "its controller", "that <Thing> controller", "its controller or that player", "that <Thing> controller or that player"
        );
        g.terminal("Thing", CommonRules.words("creature's", "permanent's", "artifact's", "land's", "enchantment's", "spell's"));
        g.rule("TargetPlayer", "target player", "target opponent", "target player who lost life this turn");
        g.rule("EachPlayer", "each player", "each opponent", "each other player", "defending player", "your opponents");

        // the argument is without the "'s", see EffectBuilder
        g.labelled("OnePlayers", EffectBuilder.Target.RN, "rn's");
        g.labelled("OnePlayers", EffectBuilder.Target.CHOICE, "target player's");
        g.labelled("OnePlayers", EffectBuilder.Target.CHOICE, "target opponent's");
        g.labelled("OnePlayers", EffectBuilder.Target.GROUP, "each player's");
        g.labelled("OnePlayers", EffectBuilder.Target.GROUP, "each opponent's");
        g.labelled("Your", EffectBuilder.Target.PN, "your");
    }

    private static void permanents(final Grammar g) {
        otherPermanents(g, "AffectedPermanents");
        g.labelled("AffectedPermanents", EffectBuilder.Target.SN, "sn");
        // returning or exiling itself is an action of its own, as it may still be a spell
        otherPermanents(g, "OtherPermanents");
        g.labelled("OtherPermanents", EffectBuilder.Target.CHOICE, "<APermanent>");
        g.labelled("ItselfOnly", EffectBuilder.Target.SN, "sn");
        g.labelled("PermanentsOwn", EffectBuilder.Target.RN, "rn's");
        g.labelled("PermanentsOwn", EffectBuilder.Target.SN, "sn's");
        g.labelled("PermanentsOwn", EffectBuilder.Target.CHOICE, "target <CreatureOrPermanents>");
        g.labelled("PermanentsOwn", EffectBuilder.Target.GROUP, "each <CreatureOrPermanents>");
        g.terminal("CreatureOrPermanents", CommonRules.words("creature's", "permanent's"));
        g.rule("TargetWho", "target player", "target opponent");

        g.rule("TargetPermanent", "target <Targeted>", "another target <Targeted>");
        g.rule("Targeted",
            "<Permanent>",
            "<Type> , <Type> , or <Type>",
            "<Type> , <Type> , or <Type> <Control>",
            "<Type> , <Type> , <Type> , or <Type>",
            "<Type> , tapped <Type> , or tapped <Type>",
            "<PermanentCores> <TargetQualifier>",
            "<PermanentCores> defending player controls <PermanentQualifier>",
            "<PermanentCores> you both own and control",
            "1/1 <PermanentCore>",
            "nonattacking , nonblocking <PermanentHead>",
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
            "with a morph ability",
            "with power less than sn's power",
            "with power less than or equal to sn's power",
            "you own",
            "you own or control",
            "with converted mana cost <Number>",
            "with power or toughness <Number> <Bound>"
        );
        g.rule("AllPermanents", "<Group>", "<OtherGroup>", "all other <SomeOfGroup>");
        g.rule("OtherGroup",
            "it",
            "<Attached>",
            "all <BarePermanents> blocked by sn",
            "all <BarePermanents> blocking sn",
            "all <BarePermanents> you own",
            "<Every> defending player controls",
            "<BarePermanents> defending player controls",
            "<Every> on the battlefield",
            "each <BarePermanent> blocking or blocked by sn",
            "each 1/1 <PermanentCores> <Control>",
            "<Every> blocking it",
            "each <PermanentCores> that isn't enchanted"
        );
        g.rule("Every", "all <BarePermanents>", "each <BarePermanent>");
    }

    private static void otherPermanents(final Grammar g, final String name) {
        g.labelled(name, EffectBuilder.Target.RN, "rn");
        g.labelled(name, EffectBuilder.Target.CHOICE, "<TargetPermanent>");
        g.labelled(name, EffectBuilder.Target.GROUP, "<AllPermanents>");
        g.labelled(name, EffectBuilder.Target.TPGROUP, "<BarePermanents> <tpchoice:TargetWho> controls");
        g.labelled(name, EffectBuilder.Target.TPGROUP, "<Every> <tpchoice:TargetWho> controls");
        g.labelled(name, EffectBuilder.Target.TPGROUP, "all <BarePermanents> and <BarePermanents> <tpchoice:TargetWho> controls");
    }

    private static void targets(final Grammar g) {
        g.labelled("SelfOrThat", EffectBuilder.Target.SN, "sn");
        g.labelled("SelfOrThat", EffectBuilder.Target.RN, "rn");

        damaged(g, "Damaged");
        // damage to one group and another is an action of its own
        g.labelled("Damaged", EffectBuilder.Target.GROUP1, "each <EachOfGroup>");
        g.labelled("Damaged", EffectBuilder.Target.GROUP1, "each other <EachOfGroup>");

        damaged(g, "DamagedOrBoth");
        g.labelled("DamagedOrBoth", EffectBuilder.Target.GROUP1, "<Group>");
        g.labelled("DamagedOrBoth", EffectBuilder.Target.GROUP1, "each creature and each player");
        g.labelled("DamagedOrBoth", EffectBuilder.Target.GROUP1, "players");

        g.labelled("AlsoDamaged", EffectBuilder.Target.RN2, "rn");
        g.labelled("AlsoDamaged", EffectBuilder.Target.SN2, "sn");
        g.labelled("AlsoDamaged", EffectBuilder.Target.PN2, "you");
        g.labelled("AlsoDamaged", EffectBuilder.Target.TNC2, "<TargetsController>");
        g.labelled("AlsoDamaged", EffectBuilder.Target.GROUP2, "<EachPlayer>");
        g.labelled("AlsoDamaged", EffectBuilder.Target.GROUP2, "each <EachOfGroup>");
        g.labelled("AlsoDamaged", EffectBuilder.Target.GROUP2, "each other <EachOfGroup>");
        g.rule("PlayerOrPermanent",
            "target creature or player",
            "target <SubType> creature or player",
            "another target creature or player",
            "target player or planeswalker",
            "target opponent or planeswalker"
        );
    }

    /** The same arguments as for players and permanents, but with other names. */
    private static void damaged(final Grammar g, final String name) {
        g.labelled(name, EffectBuilder.Target.RN1, "rn");
        g.labelled(name, EffectBuilder.Target.SN1, "sn");
        g.labelled(name, EffectBuilder.Target.PN1, "you");
        g.labelled(name, EffectBuilder.Target.RNC1, "rn's controller");
        g.labelled(name, EffectBuilder.Target.TNC1, "<TargetsController>");
        g.labelled(name, EffectBuilder.Target.CHOICE, "<TargetPlayer>");
        g.labelled(name, EffectBuilder.Target.CHOICE, "<TargetPermanent>");
        g.labelled(name, EffectBuilder.Target.CHOICE, "<PlayerOrPermanent>");
        g.labelled(name, EffectBuilder.Target.GROUP1, "<EachPlayer>");
        g.labelled(name, EffectBuilder.Target.GROUP1, "<OtherGroup>");
    }
}
