package magic.grammar;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds all derivations of a text, unlike a parser that commits to the first
 * alternative that fits. More than one derivation means the grammar is ambiguous.
 * <p>
 * To be fast it leaves out whatever cannot go on with the next token.
 */
final class EarleyParser {
    // enough to tell unique from ambiguous and to show the difference
    private static final int LIMIT = 2;

    // symbols are numbered by their position in the list
    private final Map<String, Integer> ids = new HashMap<>();
    private final List<Symbol> symbols = new ArrayList<>();
    private final int start;
    // all symbols that can start with a word, or with a terminal that has to look at the text
    private final Map<String, BitSet> startWithWord = new HashMap<>();
    private final Map<Terminal, BitSet> startWithTerminal = new HashMap<>();

    EarleyParser(final Grammar grammar, final String aStart) {
        int items = 0;
        for (final Production production : grammar.getReachable(aStart)) {
            final int lhs = getId(production.getLhs());
            final int[] rhs = production.getRhs().stream().mapToInt(this::getId).toArray();
            symbols.get(lhs).rules.add(new Rule(production, lhs, rhs, items));
            symbols.get(rhs[0]).starts.add(lhs);
            items += rhs.length + 1;
        }
        start = getId("<" + aStart + ">");
        for (int id = 0; id < symbols.size(); id++) {
            final Symbol symbol = symbols.get(id);
            final Terminal terminal = grammar.getTerminal(symbol.name);
            final BitSet started = new BitSet();
            addStarted(id, started);
            if (terminal != null && !terminal.isVocabulary()) {
                symbol.terminal = terminal;
                startWithTerminal.put(terminal, started);
            } else if (symbol.rules.isEmpty()) {
                for (final String word : terminal == null ? Collections.singletonList(symbol.name) : terminal.getSamples()) {
                    startWithWord.computeIfAbsent(word, key -> new BitSet()).or(started);
                }
            }
        }
    }

    private int getId(final String name) {
        return ids.computeIfAbsent(name, key -> {
            symbols.add(new Symbol(name));
            return symbols.size() - 1;
        });
    }

    private void addStarted(final int id, final BitSet started) {
        if (!started.get(id)) {
            started.set(id);
            symbols.get(id).starts.forEach(parent -> addStarted(parent, started));
        }
    }

    /** Returns no tree if the text is not in the language, one if it is unique, two if it is ambiguous. */
    List<ParseTree> parse(final String text) {
        return new Run(new Tokens(text)).parse();
    }

    /** The state of parsing one text. */
    private final class Run {
        private final Tokens tokens;
        private final int size;
        private final List<List<Item>> chart = new ArrayList<>();
        private final List<Set<Integer>> seen = new ArrayList<>();
        // the items at each position by the rule they need next, as searching the chart for them is slow
        private final List<Map<Integer, List<Item>>> waiting = new ArrayList<>();
        // the symbols that can start at each position, null if not known yet
        private final List<BitSet> startable = new ArrayList<>();
        // where a symbol can end, by the symbol and where it starts
        private final Map<Integer, BitSet> ends = new HashMap<>();
        private final Map<Long, List<ParseTree>> memo = new HashMap<>();

        Run(final Tokens aTokens) {
            tokens = aTokens;
            size = tokens.size();
            for (int i = 0; i <= size; i++) {
                chart.add(new ArrayList<>());
                seen.add(new HashSet<>());
                waiting.add(new HashMap<>());
                startable.add(null);
            }
        }

        List<ParseTree> parse() {
            symbols.get(start).rules.forEach(rule -> add(new Item(rule, 0, 0), 0));
            for (int pos = 0; pos <= size; pos++) {
                // items are appended while iterating
                for (int i = 0; i < chart.get(pos).size(); i++) {
                    advance(chart.get(pos).get(i), pos);
                }
            }
            return getEnds(start, 0).get(size) ? derive(start, 0, size) : Collections.emptyList();
        }

        private void advance(final Item item, final int pos) {
            if (item.isComplete()) {
                // there are no empty rules, so the chart at origin is final
                if (addEnd(item.rule.lhs, item.origin, pos)) {
                    waiting.get(item.origin).getOrDefault(item.rule.lhs, Collections.emptyList())
                        .forEach(parent -> add(parent.advance(), pos));
                }
                return;
            }
            final Symbol next = symbols.get(item.next());
            if (next.rules.isEmpty()) {
                // it is known to match
                final int end = next.terminal == null ? pos + 1 : next.terminal.match(tokens, pos);
                addEnd(item.next(), pos, end);
                add(item.advance(), end);
            } else {
                final List<Item> parents = waiting.get(pos).computeIfAbsent(item.next(), key -> new ArrayList<>());
                if (parents.isEmpty()) {
                    next.rules.forEach(rule -> add(new Item(rule, 0, pos), pos));
                }
                parents.add(item);
            }
        }

