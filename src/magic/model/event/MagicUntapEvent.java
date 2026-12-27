package magic.model.event;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.action.UntapAction;
import magic.model.choice.MagicChoice;
import magic.model.condition.MagicCondition;
import magic.model.target.MagicDefaultTargetPicker;

public class MagicUntapEvent extends MagicEvent {

    public MagicUntapEvent(final MagicPermanent permanent) {
        super(
            permanent,
            permanent.getController(),
            MagicChoice.NONE,
            MagicDefaultTargetPicker.create(),
            NO_REF,
            EVENT_ACTION,
            "Untap SN.",
            sourceHas(MagicCondition.CAN_UNTAP_CONDITION)
        );
    }

    private static final MagicEventAction EVENT_ACTION = (final MagicGame game, final MagicEvent event) ->
        game.doAction(new UntapAction(event.getPermanent()));
}
