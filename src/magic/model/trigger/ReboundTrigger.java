package magic.model.trigger;

import magic.model.MagicCard;
import magic.model.MagicGame;
import magic.model.MagicLocationType;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.ValueHash;
import magic.model.action.CastCardAction;
import magic.model.action.RemoveTriggerAction;
import magic.model.choice.MagicMayChoice;
import magic.model.event.MagicEvent;

public class ReboundTrigger extends AtUpkeepTrigger {

    private final long cardId;
    private final long ownerId;

    public ReboundTrigger(final MagicCard card) {
        cardId = card.getId();
        ownerId = card.getOwner().getId();
    }

    @Override
    public int hashCode() {
        return ValueHash.of(this, cardId, ownerId);
    }

    @Override
    public boolean accept(final MagicPermanent permanent, final MagicPlayer upkeepPlayer) {
        return ownerId == upkeepPlayer.getId();
    }

    @Override
    public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent none,final MagicPlayer upkeepPlayer) {
        game.addDelayedAction(new RemoveTriggerAction(this));
        final MagicCard mappedCard = upkeepPlayer.getExile().getCard(cardId);
        return mappedCard.isInExile() ?
            new MagicEvent(
                mappedCard,
                upkeepPlayer,
                new MagicMayChoice(),
                this,
                "You may$ cast SN without paying its mana costs."
            ):
            MagicEvent.NONE;
    }
    @Override
    public void executeEvent(final MagicGame game, final MagicEvent event) {
        if (event.isYes() && event.getCard().isInExile()) {
            game.doAction(CastCardAction.WithoutManaCost(
                event.getPlayer(),
                event.getCard(),
                MagicLocationType.Exile,
                MagicLocationType.Graveyard
            ));
        }
    }
}
