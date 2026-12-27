[
    new MagicStatic(MagicLayer.Ability, KALDRA_EQUIPMENT) {
        @Override
        public void modAbilityFlags(final MagicPermanent source,final MagicPermanent permanent) {
            permanent.addAbility(MagicAbility.Indestructible);
        }
    }
]
