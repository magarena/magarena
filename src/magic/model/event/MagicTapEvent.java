package magic.model.event;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.action.TapAction;
import magic.model.choice.MagicChoice;
import magic.model.condition.MagicCondition;
import magic.model.target.MagicDefaultTargetPicker;

public class MagicTapEvent extends MagicEvent {

    public MagicTapEvent(final MagicPermanent permanent) {
        super(
            permanent,
            permanent.getController(),
            MagicChoice.NONE,
            MagicDefaultTargetPicker.create(),
            NO_REF,
            EVENT_ACTION,
            "Tap SN.",
            sourceHas(MagicCondition.CAN_TAP_CONDITION)
        );
    }

    private static final MagicEventAction EVENT_ACTION = (final MagicGame game, final MagicEvent event) ->
        game.doAction(new TapAction(event.getPermanent()));
}
