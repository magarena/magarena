package magic.model.event;

import magic.model.MagicGame;
import magic.model.MagicInteger;
import magic.model.MagicPermanent;
import magic.model.MagicSource;
import magic.model.action.TapAction;
import magic.model.choice.MagicTargetChoice;
import magic.model.target.MagicTapTargetPicker;

public class MagicCrewCostEvent extends MagicEvent {

    public MagicCrewCostEvent(final MagicSource source, final int n) {
        super(
            source,
            source.getController(),
            MagicTargetChoice.AN_UNTAPPED_CREATURE_YOU_CONTROL,
            MagicTapTargetPicker.Tap,
            new MagicInteger(n),
            EVENT_ACTION,
            "Tap an untapped creature you control$.",
            event -> getPower(event) >= n
        );
    }

    private static int getPower(final MagicEvent event) {
        return event.getTargetChoice().getPermanentFilter()
            .filter(event.getSource(), event.getPlayer())
            .stream()
            .mapToInt(it -> it.getPower())
            .sum();
    }

    public static final MagicEventAction EVENT_ACTION = (final MagicGame game, final MagicEvent event) -> {
        event.processTargetPermanent(game, (final MagicPermanent it) -> {
            game.doAction(new TapAction(it));
            final int n = event.getRefInt() - it.getPower();
            if (n > 0) {
                game.addNextCostEvent(new MagicCrewCostEvent(event.getSource(), n));
            }
        });
    };
}
