package magic.model.event;

import magic.model.MagicGame;
import magic.model.MagicPayedCost;
import magic.model.action.PlayCardFromStackAction;
import magic.model.stack.MagicCardOnStack;

public class MagicPlayCardEvent {
    private MagicPlayCardEvent() {}

    public static MagicETBEvent create() {
        return INSTANCE;
    }

    private static final MagicETBEvent INSTANCE = new MagicETBEvent() {
        @Override
        public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
            return new MagicEvent(
                cardOnStack,
                this,
                "Put SN onto the battlefield."
            );
        }

        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            final PlayCardFromStackAction action = new PlayCardFromStackAction(event.getCardOnStack());
            game.doAction(action);
            // many effects can cause this, so look at the result
            if (action.getPermanent().isTapped()) {
                game.logAppendMessage(event.getPlayer(), "It enters tapped.");
            }
        }
    };
}
