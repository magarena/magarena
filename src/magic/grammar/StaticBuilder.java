package magic.grammar;

import java.util.ArrayList;
import java.util.List;

import magic.data.EnglishToInt;
import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAbilityList;
import magic.model.MagicAbilityStore;
import magic.model.MagicAmountParser;
import magic.model.MagicCardDefinition;
import magic.model.MagicCounterType;
import magic.model.MagicPermanent;
import magic.model.MagicPowerToughness;
import magic.model.condition.MagicCondition;
import magic.model.condition.MagicConditionFactory;
import magic.model.event.MagicETBEvent;
import magic.model.event.MagicHandCastActivation;
import magic.model.event.MagicMatchedCostEvent;
import magic.model.mstatic.MagicStatic;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.trigger.EntersWithCounterTrigger;

/**
 * Builds the static abilities that a parsed sentence stands for.
 * Throws ScriptParseException if the game does not have the clause with that modifier.
 */
final class StaticBuilder {

    /** name of an alternative cost that has none of its own */
    private static final String ALTERNATIVE = "Alt";

    private StaticBuilder() {}

    enum Modifier {
        Always,
        AsLongAs,
        Unless,
        If,
        ForEach,
        WhereX,
        Paired
    }

    enum Clause {
        Changes,
        EntersTapped,
        EntersWithCounters,
        CostsLess,
        CostsMore,
        HasAlternativeCost,
        HasCharacteristic,
        PreventsDamage,
        CantBlockSelf,
        ControlsEnchanted
    }

    /** whose spells have another cost */
    enum Caster {
        Self,
        You,
        Anyone
    }

    /** label for abilities that start with "have" */
    static final Object HAVE = "Have";

    static void build(final ParseTree ability, final MagicAbilityStore store) {
        if (ability.child("statement") != null) {
            StatementBuilder.build(ability.child("statement"), store);
            return;
        }
        final ParseTree sentence = ability.child("sentence");
        final Modifier modifier = (Modifier)sentence.getLabel();
        if (modifier == Modifier.Paired) {
            paired(sentence.child("effect"), store);
            return;
        }
        final ParseTree clause = sentence.child("clause");
        switch ((Clause)clause.getLabel()) {
            case Changes:
                changes(sentence, modifier, clause, store);
                break;
            case EntersTapped:
                entersTapped(sentence, modifier, clause, store);
                break;
            case EntersWithCounters:
                entersWithCounters(sentence, modifier, clause, store);
                break;
            case CostsLess:
            case CostsMore:
                costs(sentence, modifier, clause, store);
                break;
            case HasAlternativeCost:
                alternativeCost(sentence, modifier, clause, store);
                break;
            case HasCharacteristic:
                only((MagicAbility)clause.child("characteristic").getLabel(), sentence, modifier, clause, store);
                break;
            case PreventsDamage:
                only((MagicAbility)clause.child("damage").getLabel(), sentence, modifier, clause, store);
                break;
            case CantBlockSelf:
                only(MagicAbility.CannotBeBlockedByPermanent2, sentence, modifier, clause, store);
                break;
            case ControlsEnchanted:
                only(MagicAbility.ControlEnchanted, sentence, modifier, clause, store);
                break;
            default:
                throw new IllegalArgumentException("unknown clause " + clause);
        }
    }

    private static ScriptParseException unsupported(final ParseTree sentence) {
        return new ScriptParseException("unsupported static ability \"" + sentence.getText() + "\"");
    }

    /** The game only has this ability without a modifier, the captures of the clause are its arguments. */
    private static void only(
        final MagicAbility ability,
        final ParseTree sentence,
        final Modifier modifier,
        final ParseTree clause,
        final MagicAbilityStore store
    ) {
        if (modifier != Modifier.Always) {
            throw unsupported(sentence);
        }
        ability.addAbility(store, clause);
    }

    private static void changes(final ParseTree sentence, final Modifier modifier, final ParseTree clause, final MagicAbilityStore store) {
        final MagicTargetFilter<MagicPermanent> affected = affected(clause);
        final ParseTree effect = clause.child("effect");
        // only "where X is" says what X is
        if ((effect.child("x") != null) != (modifier == Modifier.WhereX)) {
            throw unsupported(sentence);
        }
        switch (modifier) {
            case Always:
                always(clause, affected, effect, store);
                break;
            case AsLongAs:
                conditional(condition(sentence), affected, effect, store);
                break;
            case Unless:
                conditional(MagicConditionFactory.Unless(condition(sentence)), affected, effect, store);
                break;
            case ForEach:
            case WhereX:
                if (effect.child("abilities") != null) {
                    throw unsupported(sentence);
                }
                // the change for each one that is counted, where X counts as one
                final int[] pt = pt(effect);
                store.add(MagicStatic.genPTStatic(
                    affected, MagicAmountParser.build(sentence.capture("amount")), new MagicPowerToughness(pt[0], pt[1])
                ));
                break;
            default:
                throw unsupported(sentence);
        }
    }

