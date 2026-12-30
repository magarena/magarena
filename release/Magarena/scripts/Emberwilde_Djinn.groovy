def payMana = MagicMayChoice.payMana(MagicManaCost.create("{R}{R}"));

def payLife = new MagicMayChoice.Cost() {
    @Override
    public MagicEvent getEvent(final MagicSource source, final MagicPlayer player) {
        return new MagicPayLifeEvent(source, player, 2);
    }
};

def choice = new MagicOrChoice(
    MagicMayChoice.satisfied(payMana),
    MagicMayChoice.satisfied(payLife),
    MagicChoice.NONE
);

[
    new AtUpkeepTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPlayer upkeepPlayer) {
            return permanent.isController(upkeepPlayer) == false ?
                new MagicEvent(
                    permanent,
                    upkeepPlayer,
                    choice,
                    this,
                    "Choose one\$ — (1) PN pays {R}{R} and gains control of SN; " +
                    "or (2) PN pays 2 life and gains control of SN; " +
                    "or (3) PN does not pay."
                ):
                MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game,final MagicEvent event) {
            if (event.isMode(1) || event.isMode(2)) {
                final MagicEvent cost = (event.isMode(1) ? payMana : payLife).getEvent(event.getSource(), event.getPlayer());
                if (cost.isSatisfied()) {
                    game.addEvent(cost);
                    game.doAction(new GainControlAction(event.getPlayer(),event.getPermanent()));
                }
            }
        }
    }
]
