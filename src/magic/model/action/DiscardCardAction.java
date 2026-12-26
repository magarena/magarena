package magic.model.action;

import magic.model.MagicCard;
import magic.model.MagicGame;
import magic.model.MagicLocationType;
import magic.model.MagicSource;

public class DiscardCardAction extends MagicAction {

    private final MagicCard card;
    private final MagicSource cause;
    private final MagicLocationType toLocation;

    public DiscardCardAction(final MagicCard aCard, final MagicSource aCause) {
        this(aCard, aCause, MagicLocationType.Graveyard);
    }

    public DiscardCardAction(final MagicCard aCard, final MagicSource aCause, final MagicLocationType aToLocation) {
        card = aCard;
        cause = aCause;
        toLocation = aToLocation;
    }

    @Override
    public void doAction(final MagicGame game) {
        game.doAction(new RemoveCardAction(card,MagicLocationType.OwnersHand));
        game.doAction(MoveCardAction.Discard(card, toLocation, cause));
    }

    @Override
    public void undoAction(final MagicGame game) {}
}
