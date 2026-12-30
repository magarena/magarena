package magic.model.action;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import magic.model.MagicCard;
import magic.model.MagicGame;
import magic.model.MagicPlayer;

/** Marks cards as seen, so that they are not hidden from the AI of a player that has seen them. */
public class AIRevealAction extends MagicAction {

    private final List<MagicCard> cards = new ArrayList<>();
    private final List<Integer> oldSeenBy = new ArrayList<>();
    private final int added;

    public AIRevealAction(final MagicCard... aCards) {
        this(Arrays.asList(aCards));
    }

    public AIRevealAction(final Collection<MagicCard> aCards) {
        this(aCards, MagicCard.SEEN_BY_ALL);
    }

    private AIRevealAction(final Collection<MagicCard> aCards, final int aAdded) {
        cards.addAll(aCards);
        added = aAdded;
    }

    /**
     * Only this player sees the cards. Those that are hidden in the search of an AI stay so, as it can not know what it will
     * see when it looks at them later.
     */
    public static AIRevealAction Look(final MagicPlayer player, final Collection<MagicCard> aCards) {
        return new AIRevealAction(aCards.stream().filter(MagicCard::isKnown).toList(), 1 << player.getIndex());
    }

    /** Only this player sees the card. Also if it was hidden, as the player has chosen it and so knows what it is. */
    public static AIRevealAction Found(final MagicPlayer player, final MagicCard card) {
        return new AIRevealAction(List.of(card), 1 << player.getIndex());
    }

    @Override
    public void doAction(final MagicGame game) {
        for (final MagicCard card : cards) {
            oldSeenBy.add(card.getSeenBy());
            card.setSeenBy(card.getSeenBy() | added);
        }
    }

    @Override
    public void undoAction(final MagicGame game) {
        // backwards, as a card can be in it twice
        for (int i = cards.size() - 1; i >= 0; i--) {
            cards.get(i).setSeenBy(oldSeenBy.get(i));
        }
    }
}
