package magic.grammar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Rules text split into words and punctuation, remembering where each token came from. */
final class Tokens {
    // punctuation is only a token of its own at the end of a word, or if it is a quote, a long dash or the start of a rider
    private static final Pattern TOKEN = Pattern.compile(
        "[\"\u2018\u2014~]|[^\\s\"\u2018\u2014~]+?(?=[,.:;]*(?:[\\s\"\u2014~]|$))|[,.:;]"
    );

    private final String source;
    private final List<String> lower = new ArrayList<>();
    private final List<Integer> starts = new ArrayList<>();
    private final List<Integer> ends = new ArrayList<>();
    // what is read instead of the tokens from the key on
    private final TreeMap<Integer, Replacement> replaced = new TreeMap<>();

    Tokens(final String aSource) {
        source = aSource;
        final Matcher matcher = TOKEN.matcher(source);
        while (matcher.find()) {
            lower.add(matcher.group().toLowerCase(Locale.ENGLISH));
            starts.add(matcher.start());
            ends.add(matcher.end());
        }
    }

    private Tokens(final Tokens tokens, final Map<Integer, Replacement> replacements) {
        source = tokens.source;
        lower.addAll(tokens.lower);
        starts.addAll(tokens.starts);
        ends.addAll(tokens.ends);
        replaced.putAll(tokens.replaced);
        replaced.putAll(replacements);
    }

    /** The same tokens at the same positions, but with other text for some of them. */
    Tokens replace(final Map<Integer, Replacement> replacements) {
        return new Tokens(this, replacements);
    }

    int size() {
        return lower.size();
    }

    String lower(final int index) {
        return lower.get(index);
    }

    /** the text of tokens start (inclusive) to end (exclusive) */
    String text(final int start, final int end) {
        final StringBuilder text = new StringBuilder();
        int done = starts.get(start);
        for (final Map.Entry<Integer, Replacement> entry : replaced.subMap(start, end).entrySet()) {
            text.append(source, done, starts.get(entry.getKey())).append(entry.getValue().text);
            done = ends.get(entry.getValue().end - 1);
        }
        return text.append(source, done, ends.get(end - 1)).toString();
    }

    /** where the tokens start (inclusive) to end (exclusive) are in the original text */
    int getStart(final int start) {
        return starts.get(start);
    }

    int getEnd(final int end) {
        return ends.get(end - 1);
    }

    /** The text to read up to the token at end (exclusive). */
    static final class Replacement {
        private final int end;
        private final String text;

        Replacement(final int aEnd, final String aText) {
            end = aEnd;
            text = aText;
        }

        int getEnd() {
            return end;
        }

        String getText() {
            return text;
        }
    }
}
