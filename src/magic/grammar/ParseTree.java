package magic.grammar;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One derivation of a piece of text. */
final class ParseTree implements GrammarMatch {
    private final String symbol;
    private final Production production;
    private final Tokens tokens;
    private final int from;
    private final int to;
    private final String text;
    private final List<ParseTree> children;
    // parsed when they are needed, as their text is not that of a part of this
    private List<ParseTree> riders;

    ParseTree(
        final String aSymbol, final Production aProduction, final Tokens aTokens, final int aFrom, final int aTo, final List<ParseTree> aChildren
    ) {
        symbol = aSymbol;
        production = aProduction;
        tokens = aTokens;
        from = aFrom;
        to = aTo;
        text = tokens.text(from, to);
        children = aChildren;
    }

    /** The same part of a text of which some tokens are replaced. */
    ParseTree with(final Tokens aTokens, final Object label, final List<ParseTree> aChildren, final List<ParseTree> aRiders) {
        final Production labelled = label == getLabel() ? production : production.withLabel(label);
        final ParseTree tree = new ParseTree(symbol, labelled, aTokens, from, to, aChildren);
        tree.riders = aRiders;
        return tree;
    }

    Tokens getTokens() {
        return tokens;
    }

    /** the position of its first token */
    int getFrom() {
        return from;
    }

    /** the position after its last token */
    int getTo() {
        return to;
    }

    /** the name of the rule or terminal in angle brackets, or the word itself */
    String getSymbol() {
        return symbol;
    }

    /** what the applied production means, null if it only gives structure */
    Object getLabel() {
        return production == null ? null : production.getLabel();
    }

    String getText() {
        return text;
    }

    /** the direct child captured under name, null if there is none */
    ParseTree child(final String name) {
        for (int i = 0; i < children.size(); i++) {
            if (name.equals(production.getCapture(i))) {
                return children.get(i);
            }
        }
        return null;
    }

    /** text of the direct child captured under name, null if there is none */
    String capture(final String name) {
        final ParseTree child = child(name);
        return child == null ? null : child.text;
    }

    @Override
    public ParseTree getEffect() {
        final ParseTree effect = child("effect");
        return effect != null && effect.symbol.equals("<" + EffectGrammar.WITH_RIDERS + ">") ? effect : null;
    }

    @Override
    public String group() {
        return text;
    }

    @Override
    public String group(final String name) {
        return capture(name);
    }

    /** what comes after an effect, only for a match of EffectGrammar.WITH_RIDERS */
    List<ParseTree> getRiders() {
        if (riders == null) {
            riders = EffectBuilder.matchRiders(this);
        }
        return riders;
    }

    List<ParseTree> getChildren() {
        return children;
    }

    /** all captured direct children by name */
    Map<String, ParseTree> children() {
        final Map<String, ParseTree> captured = new HashMap<>();
        for (int i = 0; i < children.size(); i++) {
            if (production.getCapture(i) != null) {
                captured.put(production.getCapture(i), children.get(i));
            }
        }
        return captured;
    }

    /** text of all captured direct children by name */
    Map<String, String> captures() {
        final Map<String, String> captures = new HashMap<>();
        for (int i = 0; i < children.size(); i++) {
            if (production.getCapture(i) != null) {
                captures.put(production.getCapture(i), children.get(i).text);
            }
        }
        return captures;
    }

    /** adds all productions used in this tree */
    void collectProductions(final Set<Production> used) {
        if (production != null) {
            used.add(production);
            for (final ParseTree child : children) {
                child.collectProductions(used);
            }
        }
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
