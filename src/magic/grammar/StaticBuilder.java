package magic.grammar;

import java.util.ArrayList;
import java.util.List;

import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAbilityList;
import magic.model.MagicAbilityStore;
import magic.model.MagicAmount;
import magic.model.MagicAmountParser;
import magic.model.MagicPermanent;
import magic.model.MagicPowerToughness;
import magic.model.condition.MagicCondition;
import magic.model.condition.MagicConditionFactory;
import magic.model.mstatic.MagicStatic;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;

/** Builds the static abilities that a parsed sentence stands for. */
final class StaticBuilder {

    private StaticBuilder() {}

    enum Kind {
        Always,
        AsLongAs,
        Unless,
        ForEach,
        WhereX,
        Paired
    }

    /** label for abilities that start with "have" */
    static final Object HAVE = "Have";
    /** label for an ability in quotes */
    static final Object QUOTED = "Quoted";

    static void build(final ParseTree sentence, final MagicAbilityStore store) {
        switch ((Kind)sentence.getLabel()) {
            case Always:
                always(sentence, store);
                break;
            case AsLongAs:
                conditional(sentence, condition(sentence), store);
                break;
            case Unless:
                conditional(sentence, MagicConditionFactory.Unless(condition(sentence)), store);
                break;
            case ForEach:
            case WhereX:
                store.add(MagicStatic.genPTStatic(affected(sentence), amount(sentence), multiplier(sentence)));
                break;
            case Paired:
                paired(sentence, store);
                break;
            default:
                throw new IllegalArgumentException("unknown sentence " + sentence);
        }
    }

    private static void always(final ParseTree sentence, final MagicAbilityStore store) {
        final MagicTargetFilter<MagicPermanent> affected = affected(sentence);
        final ParseTree effect = sentence.child("effect");
        final ParseTree abilities = effect.child("abilities");
        if (effect.child("pt") == null && !startsWithHave(abilities)) {
            // "SN can't block" is an ability of SN itself, not one that it gives
            final String text = "SN " + abilities.getText();
            final MagicAbility own = sentence.capture("affected").equalsIgnoreCase("SN") ?
                MagicAbility.getAbility(text) :
                MagicAbility.LordGainCan;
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

    private static void conditional(final ParseTree sentence, final MagicCondition condition, final MagicAbilityStore store) {
        final MagicTargetFilter<MagicPermanent> affected = affected(sentence);
        final ParseTree effect = sentence.child("effect");
        if (effect.child("pt") != null) {
            final int[] pt = pt(effect);
            store.add(MagicStatic.genPTStatic(condition, affected, pt[0], pt[1]));
        }
        if (effect.child("abilities") != null) {
            store.add(MagicStatic.genABStatic(condition, affected, abilities(effect.child("abilities"))));
        }
    }

    private static void paired(final ParseTree sentence, final MagicAbilityStore store) {
        final ParseTree effect = sentence.child("effect");
        if (effect.child("pt") != null) {
            final int[] pt = pt(effect);
            store.add(MagicStatic.genPTStatic(pt[0], pt[1]));
        }
        if (effect.child("abilities") != null) {
            store.add(MagicStatic.linkedABStatic(abilities(effect.child("abilities"))));
        }
    }

    private static MagicTargetFilter<MagicPermanent> affected(final ParseTree sentence) {
        return MagicTargetFilterFactory.Permanent(sentence.capture("affected"));
    }

    private static MagicCondition condition(final ParseTree sentence) {
        final MagicCondition condition = ConditionBuilder.build(sentence.child("condition"));
        if (condition == null) {
            throw new ScriptParseException("unknown condition \"" + sentence.capture("condition") + "\"");
        }
        return condition;
    }

    private static MagicAmount amount(final ParseTree sentence) {
        return MagicAmountParser.build(sentence.capture("amount"));
    }

    /** the change for each one that is counted, where X counts as one */
    private static MagicPowerToughness multiplier(final ParseTree sentence) {
        final int[] pt = pt(sentence);
        return new MagicPowerToughness(pt[0], pt[1]);
    }

    private static int[] pt(final ParseTree tree) {
        final String[] pt = tree.capture("pt").replace("+", "").replaceAll("[Xx]", "1").split("/");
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

    private static void addAbility(final ParseTree ability, final MagicAbilityList list) {
        // a restriction without "have" is not wrapped in an ability
        final String text = ability.child("ability") == null ? ability.getText() : ability.capture("ability");
        if (ability.getLabel() == QUOTED) {
            addQuoted(MagicAbility.renameThis(text.substring(1, text.length() - 1).trim()), list);
        } else {
            addNamed(text, list);
        }
        if (ability.child("ability2") != null) {
            addNamed(ability.capture("ability2"), list);
        }
    }

    private static void addQuoted(final String text, final MagicAbilityList list) {
        final ActivatedGrammar.Match activated = ActivatedGrammar.match(text);
        if (activated != null) {
            activated.addAbility(list);
            return;
        }
        if (ActivatedGrammar.isActivated(text)) {
            throw new ScriptParseException("unknown activated ability \"" + text + "\"");
        }
        if (!TriggerGrammar.isTrigger(text)) {
            // no grammar for these yet
            addNamed(text, list);
            return;
        }
        final TriggerGrammar.Match trigger = TriggerGrammar.match(text);
        if (trigger == null) {
            throw new ScriptParseException("unknown trigger \"" + text + "\"");
        }
        trigger.addAbility(list);
    }

    private static void addNamed(final String text, final MagicAbilityList list) {
        final KeywordGrammar.Match keyword = KeywordGrammar.match(text);
        if (keyword != null) {
            keyword.addAbility(list);
            return;
        }
        // restrictions, such as "can't block"
        MagicAbility.getAbility(text).addAbility(list, text);
    }
}
