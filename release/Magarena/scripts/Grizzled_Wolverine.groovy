[
    new ThisBecomesBlockedTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent,final MagicPermanent blocked) {
            return new MagicEvent(
                permanent,
                MagicMayChoice.Pay("{R}"),
                this,
                "PN may\$ pay {R}. If PN does, SN gets +2/+0 until end of turn."
            );
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (event.payCost(game)) {
                game.doAction(new ChangeTurnPTAction(event.getPermanent(),2,0));
            }
        }
    }
]
