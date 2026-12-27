package magic.model.event;

import magic.model.MagicCardList;
import magic.model.MagicGame;
import magic.model.MagicLocationType;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.action.DrawAction;
import magic.model.action.ShuffleCardsIntoLibraryAction;
import magic.model.choice.MagicMulliganChoice;

public class MagicMulliganEvent extends MagicEvent {

    public MagicMulliganEvent(final MagicPlayer player) {
        this(player, 0);
    }

    private MagicMulliganEvent(final MagicPlayer player, final int mulligans) {
        super(
            MagicSource.NONE,
            player,
            new MagicMulliganChoice(),
            mulligans,
            EVENT_ACTION,
            "PN may$ take a mulligan."
        );
    }

    /** Is the number of cards the player has left after keeping the current hand. */
    public static int getKeptHandSize(final MagicEvent event) {
        return event.getPlayer().getHandSize() - event.getRefInt();
    }

    private static final MagicEventAction EVENT_ACTION = (final MagicGame game, final MagicEvent event) -> {
        final MagicPlayer player = event.getPlayer();
        final int mulligans = event.getRefInt();
        if (event.isYes()) {
            final MagicCardList hand = new MagicCardList(player.getHand());
            game.doAction(new ShuffleCardsIntoLibraryAction(hand, MagicLocationType.OwnersHand));
            game.doAction(new DrawAction(player, hand.size()));
            game.addEvent(new MagicMulliganEvent(player, mulligans + 1));
        } else {
            for (int i = 0; i < mulligans; i++) {
                game.addEvent(new MagicTuckCardEvent(event.getSource(), player));
            }
        }
    };
}
