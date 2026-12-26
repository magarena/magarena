package magic.model.event;

import java.util.List;
import java.util.function.Function;

import magic.grammar.RulesText;
import magic.model.MagicSource;
import magic.model.RuleMatch;

public class MagicRegularCostEvent implements MagicMatchedCostEvent {

    private final MagicCostEvent costEvent;
    private final Function<MagicSource, MagicEvent> event;

    public MagicRegularCostEvent(final String aCost) {
        this(RulesText.parser().cost(aCost));
    }

    private MagicRegularCostEvent(final MagicRegularCostEvent cost) {
        costEvent = cost.costEvent;
        event = cost.event;
    }

    public MagicRegularCostEvent(final MagicCostEvent aCostEvent, final RuleMatch aArg) {
        costEvent = aCostEvent;
        event = aCostEvent.getEvent(aArg);
    }

    @Override
    public MagicEvent getEvent(final MagicSource source) {
        return event.apply(source);
    }

    @Override
    public boolean isIndependent() {
        return costEvent.isIndependent();
    }

    public static List<MagicMatchedCostEvent> buildCast(final String costs) {
        return RulesText.parser().costsToCast(costs);
    }

    public static List<MagicMatchedCostEvent> build(final String costs) {
        return RulesText.parser().costs(costs);
    }

    public static final MagicRegularCostEvent NONE = new MagicRegularCostEvent("{0}");
}
