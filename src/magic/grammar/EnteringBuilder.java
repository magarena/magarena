package magic.grammar;

import magic.data.EnglishToInt;
import magic.model.MagicAbility;
import magic.model.MagicAbilityStore;
import magic.model.MagicCounterType;
import magic.model.condition.MagicCondition;
import magic.model.condition.MagicConditionFactory;
import magic.model.event.MagicETBEvent;
import magic.model.trigger.EntersWithCounterTrigger;

/** Builds the ability that a parsed sentence about entering the battlefield stands for. */
final class EnteringBuilder {

    private EnteringBuilder() {}

    static void build(final ParseTree sentence, final MagicAbilityStore store) {
        final MagicAbility ability = (MagicAbility)sentence.getLabel();
        switch (ability) {
            case EntersTappedUnless:
                store.addAbility(ability);
                store.add(MagicETBEvent.tappedUnless(MagicConditionFactory.Unless(condition(sentence))));
                break;
            case ShockLand:
                store.addAbility(ability);
                store.add(MagicETBEvent.tappedUnless(sentence.capture("cost"), CostBuilder.build(sentence.child("cost"))));
                break;
            case EntersWithCounterCond:
                store.addAbility(ability);
                store.add(new EntersWithCounterTrigger(
                    MagicCounterType.getCounterRaw(sentence.capture("word2")),
                    EnglishToInt.convert(sentence.capture("word1")),
                    condition(sentence)
                ));
                break;
            default:
                // the captures are the arguments of the ability
                ability.addAbility(store, sentence);
                break;
        }
    }

    private static MagicCondition condition(final ParseTree sentence) {
        return ConditionBuilder.buildOrThrow(sentence.child("condition"));
    }
}