    private static void always(
        final ParseTree clause,
        final MagicTargetFilter<MagicPermanent> affected,
        final ParseTree effect,
        final MagicAbilityStore store
    ) {
        final ParseTree abilities = effect.child("abilities");
        if (effect.child("pt") == null && !startsWithHave(abilities)) {
            // "SN can't block" is an ability of SN itself, not one that it gives
            final String text = "SN " + abilities.getText();
            final MagicAbility own = isSelf(clause) ? MagicAbility.getAbility(text) : MagicAbility.LordGainCan;
            if (own != MagicAbility.LordGainCan) {
                own.addAbility(store, text);
            } else {
                store.add(MagicStatic.genABGameStatic(affected, abilities(abilities)));
            }
            return;
        }
        if (effect.child("pt") != null) {
            final int[] pt = pt(effect);
            store.add(MagicStatic.genPTStatic(affected, pt[0], pt[1]));
        }
        if (abilities != null) {
            store.add(MagicStatic.genABStatic(affected, abilities(abilities)));
        }
    }

    private static void conditional(
        final MagicCondition condition,
        final MagicTargetFilter<MagicPermanent> affected,
        final ParseTree effect,
        final MagicAbilityStore store
    ) {
        if (effect.child("pt") != null) {
            final int[] pt = pt(effect);
            store.add(MagicStatic.genPTStatic(condition, affected, pt[0], pt[1]));
        }
        if (effect.child("abilities") != null) {
            store.add(MagicStatic.genABStatic(condition, affected, abilities(effect.child("abilities"))));
        }
    }

    private static void paired(final ParseTree effect, final MagicAbilityStore store) {
        if (effect.child("x") != null) {
            throw unsupported(effect);
        }
        if (effect.child("pt") != null) {
            final int[] pt = pt(effect);
            store.add(MagicStatic.genPTStatic(pt[0], pt[1]));
        }
        if (effect.child("abilities") != null) {
            store.add(MagicStatic.linkedABStatic(abilities(effect.child("abilities"))));
        }
    }

    private static void entersTapped(final ParseTree sentence, final Modifier modifier, final ParseTree clause, final MagicAbilityStore store) {
        if (modifier == Modifier.Always && isSelf(clause)) {
            MagicAbility.EntersTapped.addAbility(store);
        } else if (modifier == Modifier.Always) {
            MagicAbility.OtherEntersTapped.addAbility(store, new Arguments(sentence.getText()).with("wordrun", clause.capture("affected")));
        } else if (modifier == Modifier.Unless && isSelf(clause)) {
            store.addAbility(MagicAbility.EntersTappedUnless);
            store.add(MagicETBEvent.tappedUnless(MagicConditionFactory.Unless(condition(sentence))));
        } else {
            throw unsupported(sentence);
        }
    }

    private static void entersWithCounters(final ParseTree sentence, final Modifier modifier, final ParseTree clause, final MagicAbilityStore store) {
        final String amount = clause.capture("word1");
        if (!isSelf(clause)) {
            throw unsupported(sentence);
        } else if (modifier == Modifier.Always || modifier == Modifier.ForEach) {
            MagicAbility.EntersWithCounter.addAbility(store, new Arguments(sentence.getText())
                .with("word1", amount)
                .with("word2", clause.capture("word2"))
                .with("wordrun", sentence.capture("amount"))
            );
        } else if (modifier == Modifier.If && !amount.equalsIgnoreCase("X")) {
            store.addAbility(MagicAbility.EntersWithCounterCond);
            store.add(new EntersWithCounterTrigger(
                MagicCounterType.getCounterRaw(clause.capture("word2")), EnglishToInt.convert(amount), condition(sentence)
            ));
        } else {
            throw unsupported(sentence);
        }
    }

