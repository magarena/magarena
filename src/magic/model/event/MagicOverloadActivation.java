package magic.model.event;

import java.util.Collections;

import magic.model.MagicCard;
import magic.model.MagicManaCost;
import magic.model.condition.MagicCondition;

public abstract class MagicOverloadActivation extends MagicHandCastActivation {

    private final MagicManaCost cost;

    public MagicOverloadActivation(final MagicTiming timing, final String aCost) {
        super(
            new MagicCondition[]{MagicCondition.CARD_CONDITION},
            new MagicActivationHints(timing, true),
            "Overload"
        );
        cost = MagicManaCost.create(aCost);
    }

    @Override
    public Iterable<? extends MagicEvent> getOwnCost(final MagicCard source) {
        return Collections.singletonList(MagicPayManaCostEvent.Cast(source, cost));
    }
}
