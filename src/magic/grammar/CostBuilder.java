package magic.grammar;

import java.util.ArrayList;
import java.util.List;

import magic.exception.ScriptParseException;
import magic.model.event.MagicCostEvent;
import magic.model.event.MagicMatchedCostEvent;
import magic.model.event.MagicRegularCostEvent;

/** Builds the costs that are described by {@link CostGrammar}. */
final class CostBuilder {

    private static final EarleyParser PARSER = new EarleyParser(AbilityGrammar.getGrammar(), "Costs");

    private CostBuilder() {}

    /** Throws ScriptParseException if the text is not a single cost, or is ambiguous. */
    static MagicRegularCostEvent buildOrThrow(final String text) {
        final ParseTree costs = match(text);
        if (costs.child("costs") != null) {
            throw new ScriptParseException("more than one cost \"" + text + "\"");
        }
        return build(costs.child("last"));
    }

    /** Throws ScriptParseException if the text is not a list of costs, or is ambiguous. */
    static List<MagicMatchedCostEvent> buildAllOrThrow(final String text) {
        final List<MagicMatchedCostEvent> events = new ArrayList<>();
        for (final ParseTree cost : inOrder(match(text))) {
            events.add(build(cost));
        }
        return events;
    }

    /** Likewise for the costs to cast a spell for. */
    static List<MagicMatchedCostEvent> buildCastOrThrow(final String text) {
        return buildCast(match(text));
    }

    private static ParseTree match(final String text) {
        final List<ParseTree> trees = ReferenceResolver.resolve(PARSER.parse(text));
        if (trees.size() != 1) {
            throw new ScriptParseException((trees.isEmpty() ? "unknown" : "ambiguous") + " cost \"" + text + "\"");
        }
        return trees.get(0);
    }

    /** The costs of a list, which has "costs" for all but the "last". */
    static List<ParseTree> inOrder(final ParseTree costs) {
        final List<ParseTree> inOrder = new ArrayList<>();
        for (ParseTree tree = costs; tree != null; tree = tree.child("costs")) {
            inOrder.add(0, tree.child("last"));
        }
        return inOrder;
    }

    static MagicRegularCostEvent build(final ParseTree cost) {
        return new MagicRegularCostEvent((MagicCostEvent)cost.getLabel(), cost);
    }

    /** The costs to cast a spell for, in which the mana takes the place of its mana cost. */
    static List<MagicMatchedCostEvent> buildCast(final ParseTree costs) {
        final List<MagicMatchedCostEvent> events = new ArrayList<>();
        boolean hasMana = false;
        for (final ParseTree cost : inOrder(costs)) {
            if (!hasMana && cost.getLabel() == MagicCostEvent.PayMana) {
                if (cost.capture("wordrun") != null) {
                    throw new ScriptParseException("unsupported cost to cast \"" + cost.getText() + "\"");
                }
                final String mana = cost.capture("manacost");
                events.add(manaToCast(cost.getText().replace(mana, "alt mana cost " + mana), mana));
                hasMana = true;
            } else {
                events.add(build(cost));
            }
        }
        if (!hasMana) {
            events.add(manaToCast("alt mana cost {0}", "{0}"));
        }
        return events;
    }

    private static MagicMatchedCostEvent manaToCast(final String text, final String mana) {
        return new MagicRegularCostEvent(MagicCostEvent.AltManaCost, new Arguments(text).with("manacost", mana));
    }
}
