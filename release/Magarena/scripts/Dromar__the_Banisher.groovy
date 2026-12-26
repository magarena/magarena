def action = {
    final MagicGame game, final MagicEvent event ->
    final MagicColor color=MagicColor.values()[event.getRefInt()];
    final MagicPermanentList all = new MagicPermanentList();
    CREATURE.filter(event) each {
        if (it.hasColor(color)) {
            all.add(it);
        }
    }
    game.doAction(new RemoveAllFromPlayAction(all, MagicLocationType.OwnersHand));
}

[
    new ThisCombatDamagePlayerTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent,final MagicDamage damage) {
            return new MagicEvent(
                permanent,
                MagicMayChoice.Pay("{2}{U}", MagicColorChoice.UNSUMMON_INSTANCE),
                this,
                "PN may\$ pay {2}{U}. If PN does, choose a color\$. " +
                "Return all creatures of that color to their owner's hand."
            );
        }

        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (event.isYes()) {
                event.payCost(game, new MagicInteger(event.getChosenColor().ordinal()), action);
            }
        }
    }
]
