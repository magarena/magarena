package magic.model.trigger;

import magic.model.MagicCounterType;
import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.event.MagicEvent;
import magic.model.event.MagicSourceEvent;
import magic.model.target.MagicTargetFilter;

public abstract class OneOrMoreCountersArePutTrigger extends MagicTrigger<MagicCounterChangeTriggerData> {

    public OneOrMoreCountersArePutTrigger(final int priority) {
        super(priority);
    }

    public OneOrMoreCountersArePutTrigger() {}

    @Override
    public boolean accept(final MagicPermanent permanent, final MagicCounterChangeTriggerData data) {
        return data.amount > 0;
    }

    @Override
    public MagicTriggerType getType() {
        return MagicTriggerType.WhenOneOrMoreCountersAreChanged;
    }

    public static OneOrMoreCountersArePutTrigger create(final MagicTargetFilter<MagicPermanent> filter, MagicCounterType counterType, final MagicSourceEvent sourceEvent) {
        return new OneOrMoreCountersArePutTrigger() {
            @Override
            public boolean accept(final MagicPermanent permanent, final MagicCounterChangeTriggerData data) {
                return super.accept(permanent, data) &&
                    data.obj instanceof MagicPermanent changed &&
                    filter.accept(permanent, permanent.getController(), changed) &&
                    data.counterType == counterType;
            }
            @Override
            public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent, final MagicCounterChangeTriggerData data) {
                return sourceEvent.getTriggerEvent(permanent);
            }
        };
    }

    public static OneOrMoreCountersArePutTrigger createYou(final MagicTargetFilter<MagicPermanent> filter, MagicCounterType counterType, final MagicSourceEvent sourceEvent) {
        return new OneOrMoreCountersArePutTrigger() {
            @Override
            public boolean accept(final MagicPermanent permanent, final MagicCounterChangeTriggerData data) {
                return super.accept(permanent, data) &&
                    permanent.isController(data.player) &&
                    data.obj instanceof MagicPermanent changed &&
                    filter.accept(permanent, permanent.getController(), changed) &&
                    data.counterType == counterType;
            }
            @Override
            public MagicEvent executeTrigger(final MagicGame game,final MagicPermanent permanent, final MagicCounterChangeTriggerData data) {
                return sourceEvent.getTriggerEvent(permanent);
            }
        };
    }

}
