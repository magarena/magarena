[
    new EntersBattlefieldTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPayedCost payedCost) {
            new MagicEvent(
                permanent,
                permanent.getOpponent(),
                MagicMayChoice.Pay("{3}"),
                this,
                "PN may\$ pay {3}. If PN doesn't, PN sacrifices a permanent."
            );
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (!event.payCost(game)) {
                game.addEvent(new MagicSacrificePermanentEvent(
                    event.getSource(),
                    event.getPlayer(),
                    SACRIFICE_PERMANENT
                ));
            }
        }
    }
]
