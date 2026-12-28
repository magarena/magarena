def NEG_TARGET_RED_CREATURE_OR_RED_PLANESWALKER = new MagicTargetChoice(
    new MagicPermanentFilterImpl() {
        @Override
        boolean accept(final MagicSource source,final MagicPlayer player,final MagicPermanent target) {
            return target.hasColor(MagicColor.Red) && (target.hasType(MagicType.Creature) || target.hasType(MagicType.Planeswalker));
        }
    },
    MagicTargetHint.Negative,
    "target red creature or red planeswalker"
);

def cost = new MagicMayChoice.Cost() {
    @Override
    public MagicEvent getEvent(final MagicSource source, final MagicPlayer player) {
        return new MagicDiscardChosenEvent(source, player, A_CARD_FROM_HAND);
    }
}

def action = {
    final MagicGame game, final MagicEvent event ->
    if (event.payCost(game)) {
        game.addEvent(new MagicDrawEvent(event.getSource(), event.getPlayer(), 1));
    }
}

[
    new MagicSpellCardEvent() {
        @Override
        public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
            return new MagicEvent(
                cardOnStack,
                NEG_TARGET_RED_CREATURE_OR_RED_PLANESWALKER,
                this,
                "SN deals 5 damage to target red creature or red planeswalker\$."
            );
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            event.processTargetPermanent(game, {
                game.doAction(new DealDamageAction(event.getSource(), it, 5));
                if (it.hasType(MagicType.Planeswalker) && it.hasSubType(MagicSubType.Chandra)) {
                    game.addEvent(new MagicEvent(
                        event.getSource(),
                        new MagicMayChoice("Discard a card?", cost, MagicChoice.NONE),
                        action,
                        "PN may\$ discard a card."
                    ));
                }
            });
        }
    }
]
