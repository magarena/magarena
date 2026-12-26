def DelayedTrigger = {
    final MagicPermanent staleSource, final MagicPlayer stalePlayer, final MagicCard staleCard ->
    final MagicCardDefinition cardDef = staleSource.getCardDefinition();
    final int playerIndex = stalePlayer.getIndex();
    final long cardId = staleCard.getId();
    final int ownerIndex = staleCard.getOwner().getIndex();
    return new AtEndOfTurnTrigger() {
        @Override
        public int hashCode() {
            return stateHash(cardDef.hashCode(), playerIndex, cardId, ownerIndex);
        }
        @Override
        public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPlayer eotPlayer) {
            game.addDelayedAction(new RemoveTriggerAction(this));

            final MagicCard mappedCard = game.getPlayer(ownerIndex).getGraveyard().getCard(cardId);

            return mappedCard.isInGraveyard() ?
                new MagicEvent(
                    game.createDelayedSource(cardDef, game.getPlayer(playerIndex)),
                    mappedCard,
                    this,
                    "Return RN to the battlefield under PN's control with an additional +1/+1 counter on it. " +
                    "That creature is a black Zombie in addition to its other colors and types."
                ):
                MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            game.doAction(new ReanimateAction(
                event.getRefCard(),
                event.getPlayer(),
                [
                    MagicPlayMod.UNDYING,
                    MagicPlayMod.build("It is a black Zombie in addition to its other colors and types").get(0)
                ]
            ));
        }
    };
}

[
    new OtherDiesTrigger() {
        @Override
        public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent,final MagicPermanent otherPermanent) {
            return (otherPermanent.isCreature() && permanent.isEnemy(otherPermanent)) ?
                new MagicEvent(
                    permanent,
                    otherPermanent.getCard(),
                    this,
                    "Return RN to the battlefield under PN's control with an additional +1/+1 counter on it at the beginning of the next end step. " +
                    "That creature is a black Zombie in addition to its other colors and types."
                ) :
                MagicEvent.NONE;
        }
        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            game.doAction(new AddTriggerAction(DelayedTrigger(
                event.getPermanent(),
                event.getPlayer(),
                event.getRefCard()
            )));
        }
    }
]
