[
    new OtherSpellIsCastTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent,final MagicCardOnStack cardOnStack) {
            return permanent.isEnemy(cardOnStack) && cardOnStack.hasType(MagicType.Creature) ?
                new MagicEvent(
                    permanent,
                    cardOnStack.getController(),
                    MagicMayChoice.Pay("{2}"),
                    this,
                    "PN may\$ pay {2}. If PN doesn't, SN deals 2 damage to PN."
                ):
                MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (!event.payCost(game)) {
                game.doAction(new DealDamageAction(event.getSource(),event.getPlayer(),2));
            }
        }
    }
]
