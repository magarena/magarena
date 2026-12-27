package magic.model.event;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.action.PlayAbilityAction;
import magic.model.choice.MagicChoice;
import magic.model.condition.MagicCondition;
import magic.model.target.MagicDefaultTargetPicker;

public class MagicPlayAbilityEvent extends MagicEvent {

    public MagicPlayAbilityEvent(final MagicPermanent source) {
        this(source, MagicCondition.ABILITY_ONCE_CONDITION);
    }

    public MagicPlayAbilityEvent(final MagicPermanent source, final MagicCondition condition) {
        super(
            source,
            source.getController(),
            MagicChoice.NONE,
            MagicDefaultTargetPicker.create(),
            NO_REF,
            EVENT_ACTION,
            "",
            sourceHas(condition)
        );
    }

    private static final MagicEventAction EVENT_ACTION = (final MagicGame game, final MagicEvent event) ->
        game.doAction(new PlayAbilityAction(event.getPermanent()));
}
