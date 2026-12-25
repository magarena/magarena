package magic.grammar;

import magic.exception.ScriptParseException;
import magic.model.MagicAbilityStore;
import magic.model.RuleMatch;

/**
 * Lets the game read rules text with the grammar instead of the regex.
 * <p>
 * The methods that parse text, which are also those that card scripts use, ask {@link #isGrammarEnabled}
 * and leave the text to the grammar if so.
 */
public final class RulesText {

    /** Reads any part of a rules text with the grammar. It is not a match itself. */
    private static final RuleMatch GRAMMAR = new GrammarMatch() {
        @Override
        public String group() {
            throw new UnsupportedOperationException();
        }
        @Override
        public String group(final String name) {
            throw new UnsupportedOperationException();
        }
    };

    private RulesText() {}

    /** Add "-Dgrammar=true" VM argument to use the grammar. */
    public static boolean isGrammarEnabled() {
        return Boolean.getBoolean("grammar");
    }

    /** To be called before cards are loaded by several threads, which could otherwise wait for each other to load classes. */
    public static void initialize() {
        if (isGrammarEnabled()) {
            AbilityGrammar.getGrammar();
        }
    }

    public static RuleMatch viaGrammar() {
        return GRAMMAR;
    }

    /** Throws ScriptParseException if the text is not an ability, or is ambiguous. */
    public static void addAbilityViaGrammar(final MagicAbilityStore store, final String text) {
        if (!AbilityGrammar.addAbility(store, text)) {
            throw new ScriptParseException("unknown ability \"" + text + "\"");
        }
    }

    /** Likewise for an ability that is given to something, which can also be a limitation such as "can't block". */
    public static void addGrantedViaGrammar(final MagicAbilityStore store, final String text) {
        GrantedBuilder.add(text, store);
    }
}
