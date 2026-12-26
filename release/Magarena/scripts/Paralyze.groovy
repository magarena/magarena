[
    new AtUpkeepTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent,final MagicPlayer upkeepPlayer) {
            final MagicPermanent enchanted = permanent.getEnchantedPermanent();
            return upkeepPlayer == enchanted.getController() ?
                new MagicEvent(
                    permanent,
                    upkeepPlayer,
                    MagicMayChoice.Pay("{4}"),
                    this,
                    "PN may\$ pay {4}. If he or she does, untap ${enchanted}"
                ):
                MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (event.payCost(game)) {
                game.doAction(new UntapAction(event.getPermanent().getEnchantedPermanent()));
            }
        }
    }
]
