[
    new MagicCDA() {
        @Override
        public FixedSet<MagicSubType> getSubTypeFlags(final MagicGame game, final MagicPlayer player, final FixedSet<MagicSubType> flags) {
            return flags.withAll(MagicSubType.ALL_CREATURES);
        }
    }
]
