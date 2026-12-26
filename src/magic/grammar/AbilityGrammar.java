package magic.grammar;

import java.util.List;

import magic.exception.ScriptParseException;
import magic.model.MagicAbilityStore;
import magic.model.MagicCardDefinition;
import magic.model.event.MagicRuleEventAction;

/**
 * Grammar for an ability of a card, which has one of four forms.
 * <p>
 * The grammar only describes the sentence, the builder of each form decides what it means.
 * <p>
 * Every sentence must have exactly one derivation. Alternatives are kept apart by
 * what they accept and never by their order, so when a new rule makes a sentence
 * ambiguous, narrow the rules involved.
 */
public final class AbilityGrammar {

    private static final String START = "Ability";

    enum Form {
        Keywords,
        Activated,
        Triggered,
        Static
    }

    private static final Grammar GRAMMAR = create();
    private static final EarleyParser PARSER = new EarleyParser(GRAMMAR, START);

    private AbilityGrammar() {}

    /**
     * Adds the ability described by the text, or returns false if the grammar does not cover it.
     * Throws ScriptParseException if the grammar covers it but there is no such ability in the game.
     */
    public static boolean addAbility(final MagicAbilityStore store, final String text) {
        final ParseTree tree = match(text);
        if (tree == null) {
            return false;
        }
        if (store instanceof MagicCardDefinition) {
            MeaningCheck.check(tree, (MagicCardDefinition)store);
        }
        build(tree, store);
        return true;
    }

    /**
     * Returns the only way to read the text, or null if there is none.
     * Throws ScriptParseException if there is more than one way.
     */
    static ParseTree match(final String text) {
        final List<ParseTree> trees = parse(text);
        if (trees.size() > 1) {
            throw new ScriptParseException("ambiguous ability \"" + text + "\"\n  " + trees.get(0) + "\n  " + trees.get(1));
        }
        return trees.isEmpty() ? null : trees.get(0);
    }

    static List<ParseTree> parse(final String text) {
        return parseRenamed(MagicRuleEventAction.renameThisThat(text));
    }

    /** For text in which SN and RN are already used where possible. */
    static List<ParseTree> parseRenamed(final String text) {
        return PARSER.parse(text);
    }

    static Grammar getGrammar() {
        return GRAMMAR;
    }

    private static void build(final ParseTree tree, final MagicAbilityStore store) {
        final ParseTree ability = tree.child("ability");
        switch ((Form)tree.getLabel()) {
            case Keywords:
                KeywordBuilder.build(ability, store);
                break;
            case Activated:
                ActivatedBuilder.build(ability, store);
                break;
            case Triggered:
                TriggerBuilder.build(ability, store);
                break;
            case Static:
                StaticBuilder.build(ability, store);
                break;
            default:
                throw new IllegalArgumentException("unknown form " + tree);
        }
    }

    private static Grammar create() {
        final Grammar g = new Grammar();
        g.include(CommonRules::addTo);
        g.include(ConditionGrammar::addTo);
        g.include(ConditionGrammar::addRestrictionsTo);
        g.include(CostGrammar::addTo);

        g.include(KeywordGrammar::addTo);
        g.include(ActivatedGrammar::addTo);
        g.include(TriggerGrammar::addTo);
        g.include(StaticGrammar::addTo);
        g.include(AmountGrammar::addTo);
        g.include(StatementGrammar::addTo);
        g.include(TargetGrammar::addTo);
        g.include(EffectGrammar::addTo);
        g.include(DescriptionGrammar::addTo);

        g.labelled(START, Form.Keywords, "<ability:Keywords>");
        g.labelled(START, Form.Activated, "<ability:Activated>");
        g.labelled(START, Form.Triggered, "<ability:Trigger>");
        g.labelled(START, Form.Static, "<ability:Static>");
        return g.validate();
    }
}
