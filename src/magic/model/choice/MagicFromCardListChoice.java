package magic.model.choice;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import magic.exception.GameException;
import magic.exception.UndoClickedException;
import magic.model.IUIGameController;
import magic.model.MagicCard;
import magic.model.MagicCardList;
import magic.model.MagicGame;
import magic.model.MagicSource;
import magic.model.event.MagicEvent;
import magic.translate.MText;

public class MagicFromCardListChoice extends MagicChoice {

    // translatable UI text (prefix with _S).
    private static final String _S1 = "Choose up to 1 card";
    private static final String _S2 = "Choose up to %d cards";
    private static final String _S3 = "Choose a card";
    private static final String _S4 = "Choose %d cards";

    // the ids, as a choice is shared with copies of the game and the cards are not
    private final transient List<Long> showIds;
    private final transient List<Long> choiceIds;
    // for the hash code, as the ids are not always the same in the same state
    private final long showStateId;
    private final long choiceStateId;
    private final int amount;
    private final boolean upTo;

    public MagicFromCardListChoice(final List<MagicCard> showList, final String description) {
        this(new MagicCardList(), showList, 0, false, description);
    }

    public MagicFromCardListChoice(final List<MagicCard> choiceList, final int amount) {
        this(choiceList, choiceList, amount, false);
    }

    public MagicFromCardListChoice(final List<MagicCard> choiceList, final int amount, final String description) {
        this(choiceList, choiceList, amount, false, description);
    }

    public MagicFromCardListChoice(final List<MagicCard> choiceList, final int amount, final boolean upTo) {
        this(choiceList, choiceList, amount, upTo);
    }

    public MagicFromCardListChoice(final List<MagicCard> choiceList, final int amount, final boolean upTo, final String description) {
        this(choiceList, choiceList, amount, upTo, description);
    }

    public MagicFromCardListChoice(final List<MagicCard> choiceList, final List<MagicCard> showList, final int amount) {
        this(choiceList, showList, amount, false);
    }

    public MagicFromCardListChoice(final List<MagicCard> choiceList, final List<MagicCard> showList, final int amount, final String description) {
        this(choiceList, showList, amount, false, description);
    }

    public MagicFromCardListChoice(final List<MagicCard> choiceList, final List<MagicCard> showList, final int amount, final boolean upTo) {
        this(choiceList, showList, amount, upTo, "");
    }

    public MagicFromCardListChoice(final List<MagicCard> aChoiceList, final List<MagicCard> aShowList, final int aAmount, final boolean aUpTo, final String description) {
        super(genDescription(aAmount, description, aUpTo));
        choiceIds = getIds(aChoiceList);
        showIds = getIds(aShowList);
        choiceStateId = new MagicCardList(aChoiceList).getStateId();
        showStateId = new MagicCardList(aShowList).getStateId();
        amount = aAmount;
        upTo = aUpTo;
    }

    private static List<Long> getIds(final List<MagicCard> cards) {
        return cards.stream().map(MagicCard::getId).collect(Collectors.toUnmodifiableList());
    }

    private MagicCardList getChoiceList(final MagicGame game) {
        final MagicCardList cards = new MagicCardList();
        for (final long id : choiceIds) {
            final MagicCard card = game.getCard(id);
            if (card == MagicCard.NONE) {
                throw new GameException("Card " + id + " to choose not found", game);
            }
            cards.add(card);
        }
        return cards;
    }

    /** Without those that no longer exist, such as a token that was revealed as it died. */
    private MagicCardList getShowList(final MagicGame game) {
        final MagicCardList cards = new MagicCardList();
        for (final long id : showIds) {
            final MagicCard card = game.getCard(id);
            if (card != MagicCard.NONE) {
                cards.add(card);
            }
        }
        return cards;
    }

    private static String genDescription(final int amount, final String description, final boolean aUpTo) {
        final String paddedDesc = description.isEmpty() ? description : " " + description;

        if (amount == 0) {
            return description;
        } else if (aUpTo && amount == 1) {
            return _S1 + paddedDesc + ".";
        } else if (aUpTo && amount != 1) {
            return MText.get(_S2, amount) + paddedDesc + ".";
        } else if (!aUpTo && amount == 1) {
            return _S3 + paddedDesc + ".";
        } else {
            return MText.get(_S4, amount) + paddedDesc + ".";
        }
    }

