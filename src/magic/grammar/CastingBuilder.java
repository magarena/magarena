package magic.grammar;

import java.util.List;

import magic.model.MagicAbility;
import magic.model.MagicAbilityStore;
import magic.model.MagicCardDefinition;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicAdditionalCost;
import magic.model.event.MagicHandCastActivation;
import magic.model.event.MagicMatchedCostEvent;

/** Builds the ability that a parsed sentence about casting stands for. */
final class CastingBuilder {

    /** name of an alternative cost that has none of its own */
    private static final String ALTERNATIVE = "Alt";

    private CastingBuilder() {}

    static void build(final ParseTree sentence, final MagicAbilityStore store) {
        final MagicAbility ability = (MagicAbility)sentence.getLabel();
        switch (ability) {
            case CastRestriction:
                store.addAbility(ability);
                for (final MagicCondition condition : ConditionBuilder.buildAllOrThrow(sentence.child("restricted"))) {
                    store.add(MagicAdditionalCost.create(condition));
                }
                break;
            case AdditionalCost:
                store.addAbility(ability);
                store.add(MagicAdditionalCost.create(CostBuilder.build(sentence.child("cost"))));
                break;
            case AlternateCost:
                store.addAbility(ability);
                store.add(MagicHandCastActivation.create((MagicCardDefinition)store, costs(sentence), sentence.capture("name")));
                break;
            case AlternateCost2:
                store.addAbility(ability);
                store.add(MagicHandCastActivation.create((MagicCardDefinition)store, costs(sentence), ALTERNATIVE));
                break;
            case AlternateCostIf:
                store.addAbility(ability);
                store.add(MagicHandCastActivation.create(
                    (MagicCardDefinition)store,
                    new MagicCondition[]{condition(sentence), MagicCondition.CARD_CONDITION},
                    costs(sentence),
                    ALTERNATIVE
                ));
                break;
            case SelfLessToCastCond:
                store.addAbility(ability);
                store.add(MagicHandCastActivation.reduction((MagicCardDefinition)store, reduction(sentence), condition(sentence)));
                break;
            default:
                // the captures are the arguments of the ability
                ability.addAbility(store, sentence);
                break;
        }
    }

    private static List<MagicMatchedCostEvent> costs(final ParseTree sentence) {
        return CostBuilder.buildCast(sentence.child("costs"));
    }

    private static MagicCondition condition(final ParseTree sentence) {
        return ConditionBuilder.buildOrThrow(sentence.child("condition"));
    }

    private static int reduction(final ParseTree sentence) {
        return Integer.parseInt(sentence.capture("reduction").replaceAll("[{}]", ""));
    }
}
