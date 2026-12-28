def cost = new MagicMayChoice.Cost() {
    @Override
    public MagicEvent getEvent(final MagicSource source, final MagicPlayer player) {
        return new MagicPayLifeEvent(source, player, 7);
    }
}

def action = {
    final MagicGame game, final MagicEvent event ->
    if (!event.payCost(game)) {
        game.addEvent(new MagicDiscardHandEvent(event.getSource(), event.getPlayer()));
    }
}

[
    new MagicSpellCardEvent() {
        @Override
        public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
            return new MagicEvent(
                cardOnStack,
                NEG_TARGET_PLAYER,
                this,
                "Target player\$"
            );
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            event.processTargetPlayer(game, {
                game.addEvent(new MagicEvent(
                    event.getSource(),
                    it,
                    new MagicMayChoice("Pay 7 life?", cost, MagicChoice.NONE),
                    action,
                    "may\$ pay 7 life. if PN doesn't, PN discards his or her hand"
                ));
            })
        }
    }
]

