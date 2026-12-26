def cost = {
    final MagicSource source, final MagicPlayer player ->
    return new MagicPayEnergyEvent(source, player, 2);
}

[
    new ThisAttacksTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent, final MagicPermanent attacker) {
            return cost(permanent, permanent.getController()).isSatisfied() ?
                new MagicEvent(
                    permanent,
                    new MagicOrChoice(
                        TARGET_CREATURE_YOUR_OPPONENT_CONTROLS,
                        MagicChoice.NONE,
                        MagicChoice.NONE
                    ),
                    this,
                    "Choose one\$ — (1) Pay {E}{E}, put a +1/+1 counter on SN and tap target creature defending player controls\$. " +
                    "(2) Pay {E}{E} and put a +1/+1 counter on SN. " +
                    "(3) Don't pay."
                ):
                MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            final MagicEvent costEvent = cost(event.getSource(), event.getPlayer());
            if ((event.isMode(1) || event.isMode(2)) && costEvent.isSatisfied()) {
                game.addEvent(costEvent);
                game.doAction(new ChangeCountersAction(event.getPlayer(), event.getPermanent(), MagicCounterType.PlusOne, 1));
                if (event.isMode(1)) {
                    event.processTargetPermanent(game, {
                        game.doAction(new TapAction(it));
                    });
                }
            }
        }
    }
]
