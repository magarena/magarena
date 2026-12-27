package magic.model.event;

import magic.model.MagicGame;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.MagicTuple;
import magic.model.choice.MagicTargetChoice;
import magic.model.condition.MagicConditionFactory;
import magic.model.target.MagicDefaultTargetPicker;

public class MagicRepeatedCostEvent extends MagicEvent {

    private static final MagicEventAction action = (final MagicGame game, final MagicEvent event) -> {
        final MagicTuple tup = event.getRefTuple();
        final MagicChainEventFactory factory = tup.getChainEventFactory(1);
        final MagicEvent ev = factory.getEvent(event);
        ev.executeEvent(game, event.getChosen());
        final int amt = tup.getInt(0);
        for (int i = 0; i < amt; i++) {
            game.addNextCostEvent(ev);
        }
    };

    public MagicRepeatedCostEvent(final MagicSource source, final MagicTargetChoice targetChoice, final int amt, final MagicChainEventFactory factory) {
        this(source, source.getController(), targetChoice, amt, factory);
    }

    public MagicRepeatedCostEvent(final MagicSource source, final MagicPlayer player, final MagicTargetChoice targetChoice, final int amt, final MagicChainEventFactory factory) {
        super(
            source,
            player,
            targetChoice,
            MagicDefaultTargetPicker.create(),
            new MagicTuple(amt - 1, factory),
            action,
            factory.getEvent(source, targetChoice).getDescription(),
            sourceHas(MagicConditionFactory.YouHaveAtLeast(targetChoice.getFilter(), amt))
        );
    }
}
