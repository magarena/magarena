[
    new AtUpkeepTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPlayer upkeepPlayer) {
            final MagicPermanent enchanted = permanent.getEnchantedPermanent();
            return enchanted.isController(upkeepPlayer) ?
                new MagicEvent(
                    permanent,
                    upkeepPlayer,
                    MagicMayChoice.Pay("{2}"),
                    enchanted,
                    this,
                    "PN may\$ pay {2}. If PN doesn't, sacrifice RN."
                ) :
                MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (!event.payCost(game)) {
                game.doAction(new SacrificeAction(event.getRefPermanent()));
            }
        }
    }
]
