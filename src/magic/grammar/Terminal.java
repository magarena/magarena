package magic.grammar;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** A symbol that matches input directly, either one token or all of the remaining text. */
final class Terminal {
    private final Predicate<String> accepts;
    private final boolean tail;
    private final List<String> end;
    private final boolean cased;
    private final List<String> samples;
    private final boolean vocabulary;

    private Terminal(final Predicate<String> aAccepts, final boolean aTail, final boolean aCased, final Collection<String> aSamples) {
        this(aAccepts, aTail, Collections.<String>emptyList(), aCased, aSamples);
    }

    private Terminal(
        final Predicate<String> aAccepts,
        final boolean aTail,
        final List<String> aEnd,
        final boolean aCased,
        final Collection<String> aSamples
    ) {
        this(aAccepts, aTail, aEnd, aCased, aSamples, false);
    }

    private Terminal(
        final Predicate<String> aAccepts,
        final boolean aTail,
        final List<String> aEnd,
        final boolean aCased,
        final Collection<String> aSamples,
        final boolean aVocabulary
    ) {
        accepts = aAccepts;
        tail = aTail;
        end = aEnd;
        cased = aCased;
        samples = Arrays.asList(aSamples.toArray(new String[0]));
        vocabulary = aVocabulary;
    }

    /** one token out of a fixed vocabulary, ignoring case */
    static Terminal words(final Collection<String> words) {
        final Set<String> lower = new TreeSet<>();
        for (final String word : words) {
            lower.add(word.toLowerCase(Locale.ENGLISH));
        }
        return new Terminal(lower::contains, false, Collections.<String>emptyList(), false, lower, true);
    }

    /** accepts text that matches the regex as a whole */
    static Predicate<String> matching(final String regex) {
        final Pattern pattern = Pattern.compile(regex);
        return s -> pattern.matcher(s).matches();
    }

    /** one token accepted by a predicate, which is given the token in lower case */
    static Terminal token(final Predicate<String> accepts, final String... samples) {
        return new Terminal(accepts, false, false, Arrays.asList(samples));
    }

    /** one token accepted by a predicate, which is given the token as written */
    static Terminal cased(final Predicate<String> accepts, final String... samples) {
        return new Terminal(accepts, false, true, Arrays.asList(samples));
    }

    /** all of the remaining text, for parts of a sentence that the grammar does not look into yet */
    static Terminal tail(final Predicate<String> accepts, final String... samples) {
        return new Terminal(accepts, true, false, Arrays.asList(samples));
    }

    /** like tail, but only up to where the given words first appear outside of quotes */
    static Terminal tailBefore(final String end, final Predicate<String> accepts, final String... samples) {
        return new Terminal(accepts, true, Arrays.asList(end.split(" ")), false, Arrays.asList(samples));
    }

    /** text between double quotes, or single ones inside of those, which is a sentence of its own */
    static Terminal quoted(final String... samples) {
        return new Terminal(null, false, false, Arrays.asList(samples));
    }

    /** examples of matching text, used to generate sentences */
    List<String> getSamples() {
        return samples;
    }

    /** true if the samples are all that it matches, each of them a token in lower case */
    boolean isVocabulary() {
        return vocabulary;
    }

    /** returns the token position after the match, or -1 if there is no match at start */
    int match(final Tokens tokens, final int start) {
        if (start >= tokens.size()) {
            return -1;
        }
        if (accepts == null) {
            return matchQuoted(tokens, start);
        }
        if (tail) {
            final int last = findEnd(tokens, start);
            return last > start && accepts.test(tokens.text(start, last)) ? last : -1;
        }
        return accepts.test(cased ? tokens.text(start, start + 1) : tokens.lower(start)) ? start + 1 : -1;
    }

    private int findEnd(final Tokens tokens, final int start) {
        boolean inQuotes = false;
        for (int i = start; !end.isEmpty() && i + end.size() <= tokens.size(); i++) {
            if (tokens.lower(i).equals("\"")) {
                inQuotes = !inQuotes;
            } else if (!inQuotes && startsWithEnd(tokens, i)) {
                return i;
            }
        }
        return tokens.size();
    }

    private boolean startsWithEnd(final Tokens tokens, final int start) {
        for (int i = 0; i < end.size(); i++) {
            if (!tokens.lower(start + i).equals(end.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static int matchQuoted(final Tokens tokens, final int start) {
        if (tokens.lower(start).equals("\u2018")) {
            // the closing quote is only told apart from an apostrophe by the period before it
            for (int i = start + 1; i < tokens.size(); i++) {
                if (tokens.lower(i).endsWith(".'")) {
                    return i + 1;
                }
            }
            return -1;
        }
        if (!tokens.lower(start).equals("\"")) {
            return -1;
        }
        for (int end = start + 1; end < tokens.size(); end++) {
            if (tokens.lower(end).equals("\"")) {
                return end > start + 1 ? end + 1 : -1;
            }
        }
        return -1;
    }
}
