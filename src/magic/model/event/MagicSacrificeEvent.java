package magic.model.event;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.action.SacrificeAction;
import magic.model.choice.MagicChoice;
import magic.model.target.MagicDefaultTargetPicker;

public class MagicSacrificeEvent extends MagicEvent {

    public MagicSacrificeEvent(final MagicPermanent permanent) {
        super(
            permanent,
            permanent.getController(),
            MagicChoice.NONE,
            MagicDefaultTargetPicker.create(),
            NO_REF,
            EVENT_ACTION,
            "Sacrifice SN.",
            event -> event.getPermanent().isValid()
        );
    }

    private static final MagicEventAction EVENT_ACTION = (final MagicGame game, final MagicEvent event) ->
        game.doAction(new SacrificeAction(event.getPermanent()));
}
