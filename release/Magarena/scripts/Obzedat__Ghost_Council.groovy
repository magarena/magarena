def DelayedTrigger = {
    final MagicCard staleCard, final MagicPlayer stalePlayer ->
    final int playerIndex = stalePlayer.getIndex();
    final long cardId = staleCard.getId();
    final int ownerIndex = staleCard.getOwner().getIndex();
    return new AtUpkeepTrigger() {
        @Override
        public int hashCode() {
            return stateHash(playerIndex, cardId, ownerIndex);
        }
        @Override
        public boolean accept(final MagicPermanent permanent, final MagicPlayer upkeepPlayer) {
            return playerIndex == upkeepPlayer.getIndex();
        }
        @Override
        public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPlayer upkeepPlayer) {
            game.addDelayedAction(new RemoveTriggerAction(this));

            final MagicCard mappedCard = game.getPlayer(ownerIndex).getExile().getCard(cardId);

            return mappedCard.isInExile() ?
                new MagicEvent(
                    mappedCard,
                    this,
                    "Return SN to the battlefield under PN's control. It gains haste."
                ):
                MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            game.doAction(new PutOntoBattlefieldAction(
                MagicLocationType.Exile,
                event.getCard(),
                event.getPlayer(),
                [MagicPlayMod.HASTE]
            ));
        }
    };
}
[
    new AtEndOfTurnTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPlayer eotPlayer) {
            return permanent.isController(eotPlayer) ?
                new MagicEvent(
                    permanent,
                    new MagicMayChoice(),
                    this,
                    "PN may\$ exile SN. " +
                    "If PN does, return it to the battlefield under its owner's control at the beginning of PN's next upkeep. " +
                    "It gains haste."
                ):
                MagicEvent.NONE
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            if (event.isYes()) {
                game.doAction(new RemoveFromPlayAction(
                    event.getPermanent(),
                    MagicLocationType.Exile
                ));
                game.doAction(new AddTriggerAction(DelayedTrigger(
                    event.getPermanent().getCard(),
                    event.getPlayer()
                )));
            }
        }
    }
]
