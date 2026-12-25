package magic.model.event;

import java.util.List;

import magic.grammar.RulesText;
import magic.model.MagicSource;
import magic.model.RuleMatch;

public class MagicRegularCostEvent implements MagicMatchedCostEvent {

    private final RuleMatch arg;
    private final MagicCostEvent costEvent;

    public MagicRegularCostEvent(final String aCost) {
        this(RulesText.parser().cost(aCost));
    }

    private MagicRegularCostEvent(final MagicRegularCostEvent cost) {
        this(cost.costEvent, cost.arg);
    }

    public MagicRegularCostEvent(final MagicCostEvent aCostEvent, final RuleMatch aArg) {
        costEvent = aCostEvent;
        arg = aArg;
    }

    @Override
    public MagicEvent getEvent(final MagicSource source) {
        return costEvent.toEvent(arg, source);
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
