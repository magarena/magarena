[
    new OtherSpellIsCastTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicCardOnStack cardOnStack) {
            return (permanent.isFriend(cardOnStack) && cardOnStack.isInstantOrSorcerySpell() && MagicColor.isMulti(cardOnStack)) ?
                new MagicEvent(
                    permanent,
                    MagicMayChoice.Pay("{1}"),
                    cardOnStack,
                    this,
                    "PN may\$ pay {1}. If PN does, copy RN. PN may choose new targets for the copy."
                ):
                MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (event.payCost(game)) {
                game.doAction(new CopyCardOnStackAction(event.getPlayer(),event.getRefCardOnStack()));
            }
        }
    }
]
