package magic.model.event;

import java.util.List;

import magic.model.RuleMatch;
import magic.model.choice.MagicChoice;
import magic.model.condition.MagicCondition;
import magic.model.target.MagicTargetPicker;

/**
 * What an effect does, made from its rules text. It does not keep the RuleMatch,
 * which could read the text again during a game.
 */
class MagicParsedEffect {
    final MagicRuleEventAction rule;
    final MagicCondition[] conditions;
    final MagicTiming timing;
    final String name;
    final MagicChoice choice;
    final MagicTargetPicker<?> picker;
    final MagicEventAction action;

    /** @param part the text of the effect and of each rider, references to the target are removed from the riders */
    MagicParsedEffect(
        final MagicRuleEventAction aRule,
        final RuleMatch matcher,
        final String[] part,
        final List<MagicSourceEvent> riders
    ) {
        rule = aRule;
        conditions = rule.getConditions(matcher);
        timing = rule.getTiming(matcher);
        name = rule.getName(matcher);
        choice = rule.getChoice(matcher);
        picker = rule.getTargetPicker(matcher);
        // action may be composed from rule and riders
        action = MagicRuleEventAction.computeEventAction(rule.getAction(matcher), part, riders);
    }
}
