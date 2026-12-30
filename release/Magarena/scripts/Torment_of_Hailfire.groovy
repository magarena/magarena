def choice = new MagicTargetChoice("a nonland permanent to sacrifice");

def loseLife = {
    final MagicGame game, final MagicEvent event ->
    game.doAction(new ChangeLifeAction(event.getPlayer(), -3));
}

def payOrLoseLife = {
    final MagicGame game, final MagicEvent event, final MagicEvent payment ->
    if (payment.isSatisfied()) {
        game.addEvent(payment);
    } else {
        loseLife(game, event);
    }
}

[
    new MagicSpellCardEvent() {
        @Override
        public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
            final int x = payedCost.getX();
            return new MagicEvent(
                cardOnStack,
                cardOnStack.getOpponent(),
                x,
                this,
                "Repeat the following process ${x} times. " +
                "PN loses 3 life unless PN sacrifices a nonland permanent or discards a card."
            );
        }
        // for the spell without a choice, and then for each of the RN times that are left
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (event.hasChoice()) {
                if (event.isMode(1)) {
                    loseLife(game, event);
                } else if (event.isMode(2)) {
                    payOrLoseLife(game, event, new MagicSacrificePermanentEvent(event.getPlayer(), choice));
                } else if (event.isMode(3)) {
                    payOrLoseLife(game, event, new MagicDiscardEvent(event.getPlayer()));
                }
            }
            // after the sacrifice or discard, so that the next choice is made without that card
            if (event.getRefInt() > 0) {
                game.addEvent(new MagicEvent(
                    event.getSource(),
                    event.getPlayer(),
                    new MagicOrChoice(
                        MagicChoice.NONE,
                        MagicChoice.NONE,
                        MagicChoice.NONE
                    ),
                    event.getRefInt() - 1,
                    this,
                    "Choose one\$ — (1) PN lose 3 life; " +
                    "or (2) PN sacrifices a nonland permanent; " +
                    "or (3) PN discards a card."
                ));
            }
        }
    }
]
