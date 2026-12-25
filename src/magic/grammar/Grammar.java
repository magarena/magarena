package magic.grammar;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;

/**
 * A context-free grammar.
 * <p>
 * The right hand side of a rule is written as text in which plain words stand for
 * themselves, {@code <Name>} refers to a rule or terminal and {@code <arg:Name>}
 * does the same but also captures the matched text as arg.
 * <p>
 * The order of rules has no meaning: see {@link EarleyParser}.
 */
final class Grammar {
    private final Map<String, List<Production>> rules = new LinkedHashMap<>();
    private final Map<String, Terminal> terminals = new HashMap<>();
    // rules of parts that are complete
    private final Set<String> closed = new HashSet<>();

    /** Adds a part of the grammar. Its rules cannot have the name of a rule in another part, as they would be merged. */
    Grammar include(final Consumer<Grammar> part) {
        closed.addAll(rules.keySet());
        part.accept(this);
        return this;
    }

    Grammar terminal(final String name, final Terminal terminal) {
        if (terminals.put("<" + name + ">", terminal) != null) {
            throw new IllegalArgumentException("duplicate terminal " + name);
        }
        return this;
    }

    Grammar rule(final String name, final String... alternatives) {
        for (final String alternative : alternatives) {
            labelled(name, null, alternative);
        }
        return this;
    }

    Grammar labelled(final String name, final Object label, final String alternative) {
        if (closed.contains("<" + name + ">")) {
            throw new IllegalArgumentException("another part already has a rule " + name);
        }
        final List<String> rhs = new ArrayList<>();
        final List<String> captures = new ArrayList<>();
        for (final String part : alternative.trim().split("\\s+")) {
            final int colon = part.indexOf(':');
            final boolean captured = part.startsWith("<") && colon > 0;
            rhs.add(captured ? "<" + part.substring(colon + 1) : part);
            captures.add(captured ? part.substring(1, colon) : null);
        }
        rules.computeIfAbsent("<" + name + ">", k -> new ArrayList<>())
            .add(new Production("<" + name + ">", rhs, captures, label));
        return this;
    }

    List<Production> getProductions(final String symbol) {
        return rules.getOrDefault(symbol, Collections.emptyList());
    }

    /** All productions that can be part of a sentence derived from the rule with the given name. */
    Set<Production> getReachable(final String name) {
        final Set<Production> reachable = new LinkedHashSet<>();
        addReachable("<" + name + ">", reachable);
        return reachable;
    }

    private void addReachable(final String symbol, final Set<Production> reachable) {
        for (final Production production : getProductions(symbol)) {
            if (reachable.add(production)) {
                production.getRhs().forEach(part -> addReachable(part, reachable));
            }
        }
    }

    boolean isRule(final String symbol) {
        return rules.containsKey(symbol);
    }

    Terminal getTerminal(final String symbol) {
        return terminals.get(symbol);
    }

    /** Checks that every reference resolves and that no rule can derive just itself. */
    Grammar validate() {
        for (final List<Production> alternatives : rules.values()) {
            final Set<List<String>> seen = new HashSet<>();
            for (final Production production : alternatives) {
                if (terminals.containsKey(production.getLhs())) {
                    throw new IllegalStateException("both rule and terminal: " + production);
                }
                if (!seen.add(production.getRhs())) {
                    throw new IllegalStateException("duplicate alternative: " + production);
                }
                for (final String symbol : production.getRhs()) {
                    if (symbol.isEmpty()) {
                        throw new IllegalStateException("empty alternative: " + production);
                    }
                    if (symbol.startsWith("<") && !isRule(symbol) && !terminals.containsKey(symbol)) {
                        throw new IllegalStateException("undefined symbol " + symbol + " in " + production);
                    }
                }
            }
        }
        for (final String symbol : rules.keySet()) {
            checkUnitCycle(symbol, new HashSet<>());
        }
        return this;
    }

    private void checkUnitCycle(final String symbol, final Set<String> path) {
        if (!path.add(symbol)) {
            throw new IllegalStateException("rule derives itself: " + symbol);
        }
        for (final Production production : getProductions(symbol)) {
            if (production.getRhs().size() == 1) {
                checkUnitCycle(production.getRhs().get(0), path);
            }
        }
        path.remove(symbol);
    }

    /** Random text derived from the rule with the given name. */
    String generate(final String name, final Random random) {
        return generate(name, random, 10);
    }

    /** With less depth the text is simpler, as rules below it use their first alternative. */
    String generate(final String name, final Random random, final int depth) {
        return expand("<" + name + ">", random, depth, Collections.emptyList());
    }

    /** Random text derived from the rule with the given name, for which the given production is used, with the depth counted from there. */
    String generateWith(final Production production, final String name, final Random random, final int depth) {
        return expand("<" + name + ">", random, depth, getPath("<" + name + ">", production));
    }

    /** The shortest way to get from a symbol to a production. */
    private List<Production> getPath(final String symbol, final Production target) {
        final Deque<List<Production>> paths = new ArrayDeque<>();
        final Set<Production> visited = new HashSet<>();
        paths.add(Collections.emptyList());
        while (!paths.isEmpty()) {
            final List<Production> path = paths.remove();
            final List<String> symbols = path.isEmpty() ? Collections.singletonList(symbol) : path.get(path.size() - 1).getRhs();
            for (final String next : symbols) {
                for (final Production production : getProductions(next)) {
                    if (visited.add(production)) {
                        final List<Production> longer = new ArrayList<>(path);
                        longer.add(production);
                        if (production == target) {
                            return longer;
                        }
                        paths.add(longer);
                    }
                }
            }
        }
        throw new IllegalArgumentException("not part of " + symbol + ": " + target);
    }

    /** Uses the productions of the path first, one after the other. */
    private String expand(final String symbol, final Random random, final int depth, final List<Production> path) {
        if (terminals.containsKey(symbol)) {
            final List<String> samples = terminals.get(symbol).getSamples();
            return samples.get(random.nextInt(samples.size()));
        }
        if (!isRule(symbol)) {
            return symbol;
        }
        // stop recursion by falling back to the first alternative, which is never recursive
        final List<Production> options = getProductions(symbol);
        final Production production = path.isEmpty() ? options.get(depth > 0 ? random.nextInt(options.size()) : 0) : path.get(0);
        List<Production> rest = path.isEmpty() ? path : path.subList(1, path.size());
        final StringBuilder sb = new StringBuilder();
        for (final String part : production.getRhs()) {
            final boolean isOnPath = !rest.isEmpty() && rest.get(0).getLhs().equals(part);
            final String text = expand(part, random, isOnPath ? depth : depth - 1, isOnPath ? rest : Collections.emptyList());
            if (isOnPath) {
                rest = Collections.emptyList();
            }
            final boolean isJoined = sb.length() == 0 || text.matches("[,.:~\u2014]( .*)?") || "~\u2014".indexOf(sb.charAt(sb.length() - 1)) != -1;
            sb.append(isJoined ? "" : " ").append(text);
        }
        return sb.toString();
    }
}
