def action = {
    final MagicGame game, final MagicEvent event ->
    game.doAction(new DealDamageAction(event.getPermanent(), event.getRefTarget(), event.getPaidMana().getX()));
}

[
    new ThisAttacksTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent,final MagicPermanent creature) {
            return new MagicEvent(
                permanent,
                MagicMayChoice.Pay("{X}{R}", NEG_TARGET_CREATURE_OR_PLAYER),
                new MagicDamageTargetPicker(
                    permanent.getController().getMaximumX(game,MagicManaCost.create("{X}{R}"))
                ),
                this,
                "PN may\$ pay {X}{R}. If paid, SN deals X damage to target creature or player\$."
            );
        }

        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (event.isYes()) {
                event.processTarget(game, {
                    event.payCost(game, it, action);
                });
            }
        }
    }
]
