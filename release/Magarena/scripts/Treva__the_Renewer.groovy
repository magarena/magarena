[
    new ThisCombatDamagePlayerTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent,final MagicDamage damage) {
            return new MagicEvent(
                permanent,
                MagicMayChoice.Pay("{2}{W}", MagicColorChoice.MOST_INSTANCE),
                this,
                "PN may\$ pay {2}{W}. If PN does, he or she chooses a color\$, "+
                "then gains 1 life for each permanent of that color."
            );
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (event.payCost(game)) {
                int life=0;
                final MagicPlayer player=event.getPlayer();
                final MagicColor color=event.getChosenColor();
                PERMANENT.filter(event) each {
                    if (it.hasColor(color)) {
                        life++;
                    }
                }
                game.doAction(new ChangeLifeAction(player,life));
            }
        }
    }
]
