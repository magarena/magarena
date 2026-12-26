def choice = MagicTargetChoice.Negative("target Knight");

def cost = {
    final MagicSource source, final MagicPlayer player ->
    return new MagicPayManaCostEvent(source, player, "{U}");
}

def destroy = {
    final MagicGame game, final MagicEvent event ->
    event.processTargetPermanent(game, {
        game.doAction(ChangeStateAction.Set(it, MagicPermanentState.CannotBeRegenerated));
        game.doAction(new DestroyAction(it));
    });
}

[
    new EntersBattlefieldTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPayedCost payedCost) {
            return new MagicEvent(
                permanent,
                new MagicOrChoice(
                    MagicMayChoice.satisfied(cost),
                    choice
                ),
                this,
                "Choose one\$ — (1) Pay {U}. (2) Destroy target Knight\$ and it can't be regenerated."
            );
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (event.isMode(2)) {
                destroy(game, event);
            } else if (event.isMode(1)) {
                final MagicEvent costEvent = cost(event.getSource(), event.getPlayer());
                game.addEvent(costEvent.isSatisfied() ? costEvent : new MagicEvent(
                    event.getSource(),
                    choice,
                    destroy,
                    "Destroy target Knight\$ and it can't be regenerated."
                ));
            }
        }
    }
]
