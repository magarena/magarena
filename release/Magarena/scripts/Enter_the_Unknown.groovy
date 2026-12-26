[
    new MagicSpellCardEvent() {
        @Override
        public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
            return new MagicEvent(
                cardOnStack,
                TARGET_CREATURE_YOU_CONTROL,
                this,
                "Target creature PN controls\$ explores. PN may play an additional land this turn."
            );
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            event.processTargetPermanent(game, {
                game.addEvent(new MagicExploreEvent(it));
                game.doAction(new AddStaticAction(MagicStatic.AdditionalLands(event.getPlayer().getIndex(), 1)));
            });
        }
    }
]

