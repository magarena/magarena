def choice = {
    final MagicSubType subType ->
    return new MagicTargetChoice(
        card(subType).from(MagicTargetType.Graveyard),
        "a ${subType.name()} card from your graveyard"
    );
}

def choices = [
    (MagicSubType.Pirate): choice(MagicSubType.Pirate),
    (MagicSubType.Vampire): choice(MagicSubType.Vampire),
    (MagicSubType.Dinosaur): choice(MagicSubType.Dinosaur),
    (MagicSubType.Merfolk): choice(MagicSubType.Merfolk)
];

def action = {
    final MagicGame game, final MagicEvent event ->
    event.processTargetCard(game, {
        game.doAction(new ShiftCardAction(it, MagicLocationType.Graveyard, MagicLocationType.OwnersHand));
    });
}

[
    new MagicSpellCardEvent() {
        @Override
        public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
            return new MagicEvent(
                cardOnStack,
                this,
                "Return a Pirate card from your graveyard to your hand, " +
                "then do the same for Vampire, Dinosaur, and Merfolk."
            );
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            choices.each({
                final MagicSubType subType, final MagicTargetChoice cardChoice ->
                game.addEvent(new MagicEvent(
                    event.getSource(),
                    cardChoice,
                    action,
                    "PN returns a ${subType.name()} card from PN's graveyard\$ to PN's hand"
                ));
            });
        }
    }
]

