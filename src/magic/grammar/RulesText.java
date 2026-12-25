package magic.grammar;

/** Has the parsers for rules text, and says which of them the game uses. */
public final class RulesText {

    public static final RulesParser REGEX = new RegexParser();
    public static final RulesParser GRAMMAR = new GrammarParser();

    private RulesText() {}

    /** The regex, add "-Dgrammar=true" VM argument to use the grammar. */
    public static RulesParser parser() {
        return Boolean.getBoolean("grammar") ? GRAMMAR : REGEX;
    }
}
