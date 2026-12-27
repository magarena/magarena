[
    new MagicStatic(MagicLayer.Ability) {
        @Override
        public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent) {
            permanent.addAbility(MagicAbility.CannotAttack);
        }
        @Override
        public boolean condition(final MagicGame game, final MagicPermanent source, final MagicPermanent target) {
            return game.getDefendingPlayer().controlsPermanent(UNTAPPED_LAND);
        }
    },

    new MagicStatic(MagicLayer.Ability) {
        @Override
        public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent) {
            permanent.addAbility(MagicAbility.CannotBlock);
        }
        @Override
        public boolean condition(final MagicGame game, final MagicPermanent source, final MagicPermanent target) {
            return source.getController().controlsPermanent(UNTAPPED_LAND);
        }
    }
]
