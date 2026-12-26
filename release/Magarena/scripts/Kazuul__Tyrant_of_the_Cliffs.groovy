[
    new AttacksTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent,final MagicPermanent creature) {
            return permanent.isEnemy(creature) ?
                new MagicEvent(
                    permanent,
                    permanent.getOpponent(),
                    MagicMayChoice.Pay("{3}"),
                    permanent.getController(),
                    this,
                    "PN may\$ pay {3}. If PN doesn't, RN creates a 3/3 red Ogre creature token."
                ):
                MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (!event.payCost(game)) {
                game.doAction(new PlayTokenAction(event.getRefPlayer(),CardDefinitions.getToken("3/3 red Ogre creature token")));
            }
        }
    }
]
