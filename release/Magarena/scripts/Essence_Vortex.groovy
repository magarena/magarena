def action = {
    final MagicGame game, final MagicEvent event ->
    if (!event.payCost(game)) {
        game.doAction(ChangeStateAction.Set(event.getRefPermanent(), MagicPermanentState.CannotBeRegenerated));
        game.doAction(new DestroyAction(event.getRefPermanent()));
    }
}

[
    new MagicSpellCardEvent() {

        @Override
        public MagicEvent getEvent(final MagicCardOnStack cardOnStack, final MagicPayedCost payedCost) {
            return new MagicEvent(
                cardOnStack,
                NEG_TARGET_CREATURE,
                MagicDestroyTargetPicker.DestroyNoRegen,
                this,
                "Destroy target creature\$ unless its controller pays life equal to its toughness."
            );
        }

        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            event.processTargetPermanent(game, {
                final int toughness = it.getToughness();
                final def cost = {
                    final MagicSource source, final MagicPlayer player ->
                    return new MagicPayLifeEvent(source, player, toughness);
                };
                game.addEvent(new MagicEvent(
                    event.getSource(),
                    it.getController(),
                    new MagicMayChoice("Pay ${toughness} life?", cost, MagicChoice.NONE),
                    it,
                    action,
                    "PN may\$ pay life equal to ("+it.toString()+")'s toughness."
                ));
            });
        }
    }
]
