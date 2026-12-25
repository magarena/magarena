package magic.grammar;

import magic.model.RuleMatch;

/** Arguments found by the grammar, which also reads whatever else is described in them. */
interface GrammarMatch extends RuleMatch {

    @Override
    default RulesParser parser() {
        return RulesText.GRAMMAR;
    }
}
