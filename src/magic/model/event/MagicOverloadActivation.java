package magic.model.event;

import java.util.ArrayList;
import java.util.List;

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
    public Iterable<? extends MagicEvent> getCostEvent(final MagicCard source) {
        final List<MagicEvent> costEvent = new ArrayList<>();
        costEvent.add(MagicPayManaCostEvent.Cast(source, cost));
        costEvent.addAll(source.getCardDefinition().getAdditionalCostEvent(source));
        return costEvent;
    }
}
