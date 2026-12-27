package magic.model.event;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.action.TapAction;
import magic.model.choice.MagicChoice;
import magic.model.condition.MagicCondition;
import magic.model.target.MagicDefaultTargetPicker;

public class MagicTapEnchantedEvent extends MagicEvent {

    public MagicTapEnchantedEvent(final MagicPermanent permanent) {
        super(
            permanent,
            permanent.getController(),
            MagicChoice.NONE,
            MagicDefaultTargetPicker.create(),
            permanent.getEnchantedPermanent(),
            EVENT_ACTION,
            "Tap RN.",
            sourceHas(MagicCondition.ENCHANTED_IS_UNTAPPED_CONDITION)
        );
    }

    private static final MagicEventAction EVENT_ACTION = (final MagicGame game, final MagicEvent event) ->
        game.doAction(new TapAction(event.getRefPermanent()));
}
