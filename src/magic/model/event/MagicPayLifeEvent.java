package magic.model.event;

import magic.model.MagicGame;
import magic.model.MagicInteger;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.action.ChangeLifeAction;
import magic.model.choice.MagicChoice;
import magic.model.target.MagicDefaultTargetPicker;

public class MagicPayLifeEvent extends MagicEvent {

    private static final MagicEventAction EVENT_ACTION = (final MagicGame game, final MagicEvent event) ->
        game.doAction(new ChangeLifeAction(event.getPlayer(), -event.getRefInt()));

    public MagicPayLifeEvent(final MagicSource source,final int amount) {
        this(source, source.getController(), amount);
    }

    public MagicPayLifeEvent(final MagicSource source,final MagicPlayer player,final int amount) {
        super(
            source,
            player,
            MagicChoice.NONE,
            MagicDefaultTargetPicker.create(),
            new MagicInteger(amount),
            EVENT_ACTION,
            "Pay RN life.",
            event -> event.getPlayer().getLife() >= amount
        );
    }
}
