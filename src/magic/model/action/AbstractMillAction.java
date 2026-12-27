package magic.model.action;

import java.util.Collections;
import java.util.List;

import magic.ai.ArtificialScoringSystem;
import magic.model.MagicCard;
import magic.model.MagicGame;
import magic.model.MagicLocationType;
import magic.model.MagicMessage;
import magic.model.MagicPlayer;

/**
 * Ancestor of various library-milling actions
 */
public abstract class AbstractMillAction extends MagicAction {
    protected final MagicPlayer player;
    private List<MagicCard> milledCards = Collections.emptyList();

    protected AbstractMillAction(final MagicPlayer player) {
        this.player = player;
    }

    /** @return the cards that would be milled now */
    protected abstract List<MagicCard> getCardsToMill();

    /** @return the cards that were milled when this action was done, also if they did not end up in the graveyard */
    public List<MagicCard> getMilledCards() {
        return milledCards;
    }

    @Override
    public void undoAction(final MagicGame game) {
    }

    protected String getMillDescription(int finalCount) {
        return String.format("top %d cards", finalCount);
    }

    @Override
    public void doAction(final MagicGame game) {
        milledCards = getCardsToMill();
        for (final MagicCard card : milledCards) {
            game.doAction(new ShiftCardAction(
                card,
                MagicLocationType.OwnersLibrary,
                MagicLocationType.Graveyard
            ));
        }
        final int count = milledCards.size();
        if (count > 0) {
            setScore(player,ArtificialScoringSystem.getMillScore(count));
            game.logAppendMessage(
                player,
                String.format(
                    "%s puts the %s of his or her library into his or her graveyard. (%s)",
                    player,
                    getMillDescription(count),
                    count > 5 ? "..." : MagicMessage.getTokenizedCardNames(milledCards)
                )
            );
        }
    }
}