    private static void costs(final ParseTree sentence, final Modifier modifier, final ParseTree clause, final MagicAbilityStore store) {
        final boolean isLess = clause.getLabel() == Clause.CostsLess;
        final Caster caster = (Caster)clause.child("spells").getLabel();
        final String mana = clause.capture("manacost");
        final Arguments arguments = new Arguments(sentence.getText())
            .with("wordrun", clause.child("spells").capture("wordrun"))
            .with("manacost", mana)
            .with("any", sentence.capture("amount"));
        if (modifier == Modifier.Always && caster == Caster.You) {
            (isLess ? MagicAbility.YourCardLessToCast : MagicAbility.YourCardMoreToCast).addAbility(store, arguments);
        } else if (modifier == Modifier.Always && caster == Caster.Anyone && !isLess) {
            MagicAbility.CardMoreToCast.addAbility(store, arguments);
        } else if (modifier == Modifier.ForEach && caster == Caster.Self && isLess && mana.equals("{1}")) {
            MagicAbility.SelfLessToCastEach.addAbility(store, arguments);
        } else if (modifier == Modifier.If && caster == Caster.Self && isLess && mana.matches("\\{[0-9]+\\}")) {
            store.addAbility(MagicAbility.SelfLessToCastCond);
            store.add(MagicHandCastActivation.reduction(
                (MagicCardDefinition)store, Integer.parseInt(mana.substring(1, mana.length() - 1)), condition(sentence)
            ));
        } else {
            throw unsupported(sentence);
        }
    }

    private static void alternativeCost(final ParseTree sentence, final Modifier modifier, final ParseTree clause, final MagicAbilityStore store) {
        final MagicCardDefinition card = (MagicCardDefinition)store;
        final List<MagicMatchedCostEvent> costs = CostBuilder.buildCast(clause.child("costs"));
        if (modifier == Modifier.Always) {
            store.addAbility(MagicAbility.AlternateCost2);
            store.add(MagicHandCastActivation.create(card, costs, ALTERNATIVE));
        } else if (modifier == Modifier.If) {
            store.addAbility(MagicAbility.AlternateCostIf);
            store.add(MagicHandCastActivation.create(
                card, new MagicCondition[]{condition(sentence), MagicCondition.CARD_CONDITION}, costs, ALTERNATIVE
            ));
        } else {
            throw unsupported(sentence);
        }
    }

    private static boolean isSelf(final ParseTree clause) {
        return clause.capture("affected").equalsIgnoreCase("SN");
    }

    private static MagicTargetFilter<MagicPermanent> affected(final ParseTree sentence) {
        return MagicTargetFilterFactory.Permanent(sentence.capture("affected"));
    }

    private static MagicCondition condition(final ParseTree sentence) {
        return ConditionBuilder.buildOrThrow(sentence.child("condition"));
    }

    private static int[] pt(final ParseTree tree) {
        final String[] pt = (tree.child("x") != null ? tree.capture("x") : tree.capture("pt")).replace("+", "").replaceAll("[Xx]", "1").split("/");
        return new int[]{Integer.parseInt(pt[0]), Integer.parseInt(pt[1])};
    }

    private static boolean startsWithHave(final ParseTree abilities) {
        return abilities.child("abilities") != null ?
            startsWithHave(abilities.child("abilities")) :
            abilities.getLabel() == HAVE;
    }

    private static MagicAbilityList abilities(final ParseTree abilities) {
        final MagicAbilityList list = new MagicAbilityList();
        final List<ParseTree> inOrder = new ArrayList<>();
        for (ParseTree tree = abilities; tree != null; tree = tree.child("abilities")) {
            inOrder.add(0, tree.child("last"));
        }
        for (final ParseTree ability : inOrder) {
            addAbility(ability, list);
        }
        return list;
    }

    private static void addAbility(final ParseTree given, final MagicAbilityList list) {
        // a limitation without "have" is not wrapped in an ability
        final String limitation = given.child("limitation") != null ? given.capture("limitation") : given.getText();
        if (given.child("keyword") != null) {
            KeywordBuilder.add(given.child("keyword"), list);
            if (given.child("keyword2") != null) {
                KeywordBuilder.add(given.child("keyword2"), list);
            }
        } else if (given.child("quoted") != null) {
            final String quoted = given.capture("quoted");
            addQuoted(MagicAbility.renameThis(quoted.substring(1, quoted.length() - 1).trim()), list);
        } else {
            MagicAbility.getAbility(limitation).addAbility(list, limitation);
        }
    }

    private static void addQuoted(final String text, final MagicAbilityList list) {
        if (!AbilityGrammar.addAbility(list, text)) {
            // not part of the grammar yet
            MagicAbility.getAbility(text).addAbility(list, text);
        }
    }
}
