package magic.model;

import java.util.regex.Matcher;

/**
 * The named arguments extracted from a piece of rules text, independent of
 * whether a regex or a grammar did the extraction.
 */
public interface RuleMatch {

    /** the complete matched text */
    String group();

    /** text of a named argument, null if it is absent from the matched text */
    String group(final String name);

    static RuleMatch of(final Matcher matcher) {
        return new RuleMatch() {
            @Override
            public String group() {
                return matcher.group();
            }
            @Override
            public String group(final String name) {
                return matcher.group(name);
            }
        };
    }
}
