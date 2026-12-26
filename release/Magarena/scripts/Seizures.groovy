[
    new BecomesTappedTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPermanent tapped) {
            final MagicPermanent enchanted = permanent.getEnchantedPermanent();
            return enchanted==tapped ?
                new MagicEvent(
                    permanent,
                    tapped.getController(),
                    MagicMayChoice.Pay("{3}"),
                    this,
                    "PN may\$ pay {3}. If PN doesn't, SN deals 3 damage to him or her."
                ) :
                MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game,final MagicEvent event) {
            if (!event.payCost(game)) {
                game.doAction(new DealDamageAction(event.getSource(),event.getPlayer(),3));
            }
        }
    }
]
