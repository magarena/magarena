package magic.grammar;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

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
        final List<Consumer<MagicAbilityStore>> matches = match(text);
        if (matches.size() > 1) {
            throw new ScriptParseException("more than one kind of ability: \"" + text + "\"");
        }
        matches.forEach(match -> match.accept(store));
        return !matches.isEmpty();
    }

    /** What adds the ability, for each grammar that covers the text. */
    static List<Consumer<MagicAbilityStore>> match(final String text) {
        final List<Consumer<MagicAbilityStore>> matches = new ArrayList<>();
        final TriggerGrammar.Match trigger = TriggerGrammar.match(text);
        if (trigger != null) {
            matches.add(trigger::addAbility);
        }
        final StaticGrammar.Match given = StaticGrammar.match(text);
        if (given != null) {
            matches.add(given::addAbility);
        }
        final ActivatedGrammar.Match activated = ActivatedGrammar.match(text);
        if (activated != null) {
            matches.add(activated::addAbility);
        }
        final KeywordGrammar.Match keywords = KeywordGrammar.match(text);
        if (keywords != null) {
            matches.add(keywords::addAbility);
        }
        final CastingGrammar.Match casting = CastingGrammar.match(text);
        if (casting != null) {
            matches.add(casting::addAbility);
        }
        final EnteringGrammar.Match entering = EnteringGrammar.match(text);
        if (entering != null) {
            matches.add(entering::addAbility);
        }
        return matches;
    }
}