        private void add(final Item item, final int pos) {
            if ((item.isComplete() || canStart(item.next(), pos)) && seen.get(pos).add(getKey(item.rule, item.dot, item.origin))) {
                chart.get(pos).add(item);
            }
        }

        private int getKey(final Rule rule, final int dot, final int origin) {
            return (rule.firstItem + dot) * (size + 1) + origin;
        }

        private boolean canStart(final int symbol, final int pos) {
            if (startable.get(pos) == null) {
                final BitSet started = new BitSet();
                if (pos < size) {
                    started.or(startWithWord.getOrDefault(tokens.lower(pos), started));
                }
                startWithTerminal.forEach((terminal, others) -> {
                    if (terminal.match(tokens, pos) != -1) {
                        started.or(others);
                    }
                });
                startable.set(pos, started);
            }
            return startable.get(pos).get(symbol);
        }

        private BitSet getEnds(final int symbol, final int from) {
            return ends.computeIfAbsent(symbol * (size + 1) + from, key -> new BitSet());
        }

        private boolean addEnd(final int symbol, final int from, final int to) {
            final BitSet known = getEnds(symbol, from);
            final boolean isNew = !known.get(to);
            known.set(to);
            return isNew;
        }

        /** The first trees of a symbol that is known to be there. */
        private List<ParseTree> derive(final int id, final int from, final int to) {
            final long key = ((long)id * (size + 1) + from) * (size + 1) + to;
            List<ParseTree> trees = memo.get(key);
            if (trees == null) {
                trees = new ArrayList<>(1);
                final Symbol symbol = symbols.get(id);
                if (symbol.rules.isEmpty()) {
                    trees.add(new ParseTree(symbol.name, null, tokens.text(from, to), Collections.emptyList()));
                }
                for (final Rule rule : symbol.rules) {
                    if (seen.get(to).contains(getKey(rule, rule.rhs.length, from))) {
                        expand(rule, from, from, to, new ArrayList<>(rule.rhs.length), trees);
                    }
                }
                memo.put(key, trees);
            }
            return trees;
        }

        private void expand(
            final Rule rule, final int from, final int pos, final int to, final List<ParseTree> children, final List<ParseTree> trees
        ) {
            final int remaining = rule.rhs.length - children.size();
            if (remaining == 0) {
                if (trees.size() < LIMIT) {
                    trees.add(new ParseTree(symbols.get(rule.lhs).name, rule.production, tokens.text(from, to), new ArrayList<>(children)));
                }
                return;
            }
            // every symbol takes at least one token, and the last one takes the rest
            final int next = rule.rhs[children.size()];
            final BitSet possible = getEnds(next, pos);
            int end = possible.nextSetBit(remaining == 1 ? to : pos + 1);
            while (end != -1 && end <= to - remaining + 1 && trees.size() < LIMIT) {
                for (final ParseTree child : derive(next, pos, end)) {
                    children.add(child);
                    expand(rule, from, end, to, children, trees);
                    children.remove(children.size() - 1);
                }
                end = possible.nextSetBit(end + 1);
            }
        }
    }

    private static final class Symbol {
        private final String name;
        // null if it is known which words it matches
        private Terminal terminal;
        // empty for a terminal or word
        private final List<Rule> rules = new ArrayList<>();
        // the symbols with a rule that starts with this one
        private final List<Integer> starts = new ArrayList<>();

        Symbol(final String aName) {
            name = aName;
        }
    }

    private static final class Rule {
        private final Production production;
        private final int lhs;
        private final int[] rhs;
        // items are numbered as well, by rule and then by dot
        private final int firstItem;

        Rule(final Production aProduction, final int aLhs, final int[] aRhs, final int aFirstItem) {
            production = aProduction;
            lhs = aLhs;
            rhs = aRhs;
            firstItem = aFirstItem;
        }
    }

    private static final class Item {
        private final Rule rule;
        private final int dot;
        private final int origin;

        Item(final Rule aRule, final int aDot, final int aOrigin) {
            rule = aRule;
            dot = aDot;
            origin = aOrigin;
        }

        boolean isComplete() {
            return dot == rule.rhs.length;
        }

        int next() {
            return rule.rhs[dot];
        }

        Item advance() {
            return new Item(rule, dot + 1, origin);
        }
    }
}
