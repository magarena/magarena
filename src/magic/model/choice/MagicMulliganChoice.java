package magic.model.choice;

import java.util.Collection;
import java.util.List;

import magic.exception.UndoClickedException;
import magic.model.IUIGameController;
import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicGame;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.MagicType;
import magic.model.action.PlayCardAction;
import magic.model.event.MagicEvent;
import magic.model.event.MagicMulliganEvent;
import magic.model.phase.MagicMainPhase;

public class MagicMulliganChoice extends MagicChoice {

    public MagicMulliganChoice() {
        super("");
    }

    @Override
    Collection<Object> getArtificialOptions(final MagicGame game, final MagicEvent event) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<Object[]> getArtificialChoiceResults(final MagicGame game, final MagicEvent event) {
        final MagicPlayer player = event.getPlayer();

        int costSum = 0;
        // not from the library, as the cards there are hidden from the AI and have no cost
        for (final MagicCardDefinition card : player.getConfig().getDeck()) {
            if (card.isValid()) {
                costSum += card.getConvertedCost();
            }
        }

        // There is more fine tuning to be done here
        int minLands = 2;
        int maxLands = 3;
        if (costSum > 90) {
            minLands = 3;
            maxLands = 4;
        } else if(costSum > 70) {
            minLands = 2;
            maxLands = 4;
        }

        final int hand = MagicMulliganEvent.getKeptHandSize(event);

        if (hand <= 4) {
            return NO_CHOICE_LIST;
        }

        final MagicGame assumedGame = new MagicGame(game, player);
        final MagicPlayer assumedPlayer = assumedGame.getPlayer(player.getIndex());
        assumedGame.setPhase(MagicMainPhase.getFirstInstance());

        int numLands = 0;
        for (final MagicCard card : assumedPlayer.getHand()) {
            if (card.hasType(MagicType.Land)) {
                numLands++;
                assumedGame.doAction(new PlayCardAction(card, assumedPlayer));
            }
        }

        int playable = 0;
        for (final MagicCard card : assumedPlayer.getHand()) {
            if (!card.hasType(MagicType.Land) &&
                card.getCost().getCondition().accept(card)) {
                playable++;
            }
        }

        //System.err.println("MULLIGAN: hand=" + hand + " lands=" + numLands + " playable=" + playable);

        if ((hand >  6 && playable > 1) ||
            (hand <= 6 && playable > 0)) {
            return NO_CHOICE_LIST;
        } else if (numLands < minLands || numLands > maxLands) {
            return YES_CHOICE_LIST;
        } else {
            return NO_CHOICE_LIST;
        }
    }

    @Override
    public Object[] getPlayerChoiceResults(final IUIGameController controller, final MagicGame game, final MagicEvent event) throws UndoClickedException {
        final MagicPlayer player = event.getPlayer();
        final MagicSource source = event.getSource();

        if (MagicMulliganEvent.getKeptHandSize(event) <= 1) {
            return new Object[]{NO_CHOICE};
        }
        controller.disableActionButton(false);
        if (controller.getTakeMulliganChoice(source, player, event.getRefInt())) {
            return new Object[]{YES_CHOICE};
        }
        return new Object[]{NO_CHOICE};
    }

}
