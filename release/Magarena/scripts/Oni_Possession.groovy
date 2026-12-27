[
    new MagicStatic(MagicLayer.Type) {
        @Override
        public void modSubTypeFlags(final MagicPermanent permanent) {
            permanent.clearSubTypes();
            permanent.addSubType(MagicSubType.Demon);
            permanent.addSubType(MagicSubType.Spirit);
        }
        @Override
        public boolean accept(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
            return MagicStatic.acceptLinked(game, source, target);
        }
    }
]
