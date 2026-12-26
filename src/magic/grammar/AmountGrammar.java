package magic.grammar;

import magic.model.MagicAmountFactory;

/**
 * Grammar for how much or how many: a number, what comes after "for each" and what comes
 * after "equal to" or "where X is". {@link AmountBuilder} decides what is counted.
 */
final class AmountGrammar {

    static final String START = "AnyAmount";

    private AmountGrammar() {}

    static void addTo(final Grammar g) {
        g.rule(START, "<is:PlainAmount>", "<is:Counted>", "<is:Amounts>");
        plain(g);
        counted(g);
        amounts(g);
    }

    private static void plain(final Grammar g) {
        g.labelled("PlainAmount", AmountBuilder.Kind.Number, "<number:An>");
        g.labelled("PlainAmount", AmountBuilder.Kind.Number, "<number:Count>");
        g.labelled("PlainAmount", AmountBuilder.Kind.Number, "<number:SignedNumber>");
        g.labelled("PlainAmount", MagicAmountFactory.XCost, "x");
        g.labelled("PlainAmount", MagicAmountFactory.NegXCost, "-x");
        g.terminal("SignedNumber", Terminal.token(Terminal.matching("[+-]?[0-9]+"), "0", "3", "-2"));
    }

    /** what comes after "for each" */
    private static void counted(final Grammar g) {
        g.labelled("Counted", AmountBuilder.Kind.Group, "<group:CountedOne>");
        g.labelled("Counted", MagicAmountFactory.Equipment, "equipment attached to <Self>");
        g.labelled("Counted", MagicAmountFactory.Aura, "aura attached to <Self>");
        g.labelled("Counted", AmountBuilder.Kind.Counters, "<word1:CounterType> counter on <Self>");
        g.labelled("Counted", MagicAmountFactory.AllCountersOnSource, "counter on it");
        g.labelled("Counted", MagicAmountFactory.ColorsOnPerms, "color among permanents you control");
        g.labelled("Counted", MagicAmountFactory.Domain, "basic land type among lands you control");
        // there are always two of them
        g.labelled("Counted", AmountBuilder.Kind.Players, "player");
        // only for entering with counters, which has a trigger of its own for it
        g.labelled("Counted", AmountBuilder.Kind.TimesKicked, "time it was kicked");
        CommonRules.list(g, "ListOfCores", "PermanentCore", "and");
        g.rule("CountedOne",
            "<Permanent>",
            "other <Permanent>",
            "<BarePermanent> on the battlefield",
            "other <BarePermanent> on the battlefield",
            "<EitherPermanent> on the battlefield named <Name>",
            "other <EitherPermanent> on the battlefield named <Name>",
            "creature blocking it",
            "<BarePermanent> defending player controls",
            "<ListOfCores> you control",
            "card named <Name> in <CardZone>",
            "<Card> in <CardZone>",
            "<SpellType> and <SpellType> card in <CardZone>"
        );
        g.rule("CardZone", "your hand", "your graveyard", "all graveyards", "your opponents' graveyards");
    }

    private static void amounts(final Grammar g) {
        g.labelled("Amounts", AmountBuilder.Kind.Group, "the number of <group:CountedGroup>");
        g.labelled("Amounts", AmountBuilder.Kind.Counters, "the number of <word1:CounterType> counters on <Self>");
        g.labelled("Amounts", AmountBuilder.Kind.Experience, "the number of experience counters you have");
        g.labelled("Amounts", MagicAmountFactory.Domain, "the number of basic land types among lands you control");
        g.labelled("Amounts", MagicAmountFactory.GreatestPower, "the greatest power among creatures you control");
        g.labelled("Amounts", MagicAmountFactory.HighestCMCPermanentsYouControl,
            "the highest converted mana cost among permanents you control"
        );
        g.rule("ItsOrSelfs", "its", "sn's");
        g.labelled("Amounts", MagicAmountFactory.SN_Power, "<ItsOrSelfs> power");
        g.labelled("Amounts", MagicAmountFactory.SN_Toughness, "<ItsOrSelfs> toughness");
        g.labelled("Amounts", MagicAmountFactory.RN_Power, "rn's power");
        g.labelled("Amounts", AmountBuilder.Kind.Devotion, "your devotion to <color:Color>");
        g.labelled("Amounts", MagicAmountFactory.LifeTotal, "your life total");
        g.rule("CountedGroup",
            "<SomeOfGroup>",
            "<SomeOfGroup> on the battlefield",
            "other <SomeOfGroup>",
            "other <SomeOfGroup> on the battlefield",
            "<GroupNouns> defending player controls",
            "<GroupNouns> <GroupQualifier> defending player controls",
            "<Cards> in <CardZone>",
            "<SpellType> and <SpellType> cards in <CardZone>",
            "<Cards> named <Name> in <CardZone>"
        );
    }
}
