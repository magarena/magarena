package magic.grammar;

import java.util.HashMap;
import java.util.Map;

/** Arguments of an ability or event that are not all captured by the same part of a sentence. */
final class Arguments implements GrammarMatch {
    private final String text;
    private final Map<String, String> values = new HashMap<>();

    Arguments(final String aText) {
        text = aText;
    }

    Arguments with(final String name, final String value) {
        values.put(name, value);
        return this;
    }

    @Override
    public ParseTree getEffect() {
        return null;
    }

    @Override
    public String group() {
        return text;
    }

    @Override
    public String group(final String name) {
        return values.get(name);
    }
}
