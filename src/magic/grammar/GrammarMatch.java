package magic.grammar;

import java.util.List;

import magic.model.MagicAbilityList;
import magic.model.MagicAmount;
import magic.model.MagicCard;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.RuleMatch;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicMatchedCostEvent;
import magic.model.event.MagicSourceEvent;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetType;

/** Arguments found by the grammar, which also reads whatever else is described in them. */
interface GrammarMatch extends RuleMatch {

    @Override
    default MagicSourceEvent createEffect(final String text) {
        return EffectBuilder.buildOrThrow(text);
    }

    @Override
    default MagicAbilityList createAbilities(final String text) {
        return GrantedBuilder.buildOrThrow(text);
    }

    @Override
    default MagicAmount amount(final String text) {
        return AmountBuilder.buildOrThrow(text);
    }

    @Override
    default MagicMatchedCostEvent cost(final String text) {
        return CostBuilder.buildOrThrow(text);
    }

    @Override
    default List<MagicMatchedCostEvent> costs(final String text) {
        return CostBuilder.buildAllOrThrow(text);
    }

    @Override
    default List<MagicMatchedCostEvent> costsToCast(final String text) {
        return CostBuilder.buildCastOrThrow(text);
    }

    @Override
    default MagicCondition condition(final String text) {
        return ConditionBuilder.buildOrThrow(text);
    }

    @Override
    default MagicTargetFilter<MagicPermanent> permanents(final String description) {
        return TargetBuilder.buildOrThrow(description, MagicTargetType.Permanent);
    }

    @Override
    default MagicTargetFilter<MagicCard> cards(final String description) {
        return TargetBuilder.buildOrThrow(
            description, MagicTargetType.Graveyard, MagicTargetType.OpponentsGraveyard, MagicTargetType.Hand, MagicTargetType.Library
        );
    }

    @Override
    default MagicTargetFilter<MagicPlayer> players(final String description) {
        return TargetBuilder.buildOrThrow(description, MagicTargetType.Player);
    }

    @Override
    default MagicTargetFilter<MagicItemOnStack> itemsOnStack(final String description) {
        return TargetBuilder.buildOrThrow(description, MagicTargetType.Stack);
    }

    @Override
    default MagicTargetFilter<MagicTarget> targets(final String description) {
        return TargetBuilder.buildOrThrow(description, MagicTargetType.values());
    }
}
