[
    new MagicStatic(MagicLayer.Ability,CREATURE) {
        @Override
        public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent) {
            permanent.removeAbility(MagicAbility.Flying);
            permanent.removeAbility(MagicAbility.Islandwalk);
        }
    }
]
