def cost = new MagicMayChoice.Cost() {
    @Override
    public MagicEvent getEvent(final MagicSource source, final MagicPlayer player) {
        return new MagicPayLifeEvent(source, player, 3);
    }
}

def action = {
    final MagicGame game, final MagicEvent event ->
        final MagicCard card = event.getRefCard();
        final MagicPlayer player = card.getOwner();
        if (!event.payCost(game) && card.isInHand()) {
            game.logAppendMessage(player, player.getName() + " discards " + card.getName());
            game.doAction(new DiscardCardAction(card, event.getSource()));
        }
}
[
    new OtherDrawnTrigger(MagicTrigger.REPLACEMENT) {
        @Override
        public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent,final MagicCard card) {
            new MagicEvent(
                permanent,
                card.getController(),
                card,
                this,
                "PN draws a card and reveals it. If it's a creature card, "+
                "that player discards it unless he or she pays 3 life."
            );
        }

        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            final MagicCard card = event.getRefCard();
            game.doAction(new RevealAction(card));
            if (card.hasType(MagicType.Creature)) {
                game.addEvent(new MagicEvent(
                    event.getSource(),
                    card.getController(),
                    new MagicMayChoice("Pay 3 life?", cost, MagicChoice.NONE),
                    card,
                    action,
                    "PN may pay 3 life.\$ If not, discard " + card
                ));
            }
        }
    }
]
