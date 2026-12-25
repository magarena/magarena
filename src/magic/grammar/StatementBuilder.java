package magic.grammar;

import magic.model.MagicAbility;
import magic.model.MagicAbilityStore;
import magic.model.MagicCardDefinition;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicAdditionalCost;
import magic.model.event.MagicETBEvent;
import magic.model.event.MagicHandCastActivation;

/** Builds the abilities that are described by {@link StatementGrammar}. */
final class StatementBuilder {

    private StatementBuilder() {}

    static void build(final ParseTree statement, final MagicAbilityStore store) {
        final MagicAbility ability = (MagicAbility)statement.getLabel();
        switch (ability) {
            case CastRestriction:
                store.addAbility(ability);
                for (final MagicCondition condition : ConditionBuilder.buildAllOrThrow(statement.child("restricted"))) {
                    store.add(MagicAdditionalCost.create(condition));
                }
                break;
            case AdditionalCost:
                store.addAbility(ability);
                store.add(MagicAdditionalCost.create(CostBuilder.build(statement.child("cost"))));
                break;
            case AlternateCost:
                store.addAbility(ability);
                store.add(MagicHandCastActivation.create(
                    (MagicCardDefinition)store, CostBuilder.buildCast(statement.child("costs")), statement.capture("name")
                ));
                break;
            case ShockLand:
                store.addAbility(ability);
                store.add(MagicETBEvent.tappedUnless(statement.capture("cost"), CostBuilder.build(statement.child("cost"))));
                break;
            default:
                // the captures are the arguments of the ability
                ability.addAbility(store, statement);
                break;
        }
    }
}
