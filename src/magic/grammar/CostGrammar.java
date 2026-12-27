package magic.grammar;

import magic.model.event.MagicCostEvent;

/**
 * Rules for costs, such as "{2}{R}, {T}, Sacrifice a creature".
 * <p>
 * Every cost is labelled with the event that pays it, and the names of its captures
 * are those of the arguments of that event. The label is all that depends on the game.
 */
final class CostGrammar {

    /** the letters for colored mana */
    static final String COLORS = "wubrg";

    private CostGrammar() {}

    /** Adds "Costs", a list with "costs" for all but the "last". Needs {@link CommonRules} and {@link ConditionGrammar#addTo}. */
    static void addTo(final Grammar g) {
        g.rule("Costs", "<last:Cost>", "<costs:Costs> , <last:Cost>");

        // not {T} and {Q}, which are costs of their own
        g.terminal("Mana", Terminal.token(
            Terminal.matching("(\\{(" + CommonRules.NUMBER + "|[" + COLORS + "cxs]|[2" + COLORS + "]/[" + COLORS + "p])\\})+"), "{0}", "{2}{R}", "{X}", "{G/W}"
        ));
        g.terminal("GenericMana", Terminal.token(Terminal.matching("\\{" + CommonRules.NUMBER + "\\}"), "{1}", "{2}"));
        g.rule("XMana", "{x}");
        g.terminal("Energy", Terminal.token(Terminal.matching("(\\{e\\})+"), "{E}", "{E}{E}{E}"));
        cost(g, MagicCostEvent.PayMana, "<manacost:Mana>", "pay <manacost:Mana>");
        for (final String counted : countedMana("manacost")) {
            cost(g, MagicCostEvent.PayMana, "pay " + counted);
        }
        cost(g, MagicCostEvent.PayLife, "pay <number:Number> life");
        cost(g, MagicCostEvent.PayHalfLife, "pay half your life , rounded up");
        cost(g, MagicCostEvent.PayEnergy, "pay <energy:Energy>");
        cost(g, MagicCostEvent.TapSelf, "{t}");
        cost(g, MagicCostEvent.UntapSelf, "{q}");
        cost(g, MagicCostEvent.ExertSelf, "exert <SN>");

        g.rule("Another", "another");
        permanents(g);
        cards(g);
        counters(g);
    }

    /** mana that depends on how many there are of something */
    static String[] countedMana(final String name) {
        return new String[]{
            "<" + name + ":GenericMana> " + TargetGrammar.FOR_EACH,
            "<" + name + ":XMana> " + TargetGrammar.WHERE_X,
        };
    }

    private static void cost(final Grammar g, final MagicCostEvent event, final String... alternatives) {
        for (final String alternative : alternatives) {
            g.labelled("Cost", event, alternative);
        }
    }

    private static void permanents(final Grammar g) {
        cost(g, MagicCostEvent.SacrificeSelf, "sacrifice <SN>");
        cost(g, MagicCostEvent.SacrificeMultiple,
            "sacrifice <any:Attached>",
            "sacrifice <amount:An> <any:BarePermanent>",
            "sacrifice <another:Another> <any:BarePermanent>",
            "sacrifice <amount:Amount> <any:SomePermanents>",
            "sacrifice <another:Another> <amount:Amount> <any:BarePermanents>"
        );

        g.rule("PermanentsYouHave", "<ControlledPermanents>", "<EitherPermanents> <Control> that each share a color with it");
        cost(g, MagicCostEvent.BounceSelf, "return <SN> to its owner's hand");
        cost(g, MagicCostEvent.BounceMultiple,
            "return <amount:An> <any:Permanent> to its owner's hand",
            "return <another:Another> <any:Permanent> to its owner's hand",
            "return <amount:Amount> <any:PermanentsYouHave> to their owner's hand"
        );
        tapOrUntap(g, MagicCostEvent.TapMultiple, "tap", "untapped");
        tapOrUntap(g, MagicCostEvent.UntapMultiple, "untap", "tapped");
        cost(g, MagicCostEvent.ExileSelf, "exile <SN>");
        cost(g, MagicCostEvent.ExileMultiple,
            "exile <amount:An> <any:Permanent>",
            "exile <another:Another> <any:Permanent>",
            "exile <amount:Amount> <any:PermanentsYouHave>"
        );
        cost(g, MagicCostEvent.PutSelfOnBottomLibrary, "put <SN> on the bottom of its owner's library");
    }

    private static void tapOrUntap(final Grammar g, final MagicCostEvent event, final String verb, final String status) {
        cost(g, event,
            verb + " " + status + " <any:Attached>",
            verb + " <amount:An> " + status + " <any:Permanent>",
            verb + " <another:Another> " + status + " <any:Permanent>",
            verb + " <amount:Amount> " + status + " <any:PermanentsYouHave>",
            verb + " <another:Another> <amount:Amount> " + status + " <any:PermanentsYouHave>"
        );
    }

    private static void cards(final Grammar g) {
        cost(g, MagicCostEvent.DiscardAll, "discard your hand", "discard all the cards in your hand");
        cost(g, MagicCostEvent.DiscardSelf, "discard <SN>");
        cost(g, MagicCostEvent.DiscardCards, "discard <amount:An> card", "discard <amount:Amount> cards");
        cost(g, MagicCostEvent.DiscardCardsRandom, "discard <amount:An> card at random", "discard <amount:Amount> cards at random");
        // any card at all is not a choice between cards with some quality
        cost(g, MagicCostEvent.DiscardChosen, "discard <any:ChosenCard>");
        g.rule("ChosenCard", "<An> <CertainCard>");

        cost(g, MagicCostEvent.ExileCardSelf, "exile <SN> from your graveyard");
        cost(g, MagicCostEvent.ExileTopNCardsLibrary,
            "exile the top card of your library", "exile the top <amount:Amount> cards of your library"
        );
        cost(g, MagicCostEvent.ExileCards,
            "exile <amount:An> <any:CardFrom>",
            "exile <another:Another> <any:CardFrom>",
            "exile <amount:Amount> <any:CardsFrom>",
            "exile <amount:Amount> other <any:CardsFrom>"
        );
        g.rule("From", "from <AGraveyard>", "from your hand");
        g.rule("CardFrom", "<Card> <From>");
        g.rule("CardsFrom", "<Cards> <From>");
        cost(g, MagicCostEvent.MillSelf,
            "put the top card of your library into your graveyard",
            "put the top <amount:Amount> cards of your library into your graveyard"
        );
        cost(g, MagicCostEvent.Processor, "put a card an opponent owns from exile into that player's graveyard");
    }

    private static void counters(final Grammar g) {
        cost(g, MagicCostEvent.RemoveCounterSelf, CommonRules.counters("remove", "Amount", CommonRules.COUNTER, "from <SN>"));
        cost(g, MagicCostEvent.RemoveCounterChosen, "remove a " + CommonRules.COUNTER + " from a creature you control");
        cost(g, MagicCostEvent.AddCounterSelf, CommonRules.counters("put", "Amount", CommonRules.COUNTER, "on <SN>"));
        cost(g, MagicCostEvent.AddCounterChosen, "put a " + CommonRules.COUNTER + " on a creature you control");
    }
}
