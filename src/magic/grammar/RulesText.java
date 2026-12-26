package magic.grammar;

/** Has the parsers for rules text, and says which of them the game uses. */
public final class RulesText {

    public static final RulesParser REGEX = new RegexParser();
    public static final RulesParser GRAMMAR = new GrammarParser();

    static final String OPTION = "grammar";

    private RulesText() {}

    /** The regex, add "-Dgrammar=earley" VM argument to use the grammar. */
    public static RulesParser parser() {
        final String option = System.getProperty(OPTION, "regex");
        switch (option) {
            case "regex":
                return REGEX;
            case "earley":
                return GRAMMAR;
            default:
                throw new IllegalArgumentException("grammar must be regex or earley, not \"" + option + "\"");
        }
    }
}
