package magic.grammar;

import java.util.List;

/** A single alternative of a grammar rule. */
final class Production {
    private final String lhs;
    private final List<String> rhs;
    private final List<String> captures;
    private final Object label;

    Production(final String aLhs, final List<String> aRhs, final List<String> aCaptures, final Object aLabel) {
        lhs = aLhs;
        rhs = aRhs;
        captures = aCaptures;
        label = aLabel;
    }

    Production withLabel(final Object aLabel) {
        return new Production(lhs, rhs, captures, aLabel);
    }

    String getLhs() {
        return lhs;
    }

    List<String> getRhs() {
        return rhs;
    }

    /** name under which the symbol at index is captured, null if it is not */
    String getCapture(final int index) {
        return captures.get(index);
    }

    /** what the production means, null if it only gives structure */
    Object getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return lhs + " -> " + String.join(" ", rhs);
    }
}
