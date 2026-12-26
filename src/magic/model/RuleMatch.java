package magic.model;

import java.util.List;
import java.util.regex.Matcher;

import magic.grammar.RulesParser;
import magic.grammar.RulesText;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicMatchedCostEvent;
import magic.model.event.MagicSourceEvent;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;

/**
 * The named arguments extracted from a piece of rules text, independent of
 * whether a regex or a grammar did the extraction.
 */
public interface RuleMatch {

    /** the complete matched text */
    String group();

    /** text of a named argument, null if it is absent from the matched text */
    String group(final String name);

    /** what found the match, which also has to read the parts of the matched text */
    RulesParser parser();

    /** creates an effect that is part of the matched text, in the same way as the text was matched */
    default MagicSourceEvent createEffect(final String text) {
        return parser().effect(text);
    }

    /** creates the abilities listed in a part of the matched text, in the same way as the text was matched */
    default MagicAbilityList createAbilities(final String text) {
        final MagicAbilityList abilityList = parser().abilities(text);
        return isEmblem() ? abilityList : abilityList.requireNoStatics(text);
    }

    /** whether the matched text gives an emblem, not counting one in a quoted ability */
    default boolean isEmblem() {
        return group().matches("(?i)[^\"]* an emblem with .*");
    }

    /** creates the amount that a part of the matched text stands for, one if it is null or empty */
    default MagicAmount amount(final String text) {
        return parser().amount(text);
    }

    /** creates the cost that a part of the matched text stands for, in the same way as the text was matched */
    default MagicMatchedCostEvent cost(final String text) {
        return parser().cost(text);
    }

    /** likewise for a list of costs */
    default List<MagicMatchedCostEvent> costs(final String text) {
        return parser().costs(text);
    }

    /** likewise for the costs to cast a spell, in which the mana takes the place of its mana cost */
    default List<MagicMatchedCostEvent> costsToCast(final String text) {
        return parser().costsToCast(text);
    }

    /** creates the condition that a part of the matched text stands for, in the same way as the text was matched */
    default MagicCondition condition(final String text) {
        return parser().condition(text);
    }

    /** likewise for a list of restrictions */
    default List<MagicMatchedCostEvent> restrictions(final String text) {
        return parser().restrictions(text);
    }

    /** the permanents that a part of the matched text describes, found in the same way as the text was matched */
    default MagicTargetFilter<MagicPermanent> permanents(final String description) {
        return parser().permanents(description);
    }

    /** likewise for cards */
    default MagicTargetFilter<MagicCard> cards(final String description) {
        return parser().cards(description);
    }

    /** likewise for players */
    default MagicTargetFilter<MagicPlayer> players(final String description) {
        return parser().players(description);
    }

    /** likewise for spells and abilities */
    default MagicTargetFilter<MagicItemOnStack> itemsOnStack(final String description) {
        return parser().itemsOnStack(description);
    }

    /** likewise for a description of any kind of target */
    default MagicTargetFilter<MagicTarget> targets(final String description) {
        return parser().targets(description);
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
            @Override
            public RulesParser parser() {
                return RulesText.REGEX;
            }
        };
    }
}
