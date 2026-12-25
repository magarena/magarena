package magic.grammar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import magic.data.EnglishToInt;
import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicCard;
import magic.model.MagicColor;
import magic.model.MagicCounterType;
import magic.model.MagicPermanent;
import magic.model.MagicSubType;
import magic.model.condition.MagicArtificialCondition;
import magic.model.condition.MagicCondition;
import magic.model.condition.MagicConditionFactory;
import magic.model.target.MagicTargetFilter;

/**
 * Builds the condition that a parsed condition stands for.
 * <p>
 * The grammar labels a sentence with either the condition itself, if nothing in it
 * can vary, or the kind of condition to build from its parts.
 */
final class ConditionBuilder {

    /** label for restrictions that only the AI has to follow */
    static final Object ARTIFICIAL_ONLY = "ArtificialOnly";

    private ConditionBuilder() {}

    enum Kind {
        Both(t -> MagicConditionFactory.compose(build(t.child("first")), build(t.child("second")))),

        YouControl(t -> {
            final ParseTree permanent = t.child("wordrun");
            final String first = permanent.capture("first");
            final String second = permanent.capture("second");
            // longer descriptions are left to the filter
            return second != null && !first.contains(" ") && !second.contains(" ") ?
                MagicConditionFactory.YouControlOr(
                    permanent.permanents(first),
                    permanent.permanents(second)
                ) :
                MagicConditionFactory.YouControl(permanents(t));
        }),
        YouControlAnother(t -> MagicConditionFactory.YouControlAnother(permanents(t))),
        YouControlAtLeast(t -> MagicConditionFactory.YouControlAtLeast(permanents(t), amount(t))),
        YouControlAtMost(t -> MagicConditionFactory.YouControlAtMost(permanents(t), amount(t))),
        YouControlNone(t -> MagicConditionFactory.YouControlNone(permanents(t))),
        YouControlOrInGraveyard(t -> t.capture("wordrun").equalsIgnoreCase(t.capture("wordrun2")) ?
            MagicConditionFactory.YouControlOrGraveyardSubType(MagicSubType.getSubType(t.capture("wordrun"))) :
            null
        ),
        OpponentControls(t -> MagicConditionFactory.OpponentControl(permanents(t))),
        OpponentControlsAtLeast(t -> MagicConditionFactory.OppControlAtLeast(permanents(t), amount(t))),

        InGraveyard(t -> MagicConditionFactory.GraveyardAtLeast(cardsInGraveyard(t), 1)),
        GraveyardAtLeast(t -> MagicConditionFactory.GraveyardAtLeast(cardsInGraveyard(t), amount(t))),
        YourHandAtLeast(t -> MagicConditionFactory.HandAtLeast(amount(t))),
        YourHandAtMost(t -> MagicConditionFactory.HandAtMost(amount(t))),
        ThatHandAtLeast(t -> MagicConditionFactory.RNHandAtLeast(amount(t))),
        ThatHandAtMost(t -> MagicConditionFactory.RNHandAtMost(amount(t))),

        SelfIs(t -> t.capture("wordrun").equalsIgnoreCase("enchantment") ?
            MagicCondition.IS_ENCHANTMENT :
            MagicConditionFactory.SelfIs(permanents(t))
        ),
        HasKeyword(t -> MagicConditionFactory.HasAbility(MagicAbility.getAbility(t.capture("keyword")))),
        HasCounter(t -> MagicConditionFactory.CounterAtLeast(counter(t), 1)),
        CountersAtLeast(t -> MagicConditionFactory.CounterAtLeast(counter(t), amount(t))),
        CountersAtMost(t -> MagicConditionFactory.CounterAtMost(counter(t), amount(t))),
        CountersEqual(t -> MagicConditionFactory.CounterEqual(counter(t), amount(t))),
        NoCounters(t -> MagicConditionFactory.CounterEqual(counter(t), 0)),

        EquippedIs(t -> MagicConditionFactory.EquippedIs(permanents(t))),
        EnchantedIs(t -> MagicConditionFactory.EnchantedIs(permanents(t))),
        EnchantedCountersAtLeast(t -> MagicConditionFactory.EnchantedCounterAtLeast(counter(t), amount(t))),
        EnchantedPowerAtLeast(t -> MagicConditionFactory.EnchantedPowerAtLeast(amount(t))),

