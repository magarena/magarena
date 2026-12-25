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
        otherPermanents(g, "CounteredPermanents");
        g.labelled("CounteredPermanents", EffectBuilder.Target.SN, "sn");
        g.labelled("CounteredPermanents", EffectBuilder.Target.CHOICE, "<APermanent>");
        g.labelled("ItselfOnly", EffectBuilder.Target.SN, "sn");
        g.labelled("PermanentsOwn", EffectBuilder.Target.RN, "rn's");
        g.labelled("PermanentsOwn", EffectBuilder.Target.SN, "sn's");
        g.labelled("PermanentsOwn", EffectBuilder.Target.CHOICE, "target <CreatureOrPermanents>");
        g.labelled("PermanentsOwn", EffectBuilder.Target.GROUP, "each <CreatureOrPermanents>");
        g.terminal("CreatureOrPermanents", CommonRules.words("creature's", "permanent's"));
        g.rule("TargetWho", "target player", "target opponent");

        g.rule("TargetPermanent", "target <Targeted>", "another target <Targeted>");
        g.rule("Targeted",
            "<is:Permanent>",
            "<is:OneOfTypes>",
            "<is:OneOfTypes> <who:Control>",
            "<is:PermanentCores> <has:TargetQualifier>",
            "<is:PermanentCores> <who:DefendingControl> <has:PermanentQualifier>",
            "<size:SizeWord> <is:PermanentCore>",
            "<is:WithComma>",
            "<is:NonAttacking> , <and:NonBlocking> <head:PermanentHead>",
            "<is:NonAdjective> , <and:NonAdjective> , <and2:NonAdjective> <head:PermanentHead>"
        );
        // not one of PermanentCores, as the comma in "if equipped creature is nonblack, ..." ends the condition
        g.rule("WithComma", "<is:NonAdjective> , <and:NonAdjective> <head:PermanentHead>");
        g.labelled("OneOfTypes", Quality.EITHER, "<is:Type> , <or:Type> , or <or2:Type>");
        g.labelled("OneOfTypes", Quality.EITHER, "<is:Type> , <or:Type> , <or2:Type> , or <or3:Type>");
        g.labelled("OneOfTypes", Quality.EITHER, "<is:Type> , <or:TappedType> , or <or2:TappedType>");
        g.rule("Type", "<is:PermanentType>", "<is:SubType>");
        g.rule("TappedType", "<state:Tapped> <is:Type>");
        g.terminal("Tapped", CommonRules.words("tapped"));
        g.terminal("NonAttacking", CommonRules.words("nonattacking"));
        g.terminal("NonBlocking", CommonRules.words("nonblocking"));
        g.labelled("SizeWord", Quality.SIZE, "<size:Size>");
        g.terminal("Size", Terminal.token(s -> s.matches("[0-9]+/[0-9]+"), "1/1", "2/3"));
        g.labelled("DefendingControl", Quality.DEFENDING_PLAYER_CONTROLS, "defending player controls");
        g.rule("TargetQualifier", "<who:DefendingControl>");
        g.labelled("TargetQualifier", Quality.BLOCKING_SOURCE, "blocking sn");
        g.labelled("TargetQualifier", Quality.BLOCKING_SOURCE, "blocking it");
        g.labelled("TargetQualifier", Quality.BLOCKING_OR_BLOCKED_BY_SOURCE, "blocking or blocked by sn");
        g.labelled("TargetQualifier", Quality.ATTACKING_OR_BLOCKING, "that's attacking or blocking");
        g.labelled("TargetQualifier", Quality.ATTACHED_TO_CREATURE, "attached to a creature");
        g.labelled("TargetQualifier", Quality.DAMAGED, "that was dealt damage this turn");
        g.labelled("TargetQualifier", Quality.COUNTERS, "that has <An> <counter:CounterType> counter on it");
        g.labelled("TargetQualifier", Quality.NOT_ENCHANTED, "that isn't enchanted");
        g.labelled("TargetQualifier", Quality.COLORED, "that's one or more colors");
        g.labelled("TargetQualifier", Quality.ANY_COUNTER, "with a counter on it");
        g.labelled("TargetQualifier", Quality.MORPH, "with a morph ability");
        g.labelled("TargetQualifier", Quality.LESS_POWER, "with power less than sn's power");
        g.labelled("TargetQualifier", Quality.NOT_MORE_POWER, "with power less than or equal to sn's power");
        g.labelled("TargetQualifier", Quality.YOU_OWN, "you own");
        g.labelled("TargetQualifier", Quality.YOU_OWN_OR_CONTROL, "you own or control");
        g.labelled("TargetQualifier", Quality.YOU_OWN_AND_CONTROL, "you both own and control");
        g.labelled("TargetQualifier", Quality.MANA_COST, "with converted mana cost <number:Number>");
        g.labelled("TargetQualifier", Quality.POWER_OR_TOUGHNESS, "with power or toughness <number:Number> <bound:Bound>");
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
            "each <SizeWord> <PermanentCores> <Control>",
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
