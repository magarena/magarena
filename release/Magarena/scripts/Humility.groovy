[
    new MagicStatic(MagicLayer.Ability,CREATURE) {
        @Override
        public boolean losesAbilities() {
            return true;
        }
    },

    new MagicStatic(MagicLayer.SetPT,CREATURE) {
        @Override
        public void modPowerToughness(final MagicPermanent source,final MagicPermanent permanent,final MagicPowerToughness pt) {
            pt.set(1,1);
        }
    }
]
