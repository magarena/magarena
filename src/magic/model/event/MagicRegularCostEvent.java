package magic.model.event;

import java.util.LinkedList;
import java.util.List;

import magic.grammar.RulesText;
import magic.model.ARG;
import magic.model.MagicSource;
import magic.model.RuleMatch;

public class MagicRegularCostEvent implements MagicMatchedCostEvent {

    private static final String COMMA = "\\s*,\\s*";

    private final RuleMatch arg;
    private final MagicCostEvent costEvent;

    public MagicRegularCostEvent(final String aCost) {
        if (RulesText.isGrammarEnabled()) {
            final MagicRegularCostEvent viaGrammar = (MagicRegularCostEvent)RulesText.viaGrammar().cost(aCost);
            costEvent = viaGrammar.costEvent;
            arg = viaGrammar.arg;
            return;
        }
        final String cost = capitalize(
            aCost.replaceAll("\\.$","")
                 .replaceAll("\\b(T|t)his " + ARG.THING + "( |\\.|'s|\\b)" + ARG.EVENQUOTES, "SN$3")
        );
        costEvent = MagicCostEvent.build(cost);
        arg = RuleMatch.of(costEvent.matched(cost));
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
        if (RulesText.isGrammarEnabled()) {
            return RulesText.viaGrammar().costsToCast(costs);
        }
        final String costsWithMana = costs.matches(".*" + ARG.MANACOST + ".*") ? costs : costs + ", {0}";
        return build(costsWithMana.replaceFirst(ARG.MANACOST, "alt mana cost $1"));
    }

    public static List<MagicMatchedCostEvent> build(final String costs) {
        if (RulesText.isGrammarEnabled()) {
            return RulesText.viaGrammar().costs(costs);
        }
        final List<MagicMatchedCostEvent> matched = new LinkedList<>();
        final String[] splitCosts = costs.split(COMMA);
        for (String cost : splitCosts) {
            matched.add(new MagicRegularCostEvent(cost));
        }
        return matched;
    }

    private static String capitalize(final String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    public static final MagicRegularCostEvent NONE = new MagicRegularCostEvent("{0}");
}
