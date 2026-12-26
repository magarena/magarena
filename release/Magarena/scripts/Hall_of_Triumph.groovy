[
    new EntersBattlefieldTrigger(MagicTrigger.REPLACEMENT) {
        @Override
        public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent, final MagicPayedCost payedCost) {
            return new MagicEvent(
                permanent,
                MagicColorChoice.ALL_INSTANCE,
                this,
                "Choose a color\$."
            );
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            final MagicColor color = event.getChosenColor();
            game.doAction(new AddStaticAction(
                event.getPermanent(),
                new MagicStatic(MagicLayer.ModPT, MagicTargetFilterFactory.creature(color, Control.You)) {
                    @Override
                    public long getStateId() {
                        return stateId(color.getMask());
                    }
                    @Override
                    public void modPowerToughness(final MagicPermanent source,final MagicPermanent permanent,final MagicPowerToughness pt) {
                        pt.add(1,1);
                    }
                }
            ));
        }
    }
]
