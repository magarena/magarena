[
    new MagicPermanentActivation(
        new MagicActivationHints(MagicTiming.Pump),
        "Return"
    ) {

        @Override
        public Iterable<? extends MagicEvent> getCostEvent(final MagicPermanent source) {
            return [
                new MagicTapEvent(source),
                new MagicPayManaCostEvent(source,"{4}"),
                new MagicSacrificeEvent(source)
            ];
        }

        @Override
        public MagicEvent getPermanentEvent(final MagicPermanent source,final MagicPayedCost payedCost) {
            return new MagicEvent(
                source,
                this,
                "PN returns each creature card exiled with SN to the battlefield under its owner's control."
            );
        }

        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            // a land that was a creature when it was exiled stays there
            event.getPermanent().getExiledCards().findAll({ it.isInExile() && it.hasType(MagicType.Creature) }).each {
                game.doAction(new PutOntoBattlefieldAction(MagicLocationType.Exile, it, it.getOwner()));
            }
        }
    }
]
