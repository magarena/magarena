[
    new MagicStatic(MagicLayer.ModPT, CREATURE_YOU_CONTROL) {
        @Override
        public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness pt) {
            if (permanent.getController().getNrOfPermanents(MagicType.Creature) == 1) {
                pt.add(2,0);
            }
        }
    },
    new MagicStatic(MagicLayer.Ability, CREATURE_YOU_CONTROL) {
        @Override
        public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent) {
            if (permanent.getController().getNrOfPermanents(MagicType.Creature) == 1) {
                permanent.addAbility(MagicAbility.Deathtouch);
                permanent.addAbility(MagicAbility.Lifelink);
            }
        }
    }
]
