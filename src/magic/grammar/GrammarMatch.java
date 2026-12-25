package magic.grammar;

import magic.model.MagicAbilityList;
import magic.model.MagicAmount;
import magic.model.MagicCard;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.RuleMatch;
import magic.model.event.MagicSourceEvent;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetType;

/** Arguments found by the grammar, which also reads the effects, abilities, targets and amounts in them. */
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
