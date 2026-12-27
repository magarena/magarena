[
    new MagicGraveyardCastActivation(
        [MagicCondition.CARD_CONDITION],
        new MagicActivationHints(MagicTiming.Main),
        "Cast"
    ) {
        @Override
        public Iterable<? extends MagicEvent> getOwnCost(final MagicCard source) {
            final int amount = CREATURE_CARD_FROM_GRAVEYARD.except(source).filter(source.getController()).size() + 2;
            return [
                new MagicPayManaCostEvent(source, "{"+amount+"}{B}{B}")
            ];
        }
    }
]
