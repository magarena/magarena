package magic.grammar;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAbilityStore;
import magic.model.MagicLocationType;
import magic.model.MagicManaType;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicCardAbilityActivation;
import magic.model.event.MagicCostEvent;
import magic.model.event.MagicManaActivation;
import magic.model.event.MagicMatchedCostEvent;
import magic.model.event.MagicPermanentActivation;
import magic.model.event.MagicRegularCostEvent;
import magic.model.event.MagicRuleEventAction;
import magic.model.event.MagicSacrificeManaActivation;
import magic.model.event.MagicSacrificeTapManaActivation;
import magic.model.event.MagicSourceEvent;

/** Builds the activated ability that a parsed sentence stands for. */
final class ActivatedBuilder {

    private static final String RETURN_FROM_GRAVEYARD = "return sn from your graveyard ";

    private ActivatedBuilder() {}

    enum Kind {
        Effect,
        Mana,
        Loyalty
    }

    static void build(final ParseTree ability, final MagicAbilityStore store) {
        switch ((Kind)ability.getLabel()) {
            case Effect:
                effect(ability, store);
                break;
            case Mana:
                mana(ability, store);
                break;
            case Loyalty:
                MagicAbility.PlaneswalkerAbility.addAbility(store, ability);
                break;
            default:
                throw new IllegalArgumentException("unknown ability " + ability);
        }
    }

    private static void effect(final ParseTree ability, final MagicAbilityStore store) {
        final List<MagicCostEvent> kinds = costKinds(ability);
        final List<MagicMatchedCostEvent> costs = costs(ability);
        final MagicSourceEvent effect = MagicRuleEventAction.create(ability.capture("effect"));

        // these can only be done from where the card is
        if (kinds.contains(MagicCostEvent.DiscardSelf)) {
            store.addAbility(MagicAbility.CardAbility);
            store.add(MagicCardAbilityActivation.create(costs, effect, MagicLocationType.OwnersHand));
        } else if (kinds.contains(MagicCostEvent.ExileCardSelf)) {
            store.addAbility(MagicAbility.ExileCardSelf);
            store.add(MagicCardAbilityActivation.create(costs, effect, MagicLocationType.Graveyard));
        } else if (ability.capture("effect").toLowerCase(Locale.ENGLISH).startsWith(RETURN_FROM_GRAVEYARD)) {
            store.addAbility(MagicAbility.RecoverSelf);
            store.add(MagicCardAbilityActivation.create(costs, effect, MagicLocationType.Graveyard));
        } else {
            store.addAbility(MagicAbility.ActivatedAbility);
            store.add(MagicPermanentActivation.create(costs, effect));
        }
    }

    private static void mana(final ParseTree ability, final MagicAbilityStore store) {
        final List<MagicManaType> manaTypes = MagicManaType.getList(ability.capture("mana"));
        final boolean isPlain = ability.child("limits") == null && ability.child("also") == null;
        final List<MagicCostEvent> kinds = costKinds(ability);
        if (isPlain && kinds.equals(Collections.singletonList(MagicCostEvent.SacrificeSelf))) {
            store.addAbility(MagicAbility.SacAddMana);
            store.add(new MagicSacrificeManaActivation(manaTypes));
        } else if (isPlain && kinds.equals(Arrays.asList(MagicCostEvent.TapSelf, MagicCostEvent.SacrificeSelf))) {
            store.addAbility(MagicAbility.TapSacAddMana);
            store.add(new MagicSacrificeTapManaActivation(manaTypes));
        } else {
            store.addAbility(isPlain ? MagicAbility.ManaActivation : MagicAbility.ManaActivationEffect);
            store.add(MagicManaActivation.create(costs(ability), manaTypes));
        }
    }

    private static List<ParseTree> costTrees(final ParseTree ability) {
        final List<ParseTree> inOrder = new ArrayList<>();
        for (ParseTree tree = ability.child("costs"); tree != null; tree = tree.child("costs")) {
            inOrder.add(0, tree.child("last"));
        }
        if (ability.child("also") != null) {
            inOrder.add(ability.child("also"));
        }
        return inOrder;
    }

    private static List<MagicCostEvent> costKinds(final ParseTree ability) {
        final List<MagicCostEvent> kinds = new ArrayList<>();
        for (final ParseTree cost : costTrees(ability)) {
            kinds.add((MagicCostEvent)cost.getLabel());
        }
        return kinds;
    }

    /** Restrictions are costs that can only be paid if the condition is true. */
    private static List<MagicMatchedCostEvent> costs(final ParseTree ability) {
        final List<MagicMatchedCostEvent> costs = new ArrayList<>();
        for (final ParseTree cost : costTrees(ability)) {
            costs.add(new MagicRegularCostEvent((MagicCostEvent)cost.getLabel(), cost));
        }
        if (ability.child("limits") != null) {
            addLimits(ability.child("limits"), costs);
        }
        return costs;
    }

    private static void addLimits(final ParseTree limits, final List<MagicMatchedCostEvent> costs) {
        if (limits.child("limits") != null) {
            addLimits(limits.child("limits"), costs);
        }
        final List<MagicCondition> conditions = ConditionBuilder.buildAll(limits.child("last"));
        if (conditions.isEmpty()) {
            throw new ScriptParseException("unknown restriction \"" + limits.capture("last") + "\"");
        }
        costs.addAll(conditions);
    }
}
