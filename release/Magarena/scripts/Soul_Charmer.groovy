[
    new DamageIsDealtTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent,final MagicDamage damage) {
            return (damage.isSource(permanent) && damage.isTargetCreature() && damage.isCombat()) ?
                new MagicEvent(
                    permanent,
                    damage.getTarget().getController(),
                    MagicMayChoice.Pay("{2}"),
                    permanent.getController(),
                    this,
                    "PN may\$ pay {2}. If PN doesn't, RN gains 2 life."
                ):
                    MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (!event.payCost(game)) {
                game.doAction(new ChangeLifeAction(event.getRefPlayer(), 2));
            }
        }
    }
]
