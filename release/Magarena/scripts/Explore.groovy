[
    new MagicSpellCardEvent() {
        @Override
        public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
            return new MagicEvent(
                cardOnStack,
                this,
                "PN may play an additional land this turn. Draw a card."
            );
        }

        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            game.doAction(new AddStaticAction(MagicStatic.AdditionalLands(event.getPlayer().getIndex(), 1)));
            game.doAction(new DrawAction(event.getPlayer()));
        }
    }
]
