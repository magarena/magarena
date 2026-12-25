package magic.grammar;

import magic.exception.ScriptParseException;
import magic.model.MagicAbilityStore;

/** All kinds of abilities that have a grammar. */
public final class AbilityGrammar {

    private AbilityGrammar() {}

    /**
     * Adds the ability described by the text, or returns false if no grammar covers it.
     * No text may be covered by more than one, so the order in which they are tried has no meaning.
     */
    public static boolean addAbility(final MagicAbilityStore store, final String text) {
        final TriggerGrammar.Match trigger = TriggerGrammar.match(text);
        final StaticGrammar.Match given = StaticGrammar.match(text);
        if (trigger != null && given != null) {
            throw new ScriptParseException("both a trigger and a static ability: \"" + text + "\"");
        }
        if (trigger != null) {
            trigger.addAbility(store);
        } else if (given != null) {
            given.addAbility(store);
        }
        return trigger != null || given != null;
    }
}
