[
    new MagicStatic(MagicLayer.Ability) {
        @Override
        public void modAbilityFlags(final MagicPermanent source,final MagicPermanent permanent) {
            permanent.addAbility(MagicAbility.CannotAttack);
            permanent.addAbility(MagicAbility.CannotBlock);
        }
        @Override
        public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
            return game.getNrOfPermanents(MagicType.Enchantment) >= 1;
        }
    }
]
