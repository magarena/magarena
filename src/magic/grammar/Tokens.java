package magic.grammar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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

    Tokens(final String aSource) {
        source = aSource;
        final Matcher matcher = TOKEN.matcher(source);
        while (matcher.find()) {
            lower.add(matcher.group().toLowerCase(Locale.ENGLISH));
            starts.add(matcher.start());
            ends.add(matcher.end());
        }
    }

    int size() {
        return lower.size();
    }

    String lower(final int index) {
        return lower.get(index);
    }

    /** the original text of tokens start (inclusive) to end (exclusive) */
    String text(final int start, final int end) {
        return source.substring(starts.get(start), ends.get(end - 1));
    }
}