        NoneOnBattlefield(t -> MagicConditionFactory.BattlefieldEqual(permanents(t), 0)),
        OnBattlefield(t -> MagicConditionFactory.BattlefieldAtLeast(permanents(t), 1)),
        AtLeastOnBattlefield(t -> MagicConditionFactory.BattlefieldAtLeast(permanents(t), amount(t))),

        YourLifeAtLeast(t -> MagicConditionFactory.YouLifeAtLeast(number(t))),
        YourLifeAtMost(t -> MagicConditionFactory.YouLifeOrLess(number(t))),
        YouGainedLife(t -> MagicConditionFactory.YouGainLifeOrMore(number(t))),
        OpponentGainedLife(t -> MagicConditionFactory.OpponentGainLifeOrMore(number(t))),
        OpponentLostLife(t -> MagicConditionFactory.OpponentLoseLifeOrMore(number(t))),
        DevotionAtLeast(t -> MagicConditionFactory.DevotionAtLeast(MagicColor.getColor(t.capture("color")), number(t)));

        private final Function<ParseTree, MagicCondition> builder;

        Kind(final Function<ParseTree, MagicCondition> aBuilder) {
            builder = aBuilder;
        }
    }

    /** Returns the condition or every restriction of a clause, empty if one of them is not supported. */
    static List<MagicCondition> buildAll(final ParseTree clause) {
        final List<MagicCondition> conditions = new ArrayList<>();
        if (clause.child("restrictions") == null) {
            conditions.add(build(clause));
        } else {
            addRestrictions(clause.child("restrictions"), conditions);
        }
        if (conditions.contains(null)) {
            return Collections.emptyList();
        }
        if (clause.getLabel() == ARTIFICIAL_ONLY) {
            conditions.replaceAll(MagicArtificialCondition::new);
        }
        return conditions;
    }

    private static void addRestrictions(final ParseTree restrictions, final List<MagicCondition> conditions) {
        if (restrictions.child("restrictions") != null) {
            addRestrictions(restrictions.child("restrictions"), conditions);
        }
        final ParseTree restriction = restrictions.child("last").child("only");
        // "only if A and B" is the same as "only if A and only if B"
        if (restriction.getLabel() == Kind.Both) {
            conditions.add(build(restriction.child("first")));
            conditions.add(build(restriction.child("second")));
        } else {
            conditions.add(build(restriction));
        }
    }

    /** Throws ScriptParseException if the text is not a single condition, or is ambiguous. */
    static MagicCondition buildOrThrow(final String text) {
        final List<MagicCondition> conditions = ConditionGrammar.build(text);
        if (conditions.size() != 1) {
            throw new ScriptParseException("not a single condition \"" + text + "\"");
        }
        return conditions.get(0);
    }

    static MagicCondition buildOrThrow(final ParseTree tree) {
        final MagicCondition condition = build(tree);
        if (condition == null) {
            throw new ScriptParseException("unknown condition \"" + tree.getText() + "\"");
        }
        return condition;
    }

    static List<MagicCondition> buildAllOrThrow(final ParseTree clause) {
        final List<MagicCondition> conditions = buildAll(clause);
        if (conditions.isEmpty()) {
            throw new ScriptParseException("unknown restriction \"" + clause.getText() + "\"");
        }
        return conditions;
    }

    /** Returns null if there is no condition for it. */
    static MagicCondition build(final ParseTree tree) {
        if (tree.getLabel() instanceof MagicCondition) {
            return (MagicCondition)tree.getLabel();
        } else if (tree.getLabel() instanceof Kind) {
            return ((Kind)tree.getLabel()).builder.apply(tree);
        } else {
            return build(tree.child("only"));
        }
    }

    private static MagicTargetFilter<MagicPermanent> permanents(final ParseTree tree) {
        return tree.permanents(tree.capture("wordrun"));
    }

    private static MagicTargetFilter<MagicCard> cardsInGraveyard(final ParseTree tree) {
        return tree.cards(tree.capture("wordrun") + " from your graveyard");
    }

    private static MagicCounterType counter(final ParseTree tree) {
        return MagicCounterType.getCounterRaw(tree.capture("word1"));
    }

    private static int amount(final ParseTree tree) {
        return EnglishToInt.convert(tree.capture("amount"));
    }

    /** the number, or one if the sentence has none */
    private static int number(final ParseTree tree) {
        return tree.capture("number") == null ? 1 : Integer.parseInt(tree.capture("number"));
    }
}
