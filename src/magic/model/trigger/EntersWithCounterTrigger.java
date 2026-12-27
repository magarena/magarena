package magic.model.trigger;

import magic.model.MagicAbilityList;
import magic.model.MagicAmount;
import magic.model.MagicAmountFactory;
import magic.model.MagicCounterType;
import magic.model.MagicGame;
import magic.model.MagicPayedCost;
import magic.model.MagicPermanent;
import magic.model.action.ChangeCountersAction;
import magic.model.action.GainAbilityAction;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicEvent;
import magic.model.mstatic.MagicStatic;

public class EntersWithCounterTrigger extends EntersBattlefieldTrigger {

    private final MagicCounterType counterType;
    private final int amount;
    private final MagicAmount count;
    private final MagicCondition cond;

    public EntersWithCounterTrigger(final MagicCounterType aCounterType, final int aAmount, final MagicAmount aCount, final MagicCondition aCond) {
        super(MagicTrigger.REPLACEMENT);
        counterType = aCounterType;
        amount = aAmount;
        count = aCount;
        cond = aCond;
    }

    public EntersWithCounterTrigger(final MagicCounterType aCounterType, final int aAmount, final MagicCondition aCond) {
        this(aCounterType, aAmount, MagicAmountFactory.One, aCond);
    }

    public EntersWithCounterTrigger(final MagicCounterType aCounterType, final int aAmount, final MagicAmount aCount) {
        this(aCounterType, aAmount, aCount, MagicCondition.NONE);
    }

    public EntersWithCounterTrigger(final MagicCounterType aCounterType, final int aAmount) {
        this(aCounterType, aAmount, MagicAmountFactory.One);
    }

    public EntersWithCounterTrigger() {
        this(MagicCounterType.PlusOne, 0, MagicAmountFactory.One);
    }

    @Override
    public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPayedCost payedCost) {
        final int total = amount * count.getPositiveAmount(permanent, permanent.getController());
        if (cond.accept(permanent)) {
            game.doAction(ChangeCountersAction.Enters(
                permanent,
                counterType,
                total
            ));
        }
        return MagicEvent.NONE;
    }

    public static final EntersWithCounterTrigger XCounters(final MagicCounterType counterType) {
        return new EntersWithCounterTrigger() {
            @Override
            public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPayedCost payedCost) {
                game.doAction(ChangeCountersAction.Enters(
                    permanent,
                    counterType,
                    payedCost.getX()
                ));
                return MagicEvent.NONE;
            }
        };
    }

    public static final EntersWithCounterTrigger MultiKicker(final MagicCounterType counterType) {
        return new EntersWithCounterTrigger() {
            @Override
            public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPayedCost payedCost) {
                game.doAction(ChangeCountersAction.Enters(
                    permanent,
                    counterType,
                    payedCost.getKicker()
                ));
                return MagicEvent.NONE;
            }
        };
    }

    /** Only if it was kicked, which is not known anymore after it entered. Without abilities the list is empty. */
    public static final EntersWithCounterTrigger Kicked(final MagicCounterType counterType, final int amount, final MagicAbilityList abilities) {
        return new EntersWithCounterTrigger() {
            @Override
            public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPayedCost payedCost) {
                if (payedCost.isKicked()) {
                    game.doAction(ChangeCountersAction.Enters(permanent, counterType, amount));
                    if (!abilities.isEmpty()) {
                        game.doAction(new GainAbilityAction(permanent, abilities, MagicStatic.Forever));
                    }
                }
                return MagicEvent.NONE;
            }
        };
    }

}
