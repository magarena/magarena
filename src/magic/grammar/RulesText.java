package magic.grammar;

/** Has the parsers for rules text. The game uses the grammar, and the tests compare it with the regex. */
public final class RulesText {

    public static final RulesParser REGEX = new RegexParser();
    public static final RulesParser GRAMMAR = new GrammarParser();

    private static RulesParser parser = GRAMMAR;

    private RulesText() {}

    /** The one that the game uses. */
    public static RulesParser parser() {
        return parser;
    }

    /** Only for tests, to build with the regex what the game builds with the grammar. */
    static void setParser(final RulesParser aParser) {
        parser = aParser;
    }
}
