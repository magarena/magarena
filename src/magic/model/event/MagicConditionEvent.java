package magic.model.event;

import magic.model.MagicSource;
import magic.model.choice.MagicChoice;
import magic.model.condition.MagicCondition;
import magic.model.target.MagicDefaultTargetPicker;

public class MagicConditionEvent extends MagicEvent {

    public MagicConditionEvent(final MagicSource source, final MagicCondition condition, final MagicEventAction eventAction) {
        super(
            source,
            source.getController(),
            MagicChoice.NONE,
            MagicDefaultTargetPicker.create(),
            NO_REF,
            eventAction,
            "",
            sourceHas(condition)
        );
    }
}
