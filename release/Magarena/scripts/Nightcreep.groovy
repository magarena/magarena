def Color = new MagicStatic(MagicLayer.Color, MagicStatic.UntilEOT) {
    @Override
    public int getColorFlags(final MagicPermanent permanent,final int flags) {
        return MagicColor.Black.getMask();
    }
};

def Swamp = MagicStatic.BecomesBasicLand(MagicSubType.Swamp, MagicStatic.UntilEOT);

[
    new MagicSpellCardEvent() {
        @Override
        public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
            return new MagicEvent(
                cardOnStack,
                this,
                "Until end of turn, all creatures become black and all lands become Swamps."
            );
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            CREATURE.filter(event) each {
                game.doAction(new AddStaticAction(it, Color));
            }
            LAND.filter(event) each {
                game.doAction(new AddStaticAction(it, Swamp));
            }
        }
    }
]
