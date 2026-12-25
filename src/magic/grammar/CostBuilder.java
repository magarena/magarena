package magic.grammar;

import java.util.ArrayList;
import java.util.List;

import magic.model.RuleMatch;
import magic.model.event.MagicCostEvent;
import magic.model.event.MagicMatchedCostEvent;
import magic.model.event.MagicRegularCostEvent;

/** Builds the costs that are described by {@link CostGrammar}. */
final class CostBuilder {

    private CostBuilder() {}

    /** The costs of a list, which has "costs" for all but the "last". */
    static List<ParseTree> inOrder(final ParseTree costs) {
        final List<ParseTree> inOrder = new ArrayList<>();
        for (ParseTree tree = costs; tree != null; tree = tree.child("costs")) {
            inOrder.add(0, tree.child("last"));
        }
        return inOrder;
    }

    static MagicMatchedCostEvent build(final ParseTree cost) {
        return new MagicRegularCostEvent((MagicCostEvent)cost.getLabel(), cost);
    }

    /** The costs to cast a spell for, in which the mana takes the place of its mana cost. */
    static List<MagicMatchedCostEvent> buildCast(final ParseTree costs) {
        final List<MagicMatchedCostEvent> events = new ArrayList<>();
        boolean hasMana = false;
        for (final ParseTree cost : inOrder(costs)) {
            if (!hasMana && cost.getLabel() == MagicCostEvent.PayMana) {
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
        return new MagicRegularCostEvent(MagicCostEvent.AltManaCost, new RuleMatch() {
            @Override
            public String group() {
                return text;
            }
            @Override
            public String group(final String name) {
                return name.equals("manacost") ? mana : null;
            }
        });
    }
}
