package magic.grammar;

import java.util.List;

/** One derivation of a piece of text. */
final class ParseTree {
    private final String symbol;
    private final Production production;
    private final String text;
    private final List<ParseTree> children;

    ParseTree(final String aSymbol, final Production aProduction, final String aText, final List<ParseTree> aChildren) {
        symbol = aSymbol;
        production = aProduction;
        text = aText;
        children = aChildren;
    }

    /** the production that was applied, null for a terminal */
    Production getProduction() {
        return production;
    }

    String getText() {
        return text;
    }

    /** text of the direct child captured under name, null if there is none */
    String capture(final String name) {
        for (int i = 0; i < children.size(); i++) {
            if (name.equals(production.getCapture(i))) {
                return children.get(i).text;
            }
        }
        return null;
    }

    @Override
    public String toString() {
        if (production == null) {
            return "\"" + text + "\"";
        }
        final StringBuilder sb = new StringBuilder(symbol).append('(');
        for (int i = 0; i < children.size(); i++) {
            sb.append(i == 0 ? "" : " ").append(children.get(i));
        }
        return sb.append(')').toString();
    }
}
