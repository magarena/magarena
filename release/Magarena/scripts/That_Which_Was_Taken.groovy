[
    new MagicStatic(MagicLayer.Ability, PERMANENT) {
        @Override
        public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent) {
            permanent.addAbility(MagicAbility.Indestructible);
        }
        @Override
        public boolean condition(final MagicGame game, final MagicPermanent source, final MagicPermanent target) {
            return target.hasCounters(MagicCounterType.Divinity);
        }
    }
]
