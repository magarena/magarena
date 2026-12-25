package magic.grammar;

import magic.model.event.MagicCostEvent;

/**
 * Rules for costs, such as "{2}{R}, {T}, Sacrifice a creature".
 * <p>
 * Every cost is labelled with the event that pays it, and the names of its captures
 * are those of the arguments of that event. The label is all that depends on the game.
 */
final class CostGrammar {

    private CostGrammar() {}

    /** Adds "Costs", a list with "costs" for all but the "last". Needs {@link CommonRules} and {@link ConditionGrammar#addTo}. */
    static void addTo(final Grammar g) {
        g.rule("Costs", "<last:Cost>", "<costs:Costs> , <last:Cost>");

        // not {T} and {Q}, which are costs of their own
        g.terminal("Mana", Terminal.token(
            s -> s.matches("(\\{([0-9]+|[wubrgcxs]|[2wubrg]/[wubrgp])\\})+"), "{0}", "{2}{R}", "{X}", "{G/W}"
        ));
        g.terminal("Energy", Terminal.token(s -> s.matches("(\\{e\\})+"), "{E}", "{E}{E}{E}"));
        cost(g, MagicCostEvent.PayMana, "<manacost:Mana>", "pay <manacost:Mana>");
        cost(g, MagicCostEvent.PayLife, "pay <number:Number> life");
        cost(g, MagicCostEvent.PayEnergy, "pay <energy:Energy>");
        cost(g, MagicCostEvent.TapSelf, "{t}");
        cost(g, MagicCostEvent.UntapSelf, "{q}");
        cost(g, MagicCostEvent.ExertSelf, "exert sn");

        g.rule("Another", "another");
        permanents(g);
        cards(g);
        counters(g);
    }

    private static void cost(final Grammar g, final MagicCostEvent event, final String... alternatives) {
        for (final String alternative : alternatives) {
            g.labelled("Cost", event, alternative);
        }
    }

    private static void permanents(final Grammar g) {
        cost(g, MagicCostEvent.SacrificeSelf, "sacrifice sn");
        cost(g, MagicCostEvent.SacrificeMultiple,
            "sacrifice <any:Attached>",
            "sacrifice <amount:An> <any:BarePermanent>",
            "sacrifice <another:Another> <any:BarePermanent>",
            "sacrifice <amount:Amount> <any:SomePermanents>",
            "sacrifice <another:Another> <amount:Amount> <any:Permanents>"
        );

        g.rule("ControlledPermanents", "<Permanents> <Control>", "<BarePermanents> <Control> that each share a color with it");
        cost(g, MagicCostEvent.BounceSelf, "return sn to its owner's hand");
        cost(g, MagicCostEvent.BounceMultiple,
            "return <amount:An> <any:Permanent> to its owner's hand",
            "return <another:Another> <any:Permanent> to its owner's hand",
            "return <amount:Amount> <any:ControlledPermanents> to their owner's hand"
        );
        tapOrUntap(g, MagicCostEvent.TapMultiple, "tap", "untapped");
        tapOrUntap(g, MagicCostEvent.UntapMultiple, "untap", "tapped");
        cost(g, MagicCostEvent.ExileSelf, "exile sn");
        cost(g, MagicCostEvent.ExileMultiple,
            "exile <amount:An> <any:Permanent>",
            "exile <another:Another> <any:Permanent>",
            "exile <amount:Amount> <any:ControlledPermanents>"
        );
        cost(g, MagicCostEvent.PutSelfOnBottomLibrary, "put sn on the bottom of its owner's library");
    }

    private static void tapOrUntap(final Grammar g, final MagicCostEvent event, final String verb, final String status) {
        cost(g, event,
            verb + " " + status + " <any:Attached>",
            verb + " <amount:An> " + status + " <any:Permanent>",
            verb + " <another:Another> " + status + " <any:Permanent>",
            verb + " <amount:Amount> " + status + " <any:ControlledPermanents>",
            verb + " <another:Another> <amount:Amount> " + status + " <any:ControlledPermanents>"
        );
    }

    private static void cards(final Grammar g) {
        cost(g, MagicCostEvent.DiscardAll, "discard your hand", "discard all the cards in your hand");
        cost(g, MagicCostEvent.DiscardSelf, "discard sn");
        cost(g, MagicCostEvent.DiscardCards, "discard <amount:An> card", "discard <amount:Amount> cards");
        cost(g, MagicCostEvent.DiscardCardsRandom, "discard <amount:An> card at random", "discard <amount:Amount> cards at random");
        // any card at all is not a choice between cards with some quality
        cost(g, MagicCostEvent.DiscardChosen, "discard <any:ChosenCard>");
        g.rule("ChosenCard",
            "<An> <CardAdjectives> card", "<An> <Color> or <Color> card", "<An> <SpellType> or <SpellType> card", "<An> card named <Name>"
        );

        cost(g, MagicCostEvent.ExileCardSelf, "exile sn from your graveyard");
        cost(g, MagicCostEvent.ExileTopNCardsLibrary,
            "exile the top card of your library", "exile the top <amount:Amount> cards of your library"
        );
        cost(g, MagicCostEvent.ExileCards,
            "exile <amount:An> <any:CardFrom>",
            "exile <another:Another> <any:CardFrom>",
            "exile <amount:Amount> <any:CardsFrom>",
            "exile <amount:Amount> other <any:CardsFrom>"
        );
        g.rule("From", "from your graveyard", "from a graveyard", "from your hand");
        g.rule("CardFrom", "<Card> <From>", "<SpellType> or <SpellType> card <From>");
        g.rule("CardsFrom", "<Cards> <From>");
        cost(g, MagicCostEvent.MillSelf,
            "put the top card of your library into your graveyard",
            "put the top <amount:Amount> cards of your library into your graveyard"
        );
        cost(g, MagicCostEvent.Processor, "put a card an opponent owns from exile into that player's graveyard");
    }

    private static void counters(final Grammar g) {
        cost(g, MagicCostEvent.RemoveCounterSelf,
            "remove <amount:An> <word1:CounterType> counter from sn",
            "remove <amount:Amount> <word1:CounterType> counters from sn"
        );
        cost(g, MagicCostEvent.RemoveCounterChosen, "remove a <word1:CounterType> counter from a creature you control");
        cost(g, MagicCostEvent.AddCounterSelf,
            "put <amount:An> <word1:CounterType> counter on sn",
            "put <amount:Amount> <word1:CounterType> counters on sn"
        );
        cost(g, MagicCostEvent.AddCounterChosen, "put a <word1:CounterType> counter on a creature you control");
    }
}
