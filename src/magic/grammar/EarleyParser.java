package magic.grammar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Finds all derivations of a text, unlike a parser that commits to the first
 * alternative that fits. More than one derivation means the grammar is ambiguous.
 */
final class EarleyParser {
    // enough to tell unique from ambiguous and to show the difference
    private static final int LIMIT = 2;

    private final Grammar grammar;
    private final String start;

    EarleyParser(final Grammar aGrammar, final String aStart) {
        grammar = aGrammar;
        start = "<" + aStart + ">";
    }

    /** Returns no tree if the text is not in the language, one if it is unique, two if it is ambiguous. */
    List<ParseTree> parse(final String text) {
        final Tokens tokens = new Tokens(text);
        return new Derivations(tokens, recognize(tokens)).derive(start, 0, tokens.size());
    }

    private Set<Span> recognize(final Tokens tokens) {
        final int n = tokens.size();
        final List<List<Item>> chart = new ArrayList<>();
        final List<Set<Item>> seen = new ArrayList<>();
        // the items at each position by the rule they need next, as searching the chart for them is slow
        final List<Map<String, List<Item>>> waiting = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            chart.add(new ArrayList<>());
            seen.add(new HashSet<>());
            waiting.add(new HashMap<>());
        }
        final Set<Span> completed = new HashSet<>();

        for (final Production production : grammar.getProductions(start)) {
            add(chart, seen, 0, new Item(production, 0, 0));
        }
        for (int pos = 0; pos <= n; pos++) {
            // items are appended while iterating
            for (int i = 0; i < chart.get(pos).size(); i++) {
                final Item item = chart.get(pos).get(i);
                if (item.isComplete()) {
                    // there are no empty rules, so the chart at origin is final
                    final String lhs = item.production.getLhs();
                    if (completed.add(new Span(lhs, item.origin, pos))) {
                        for (final Item parent : waiting.get(item.origin).getOrDefault(lhs, Collections.emptyList())) {
                            add(chart, seen, pos, parent.advance());
                        }
                    }
                } else if (grammar.isRule(item.next())) {
                    final List<Item> parents = waiting.get(pos).computeIfAbsent(item.next(), symbol -> new ArrayList<>());
                    if (parents.isEmpty()) {
                        for (final Production production : grammar.getProductions(item.next())) {
                            add(chart, seen, pos, new Item(production, 0, pos));
                        }
                    }
                    parents.add(item);
                } else {
                    final int end = scan(tokens, item.next(), pos);
                    if (end != -1) {
                        add(chart, seen, end, item.advance());
                    }
                }
            }
        }
        return completed;
    }

    private static void add(final List<List<Item>> chart, final List<Set<Item>> seen, final int pos, final Item item) {
        if (seen.get(pos).add(item)) {
            chart.get(pos).add(item);
        }
    }

    private int scan(final Tokens tokens, final String symbol, final int pos) {
        final Terminal terminal = grammar.getTerminal(symbol);
        if (terminal != null) {
            return terminal.match(tokens, pos);
        }
        return pos < tokens.size() && tokens.lower(pos).equals(symbol) ? pos + 1 : -1;
    }

    private final class Derivations {
        private final Tokens tokens;
        private final Set<Span> completed;
        private final Map<Span, List<ParseTree>> memo = new HashMap<>();

        Derivations(final Tokens aTokens, final Set<Span> aCompleted) {
            tokens = aTokens;
            completed = aCompleted;
        }

        List<ParseTree> derive(final String symbol, final int from, final int to) {
            if (!grammar.isRule(symbol)) {
                return scan(tokens, symbol, from) == to ?
                    Collections.singletonList(new ParseTree(symbol, null, tokens.text(from, to), Collections.emptyList())) :
                    Collections.emptyList();
            }
            final Span span = new Span(symbol, from, to);
            if (!completed.contains(span)) {
                return Collections.emptyList();
            }
            List<ParseTree> trees = memo.get(span);
            if (trees == null) {
                trees = new ArrayList<>();
                for (final Production production : grammar.getProductions(symbol)) {
                    expand(production, 0, from, from, to, new ArrayList<>(), trees);
                }
                memo.put(span, trees);
            }
            return trees;
        }

        private void expand(
            final Production production,
            final int index,
            final int from,
            final int pos,
            final int to,
            final List<ParseTree> children,
            final List<ParseTree> trees
        ) {
            final int remaining = production.getRhs().size() - index;
            if (remaining == 0) {
                if (pos == to && trees.size() < LIMIT) {
                    trees.add(new ParseTree(production.getLhs(), production, tokens.text(from, to), new ArrayList<>(children)));
                }
                return;
            }
            // every symbol takes at least one token, and the last one takes the rest
            for (int end = remaining == 1 ? to : pos + 1; end <= to - remaining + 1 && trees.size() < LIMIT; end++) {
                if (end <= pos) {
                    return;
                }
                for (final ParseTree child : derive(production.getRhs().get(index), pos, end)) {
                    children.add(child);
                    expand(production, index + 1, from, end, to, children, trees);
                    children.remove(children.size() - 1);
                }
            }
        }
    }

    private static final class Item {
        private final Production production;
        private final int dot;
        private final int origin;

        Item(final Production aProduction, final int aDot, final int aOrigin) {
            production = aProduction;
            dot = aDot;
            origin = aOrigin;
        }

        boolean isComplete() {
            return dot == production.getRhs().size();
        }

        String next() {
            return production.getRhs().get(dot);
        }

        Item advance() {
            return new Item(production, dot + 1, origin);
        }

        @Override
        public boolean equals(final Object obj) {
            if (!(obj instanceof Item)) {
                return false;
            }
            final Item other = (Item)obj;
            return production == other.production && dot == other.dot && origin == other.origin;
        }

        @Override
        public int hashCode() {
            return (System.identityHashCode(production) * 31 + dot) * 31 + origin;
        }
    }

    private static final class Span {
        private final String symbol;
        private final int from;
        private final int to;

        Span(final String aSymbol, final int aFrom, final int aTo) {
            symbol = aSymbol;
            from = aFrom;
            to = aTo;
        }

        @Override
        public boolean equals(final Object obj) {
            if (!(obj instanceof Span)) {
                return false;
            }
            final Span other = (Span)obj;
            return symbol.equals(other.symbol) && from == other.from && to == other.to;
        }

        @Override
        public int hashCode() {
            return Objects.hash(symbol, from, to);
        }
    }
}
