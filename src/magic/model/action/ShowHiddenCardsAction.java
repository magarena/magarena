package magic.model.action;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.stack.MagicItemOnStack;

/**
 * Makes each card that the AI does not know the one of a deal, see MagicGame.dealHiddenCards, and shows it. The cards stay
 * where they are with the same id, as other objects refer to them. They are as before if it is undone.
 */
public class ShowHiddenCardsAction extends MagicAction {

    private final Map<Long, Long> deal;
    private final List<MagicCard> shown = new ArrayList<>();
    private final List<MagicCardDefinition> oldDefinitions = new ArrayList<>();

    public ShowHiddenCardsAction(final Map<Long, Long> aDeal) {
        deal = aDeal;
    }

    /** In all zones, as they may have been discarded, milled or exiled since the deal was made. */
    private void findUnknownCards(final MagicGame game) {
        for (final MagicPlayer player : game.getPlayers()) {
            for (final List<MagicCard> cards : List.of(player.getPrivateHand(), player.getLibrary(), player.getGraveyard(), player.getExile())) {
                cards.forEach(this::addUnknown);
            }
            for (final MagicPermanent permanent : player.getPermanents()) {
                addUnknown(permanent.getCard());
            }
        }
        for (final MagicItemOnStack item : game.getStack()) {
            if (item.getSource() instanceof MagicCard card) {
                addUnknown(card);
            }
        }
    }

    private void addUnknown(final MagicCard card) {
        if (card.isUnknown()) {
            shown.add(card);
            oldDefinitions.add(card.getHiddenDefinition());
        }
    }

    /**
     * Some cards may have become known since the deal was made. What was dealt such a card gets the one that was dealt to it
     * instead, so each of the others is still used once.
     */
    @Override
    public void doAction(final MagicGame game) {
        findUnknownCards(game);
        final Map<Long, MagicCardDefinition> unknown = new HashMap<>();
        for (int i = 0; i < shown.size(); i++) {
            unknown.put(shown.get(i).getId(), oldDefinitions.get(i));
        }
        for (final MagicCard card : shown) {
            long id = card.getId();
            do {
                // not in the deal if it was not hidden then
                id = deal.getOrDefault(id, id);
            } while (!unknown.containsKey(id));
            card.setHiddenDefinition(unknown.get(id));
            card.setAIKnown(true);
        }
    }

    @Override
    public void undoAction(final MagicGame game) {
        for (int i = 0; i < shown.size(); i++) {
            shown.get(i).setHiddenDefinition(oldDefinitions.get(i));
            shown.get(i).setAIKnown(false);
        }
    }
}
