package magic.model;

import java.util.regex.Matcher;

import magic.model.event.MagicRuleEventAction;
import magic.model.event.MagicSourceEvent;

/**
 * The named arguments extracted from a piece of rules text, independent of
 * whether a regex or a grammar did the extraction.
 */
public interface RuleMatch {

    /** the complete matched text */
    String group();

    /** text of a named argument, null if it is absent from the matched text */
    String group(final String name);

    /** creates an effect that is part of the matched text, in the same way as the text was matched */
    default MagicSourceEvent createEffect(final String text) {
        return MagicRuleEventAction.create(text);
    }

    /** creates the abilities listed in a part of the matched text, in the same way as the text was matched */
    default MagicAbilityList createAbilities(final String text) {
        return MagicAbility.getAbilityList(text);
    }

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
