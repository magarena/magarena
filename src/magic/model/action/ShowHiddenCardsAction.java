package magic.model.action;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import magic.model.MagicCard;
import magic.model.MagicCardList;
import magic.model.MagicGame;
import magic.model.MagicPlayer;

/**
 * Replaces the cards in hands and libraries that the AI does not know by those of a deal, see MagicGame.dealHiddenCards.
 * They are hidden again if it is undone.
 */
public class ShowHiddenCardsAction extends MagicAction {

    private final Map<Long, Long> deal;
    private final List<MagicCard> shown = new ArrayList<>();
    private final List<List<MagicCard>> oldCards = new ArrayList<>();

    public ShowHiddenCardsAction(final Map<Long, Long> aDeal) {
        deal = aDeal;
    }

    private static List<MagicCardList> getCards(final MagicGame game) {
        final List<MagicCardList> cards = new ArrayList<>();
        for (final MagicPlayer player : game.getPlayers()) {
            cards.add(player.getPrivateHand());
            cards.add(player.getLibrary());
        }
        return cards;
    }

    @Override
    public void doAction(final MagicGame game) {
        for (final MagicCardList cards : getCards(game)) {
            oldCards.add(List.copyOf(cards));
        }
        for (final MagicPlayer player : game.getPlayers()) {
            showCards(player);
        }
        for (final MagicCard card : shown) {
            card.setAIKnown(true);
        }
    }

    /**
     * Some cards may have become known or left since the deal was made. What was dealt such a card gets the one that was
     * dealt to it instead, so each of the others is still used once.
     */
    private void showCards(final MagicPlayer player) {
        final Map<Long, MagicCard> unknown = new HashMap<>();
        for (final MagicCard card : player.getUnknownCards()) {
            unknown.put(card.getId(), card);
        }
        for (final MagicCardList cards : List.of(player.getPrivateHand(), player.getLibrary())) {
            for (int i = 0; i < cards.size(); i++) {
                if (cards.get(i).isUnknown()) {
                    long id = cards.get(i).getId();
                    do {
                        // not in the deal if it was not hidden then
                        id = deal.getOrDefault(id, id);
                    } while (!unknown.containsKey(id));
                    cards.set(i, unknown.get(id));
                }
            }
        }
        shown.addAll(unknown.values());
    }

    @Override
    public void undoAction(final MagicGame game) {
        final List<MagicCardList> cards = getCards(game);
        for (int i = 0; i < cards.size(); i++) {
            Collections.copy(cards.get(i), oldCards.get(i));
        }
        for (final MagicCard card : shown) {
            card.setAIKnown(false);
        }
    }
}
