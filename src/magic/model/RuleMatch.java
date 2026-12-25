package magic.model;

import java.util.List;
import java.util.regex.Matcher;

import magic.model.condition.MagicCondition;
import magic.model.condition.MagicConditionParser;
import magic.model.event.MagicMatchedCostEvent;
import magic.model.event.MagicRegularCostEvent;
import magic.model.event.MagicRuleEventAction;
import magic.model.event.MagicSourceEvent;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;

/**
 * The named arguments extracted from a piece of rules text, independent of
 * whether a regex or a grammar did the extraction.
 */
public interface RuleMatch {

    /** the complete matched text */
    String group();

    /** text of a named argument, null if it is absent from the matched text */
    String group(final String name);

    /** creates an effect that is part of the matched text, in the same way as the text was matched */
    default MagicSourceEvent createEffect(final String text) {
        return MagicRuleEventAction.create(text);
    }

    /** creates the abilities listed in a part of the matched text, in the same way as the text was matched */
    default MagicAbilityList createAbilities(final String text) {
        return MagicAbility.getAbilityList(text);
    }

    /** creates the amount that a part of the matched text stands for, one if it is null or empty */
    default MagicAmount amount(final String text) {
        return MagicAmountParser.build(text);
    }

    /** creates the cost that a part of the matched text stands for, in the same way as the text was matched */
    default MagicMatchedCostEvent cost(final String text) {
        return new MagicRegularCostEvent(text);
    }

    /** likewise for a list of costs */
    default List<MagicMatchedCostEvent> costs(final String text) {
        return MagicRegularCostEvent.build(text);
    }

    /** likewise for the costs to cast a spell, in which the mana takes the place of its mana cost */
    default List<MagicMatchedCostEvent> costsToCast(final String text) {
        return MagicRegularCostEvent.buildCast(text);
    }

    /** creates the condition that a part of the matched text stands for, in the same way as the text was matched */
    default MagicCondition condition(final String text) {
        return MagicConditionParser.build(text);
    }

    /** the permanents that a part of the matched text describes, found in the same way as the text was matched */
    default MagicTargetFilter<MagicPermanent> permanents(final String description) {
        return MagicTargetFilterFactory.Permanent(description);
    }

    /** likewise for cards */
    default MagicTargetFilter<MagicCard> cards(final String description) {
        return MagicTargetFilterFactory.Card(description);
    }

    /** likewise for players */
    default MagicTargetFilter<MagicPlayer> players(final String description) {
        return MagicTargetFilterFactory.Player(description);
    }

    /** likewise for spells and abilities */
    default MagicTargetFilter<MagicItemOnStack> itemsOnStack(final String description) {
        return MagicTargetFilterFactory.ItemOnStack(description);
    }

    /** likewise for a description of any kind of target */
    default MagicTargetFilter<MagicTarget> targets(final String description) {
        return MagicTargetFilterFactory.Target(description);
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
        };
    }
}
