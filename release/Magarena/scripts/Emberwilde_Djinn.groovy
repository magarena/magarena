[
    new AtUpkeepTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPlayer upkeepPlayer) {
            return permanent.isController(upkeepPlayer) == false ?
                new MagicEvent(
                    permanent,
                    upkeepPlayer,
                    MagicMayChoice.Pay("{R}{R}"),
                    this,
                    "PN may\$ pay {R}{R} to gain control of SN."
                ):
                MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game,final MagicEvent event) {
            if (event.payCost(game)) {
                game.doAction(new GainControlAction(event.getPlayer(),event.getPermanent()));
            }
        }
    }
]
