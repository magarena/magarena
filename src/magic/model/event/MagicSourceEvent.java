package magic.model.event;

import magic.model.MagicCopyable;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.choice.MagicChoice;
import magic.model.choice.MagicChoiceFactory;
import magic.model.condition.MagicCondition;

public class MagicSourceEvent implements MagicCopyable, MagicEventFactory {
    private final MagicParsedEffect parsed;
    private final MagicCondition ifCond;
    private final MagicChoiceFactory choiceFact;
    private final MagicEventAction action;
    private final String text;

    public MagicSourceEvent(
        final MagicParsedEffect aParsed,
        final MagicCondition aIfCond,
        final MagicChoiceFactory aChoiceFact,
        final MagicEventAction aAction,
        final String aText
    ) {
        parsed = aParsed;
        ifCond = aIfCond;
        choiceFact = aChoiceFact;
        action = aAction;
        text = aText;
    }

    @Override
    public MagicEvent getEvent(final MagicSource source, final MagicPlayer player, final MagicCopyable ref) {
        return new MagicEvent(
            source,
            player,
            choiceFact.build(source, player, ref),
            parsed.picker,
            ref,
            action,
            text
        );
    }

    // needed for groovy static checking as it does not find default methods
    @Override
    public MagicEvent getEvent(final MagicSource source) {
        return getEvent(source, source.getController(), MagicEvent.NO_REF);
    }

    // needed for groovy static checking as it does not find default methods
    @Override
    public MagicEvent getEvent(final MagicEvent event) {
        return getEvent(event.getSource(), event.getPlayer(), MagicEvent.NO_REF);
    }

    @Override
    public boolean accept(final MagicSource source, final MagicEvent ev) {
        return ifCond.accept(ev);
    }

    MagicParsedEffect getParsed() {
        return parsed;
    }

    /** what is shown, with PN, SN, RN and $ */
    public String getText() {
        return text;
    }

    public MagicRuleEventAction getRule() {
        return parsed.rule;
    }

    public MagicCondition[] getConditions() {
        return parsed.conditions;
    }

    public MagicTiming getTiming() {
        return parsed.timing;
    }

    public String getName() {
        return parsed.name;
    }

    public boolean isIndependent() {
        return parsed.rule.isIndependent();
    }

    /** what the effect does, without its condition, cost and "you may" */
    public MagicEventAction getAction() {
        return parsed.action;
    }

    public MagicChoice getChoice() {
        return parsed.choice;
    }

    public MagicChoice getEventChoice() {
        return choiceFact.build(MagicSource.NONE, MagicPlayer.NONE, MagicEvent.NO_REF);
    }

    /** the complete action of the event */
    public MagicEventAction getEventAction() {
        return action;
    }
}