    private void createOptions(
        final Collection<Object> options,
        final List<MagicCard> cList,
        final MagicCard[] cards,
        final int count,
        final int limit,
        final int index
    ) {

        if (count == limit) {
            options.add(new MagicCardChoiceResult(cards));
            return;
        }

        final int left = cList.size() - index;
        if (count + left < limit) {
            return;
        }

        cards[count] = cList.get(index);
        createOptions(options, cList, cards, count + 1, limit, index + 1);
        // it does not matter which of the unknown cards is chosen, these are next to each other
        int next = index + 1;
        while (cList.get(index).isUnknown() && next < cList.size() && cList.get(next).isUnknown()) {
            next++;
        }
        createOptions(options, cList, cards, count, limit, next);
    }

    private void createOptionsUpTo(
        final Collection<Object> options,
        final List<MagicCard> cList,
        final MagicCard[] cards,
        final int count,
        final int limit,
        final int index
    ) {

        if (index >= cList.size() || count >= limit) {
            final MagicCardChoiceResult result = new MagicCardChoiceResult(cards);
            //System.out.println("add " + result);
            options.add(result);
        } else {
            final MagicCard first = cList.get(index);
            int cnt = 0;
            for (int i = 0; index + i < cList.size() && cList.get(index + i).getContentId() == first.getContentId(); i++) {
                cnt++;
            }

            // use 1 to cnt copies of first
            for (int i = 0; i < cnt && count + i + 1 <= limit; i++) {
                cards[count + i] = cList.get(index + i);
                createOptionsUpTo(options, cList, cards, count + i + 1, limit, index + cnt);
            }

            // use 0 copies of first
            for (int i = 0; i < cnt && count + i + 1 <= limit; i++) {
                cards[count + i] = null;
            }

            createOptionsUpTo(options, cList, cards, count, limit, index + cnt);
        }
    }

    // FIXME: need to implement ordering of cards for AI, needed by scry
    @Override
    Collection<Object> getArtificialOptions(final MagicGame game, final MagicEvent event) {

        final List<Object> options = new ArrayList<>();
        final List<MagicCard> oList = getChoiceList(game);
        final List<Integer> seenBy = new ArrayList<>(oList.size());

        //reveal the cards, but not those that are hidden in the search of an AI
        for (final MagicCard card : oList) {
            seenBy.add(card.getSeenBy());
            if (card.isKnown()) {
                card.setSeenBy(MagicCard.SEEN_BY_ALL);
            }
        }

        final List<MagicCard> cList = new MagicCardList(oList);
        Collections.sort(cList);

        final int actualAmount = Math.min(amount, cList.size());
        if (actualAmount == 0) {
            options.add(new MagicCardChoiceResult());
        } else if (upTo) {
            createOptionsUpTo(options, cList, new MagicCard[actualAmount], 0, actualAmount, 0);
        } else {
            createOptions(options, cList, new MagicCard[actualAmount], 0, actualAmount, 0);
        }

        //hide the cards
        for (int i = 0; i < oList.size(); i++) {
            oList.get(i).setSeenBy(seenBy.get(i));
        }

        return options;
    }

    @Override
    public Object[] getPlayerChoiceResults(final IUIGameController controller, final MagicGame game, final MagicEvent event) throws UndoClickedException {
        final MagicSource source = event.getSource();

        final MagicCardChoiceResult result = new MagicCardChoiceResult();
        final MagicCardList showList = getShowList(game);
        final Set<Object> validCards = new HashSet<>(getChoiceList(game));
        int actualAmount = Math.min(amount, validCards.size());
        if (actualAmount == 0) {
            final String message = result.size() > 0 ? result.toString() + "|" + getDescription() : getDescription();
            controller.showCardsToChoose(showList);
            controller.focusViewers(5);
            controller.showMessage(source, message);
            controller.enableForwardButton();
            controller.waitForInput();
            controller.clearCardsToChoose();
            controller.focusViewers(0);
            return new Object[]{result};
        } else {
            for (; actualAmount > 0; actualAmount--) {
                final String message = result.size() > 0 ? result.toString() + "|" + getDescription() : getDescription();
                controller.showCardsToChoose(showList);
                controller.focusViewers(5);
                controller.disableActionButton(false);
                controller.setValidChoices(validCards, false);
                controller.showMessage(source, message);
                if (upTo) {
                    controller.enableForwardButton();
                }
                controller.waitForInput();
                if (controller.isActionClicked()) {
                    controller.clearCardsToChoose();
                    controller.focusViewers(0);
                    return new Object[]{result};
                }
                final MagicCard card = controller.getChoiceClicked();
                validCards.remove(card);
                result.add(card);
            }
        }
        controller.clearCardsToChoose();
        controller.focusViewers(0);
        return new Object[]{result};
    }

}
