package magic.model.event;

import magic.model.MagicCounterType;
import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicTuple;
import magic.model.action.ChangeCountersAction;
import magic.model.choice.MagicChoice;
import magic.model.condition.MagicConditionFactory;
import magic.model.target.MagicDefaultTargetPicker;

public class MagicRemoveCounterEvent extends MagicEvent {

    public MagicRemoveCounterEvent(final MagicPermanent permanent,final MagicCounterType counterType,final int amount) {
        super(
            permanent,
            permanent.getController(),
            MagicChoice.NONE,
            MagicDefaultTargetPicker.create(),
            new MagicTuple(amount, counterType),
            EVENT_ACTION,
            genDescription(permanent,counterType,amount),
            sourceHas(MagicConditionFactory.CounterAtLeast(counterType, amount))
        );
    }

    private static final MagicEventAction EVENT_ACTION = (final MagicGame game, final MagicEvent event) -> {
        final MagicTuple tup = event.getRefTuple();
        game.doAction(new ChangeCountersAction(
            event.getPlayer(),
            event.getPermanent(),
            tup.getCounterType(1),
            -tup.getInt(0)
        ));
    };

    private static String genDescription(final MagicPermanent permanent,final MagicCounterType counterType,final int amount) {
        final StringBuilder description=new StringBuilder("Remove ");
        if (amount==1) {
            description.append("a ").append(counterType.getName()).append(" counter");
        } else {
            description.append(amount).append(' ').append(counterType.getName()).append(" counters");
        }
        description.append(" from SN.");
        return description.toString();
    }
}
