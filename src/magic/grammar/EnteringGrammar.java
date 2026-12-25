package magic.grammar;

import java.util.List;

import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAbilityStore;

/**
 * Grammar for how a permanent enters the battlefield, such as "SN enters the battlefield
 * with two charge counters on it.", and for where a card goes instead of the graveyard.
 * <p>
 * This only describes the sentence, {@link EnteringBuilder} decides what it means.
 * As in {@link TriggerGrammar}, every sentence must have exactly one derivation.
 */
public final class EnteringGrammar {

    private static final String START = "Entering";

    private static final Grammar GRAMMAR = create();
    private static final EarleyParser PARSER = new EarleyParser(GRAMMAR, START);

    private EnteringGrammar() {}

    /**
     * Returns the only way to read the text, or null if there is none.
     * Throws ScriptParseException if there is more than one way.
     */
    public static Match match(final String text) {
        final List<ParseTree> trees = parse(text);
        if (trees.size() > 1) {
            throw new ScriptParseException("ambiguous entering ability \"" + text + "\"\n  " + trees.get(0) + "\n  " + trees.get(1));
        }
        return trees.isEmpty() ? null : new Match(trees.get(0));
    }

    static List<ParseTree> parse(final String text) {
        return PARSER.parse(text);
    }

    static Grammar getGrammar() {
        return GRAMMAR;
    }

    public static final class Match {
        private final ParseTree tree;

        private Match(final ParseTree aTree) {
            tree = aTree;
        }

        /** Throws ScriptParseException if it has a part that is not supported. */
        public void addAbility(final MagicAbilityStore store) {
            EnteringBuilder.build(tree.child("sentence"), store);
        }
    }

    private static void sentence(final Grammar g, final MagicAbility ability, final String... alternatives) {
        for (final String alternative : alternatives) {
            g.labelled("Sentence", ability, alternative);
        }
    }

    private static Grammar create() {
        final Grammar g = new Grammar();
        CommonRules.addTo(g);
        ConditionGrammar.addTo(g);
        CostGrammar.addTo(g);
        StaticGrammar.addCountedTo(g);

        g.rule(START, "<sentence:Sentence> .");
        sentence(g, MagicAbility.EntersChooseOpponent, "as sn enters the battlefield , choose an opponent");
        sentence(g, MagicAbility.EntersChoosePlayer, "as sn enters the battlefield , choose a player");
        sentence(g, MagicAbility.EntersAsCopy, "you may have sn enter the battlefield as a copy of any <wordrun:Copied>");
        g.rule("Copied", "<BarePermanent> on the battlefield", "<PermanentCores> <Control>", "<Card> in a graveyard");
        tapped(g);
        counters(g);

        sentence(g, MagicAbility.LibraryInsteadOfGraveyard,
            "if sn would be put into a graveyard from anywhere , reveal sn and shuffle it into its owner's library instead"
        );
        sentence(g, MagicAbility.OpponentDiscardOntoBattlefield,
            "if a spell or ability an opponent controls causes you to discard sn , " +
            "put it onto the battlefield instead of putting it into your graveyard"
        );
        return g.validate();
    }

    private static void tapped(final Grammar g) {
        sentence(g, MagicAbility.EntersTapped, "sn enters the battlefield tapped");
        sentence(g, MagicAbility.EntersTappedUnless, "sn enters the battlefield tapped unless <condition:Conditions>");
        sentence(g, MagicAbility.ShockLand,
            "as sn enters the battlefield , you may <cost:Cost> . if you don't , sn enters the battlefield tapped"
        );
        sentence(g, MagicAbility.OtherEntersTapped, "<wordrun:Others> enter the battlefield tapped");
        g.rule("Others", "<OtherNouns>", "<OtherNouns> <Control>", "<OtherNouns> played by your opponents");
        g.rule("OtherNouns",
            "<BarePermanents>",
            "<BarePermanents> and <BarePermanents>",
            "<BarePermanents> , <BarePermanents> , and <BarePermanents>"
        );
    }

    private static void counters(final Grammar g) {
        g.rule("X", "x");
        // word1 is how many and word2 is the type of counter
        sentence(g, MagicAbility.EntersWithCounter,
            "sn enters the battlefield with <word1:X> <word2:CounterType> counters on it",
            "sn enters the battlefield with <word1:An> <word2:CounterType> counter on it",
            "sn enters the battlefield with <word1:Amount> <word2:CounterType> counters on it",
            "sn enters the battlefield with <word1:An> <word2:CounterType> counter on it for each <wordrun:Counted>",
            "sn enters the battlefield with <word1:Amount> <word2:CounterType> counters on it for each <wordrun:Counted>",
            "sn enters the battlefield with <word1:An> <word2:CounterType> counter on it for each <wordrun:TimeKicked>"
        );
        g.rule("TimeKicked", "time it was kicked");
        sentence(g, MagicAbility.EntersWithCounterCond,
            "sn enters the battlefield with <word1:An> <word2:CounterType> counter on it if <condition:Conditions>",
            "sn enters the battlefield with <word1:Amount> <word2:CounterType> counters on it if <condition:Conditions>"
        );
    }
}
