// with hints, as for the AI, only what is blue now
def SPELL_HINT = new MagicStackFilterImpl() {
    @Override
    public boolean accept(final MagicSource source, final MagicPlayer player, final MagicItemOnStack item) {
        return item.isSpell();
    }
    @Override
    public List<MagicItemOnStack> filter(final MagicSource source, final MagicPlayer player, final MagicTargetHint targetHint) {
        return super.filter(source, player, targetHint).findAll({
            targetHint == MagicTargetHint.None || it.hasColor(MagicColor.Blue)
        });
    }
};

def PERMANENT_HINT = new MagicPermanentFilterImpl() {
    @Override
    public boolean accept(final MagicSource source, final MagicPlayer player, final MagicPermanent target) {
        return true;
    }
    @Override
    public List<MagicPermanent> filter(final MagicSource source, final MagicPlayer player, final MagicTargetHint targetHint) {
        return super.filter(source, player, targetHint).findAll({
            targetHint == MagicTargetHint.None || it.hasColor(MagicColor.Blue)
        });
    }
};

def choice = new MagicOrChoice(
    new MagicTargetChoice(SPELL_HINT, MagicTargetHint.Negative, "target spell"),
    new MagicTargetChoice(PERMANENT_HINT, MagicTargetHint.Negative, "target permanent")
);

[
    new MagicSpellCardEvent() {
        @Override
        public MagicEvent getEvent(final MagicCardOnStack cardOnStack, final MagicPayedCost payedCost) {
            return new MagicEvent(
                cardOnStack,
                choice,
                this,
                "Choose one\$ — (1) counter target spell if it's blue; " +
                "or (2) destroy target permanent if it's blue.\$"
            );
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (event.isMode(1)) {
                event.processTargetCardOnStack(game, {
                    if (it.hasColor(MagicColor.Blue)) {
                        game.doAction(new CounterItemOnStackAction(it));
                    }
                });
            } else if (event.isMode(2)) {
                event.processTargetPermanent(game, {
                    if (it.hasColor(MagicColor.Blue)) {
                        game.doAction(new DestroyAction(it));
                    }
                });
            }
        }
    }
]
