package magic.grammar;

import java.util.ArrayList;
import java.util.List;

import magic.exception.ScriptParseException;
import magic.model.MagicAbilityList;
import magic.model.MagicAbilityStore;
import magic.model.MagicAmount;
import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicMatchedCostEvent;
import magic.model.event.MagicRegularCostEvent;
import magic.model.event.MagicRuleEventAction;
import magic.model.event.MagicSourceEvent;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetType;

/** Reads rules text with the grammar. Throws ScriptParseException for text that is unknown or ambiguous. */
final class GrammarParser implements RulesParser {

    /** Loads the grammar, as threads that do so at the same time could wait for each other to load classes. */
    @Override
    public void initialize() {
        AbilityGrammar.getGrammar();
    }

    @Override
    public void addAbility(final String text, final MagicAbilityStore store) {
        if (!AbilityGrammar.addAbility(store, text)) {
            throw new ScriptParseException("unknown ability \"" + text + "\"");
        }
    }

    @Override
    public void addGranted(final String text, final MagicAbilityStore store) {
        GrantedBuilder.add(text, store);
    }

    @Override
    public MagicAbilityList abilities(final String text) {
        return GrantedBuilder.buildOrThrow(text);
    }

    @Override
    public MagicSourceEvent effect(final String text) {
        return EffectBuilder.buildOrThrow(text);
    }

    @Override
    public void checkEffect(final String text, final MagicCardDefinition card) {
        EffectBuilder.parse(MagicRuleEventAction.renameThisThat(text)).forEach(effect -> MeaningCheck.check(effect, card));
    }

    @Override
    public MagicAmount amount(final String text) {
        return AmountBuilder.buildOrThrow(text);
    }

    @Override
    public MagicRegularCostEvent cost(final String text) {
        return CostBuilder.buildOrThrow(text);
    }

    @Override
    public List<MagicMatchedCostEvent> costs(final String text) {
        return CostBuilder.buildAllOrThrow(text);
    }

    @Override
    public List<MagicMatchedCostEvent> costsToCast(final String text) {
        return CostBuilder.buildCastOrThrow(text);
    }

    @Override
    public MagicCondition condition(final String text) {
        return ConditionBuilder.buildOrThrow(text);
    }

    @Override
    public List<MagicMatchedCostEvent> restrictions(final String text) {
        final List<MagicMatchedCostEvent> restrictions = new ArrayList<>(ConditionGrammar.build(text));
        if (restrictions.isEmpty()) {
            throw new ScriptParseException("unknown restriction \"" + text + "\"");
        }
        return restrictions;
    }

    @Override
    public MagicTargetFilter<MagicPermanent> permanents(final String description) {
        return TargetBuilder.buildOrThrow(description, MagicTargetType.Permanent);
    }

    @Override
    public MagicTargetFilter<MagicCard> cards(final String description) {
        return TargetBuilder.buildOrThrow(
            description, MagicTargetType.Graveyard, MagicTargetType.OpponentsGraveyard, MagicTargetType.Hand, MagicTargetType.Library
        );
    }

    @Override
    public MagicTargetFilter<MagicPlayer> players(final String description) {
        return TargetBuilder.buildOrThrow(description, MagicTargetType.Player);
    }

    @Override
    public MagicTargetFilter<MagicItemOnStack> itemsOnStack(final String description) {
        return TargetBuilder.buildOrThrow(description, MagicTargetType.Stack);
    }

    @Override
    public MagicTargetFilter<MagicTarget> targets(final String description) {
        return TargetBuilder.buildOrThrow(description, MagicTargetType.values());
    }
}
