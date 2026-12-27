package magic.grammar;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import magic.exception.ScriptParseException;
import magic.model.ARG;
import magic.model.MagicAbility;
import magic.model.MagicAbilityList;
import magic.model.MagicAbilityStore;
import magic.model.MagicAmount;
import magic.model.MagicAmountFactory;
import magic.model.MagicAmountParser;
import magic.model.MagicCard;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.RuleMatch;
import magic.model.condition.MagicArtificialCondition;
import magic.model.condition.MagicCondition;
import magic.model.condition.MagicConditionFactory;
import magic.model.condition.MagicConditionParser;
import magic.model.event.MagicCostEvent;
import magic.model.event.MagicMatchedCostEvent;
import magic.model.event.MagicRegularCostEvent;
import magic.model.event.MagicRuleEventAction;
import magic.model.event.MagicSourceEvent;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicCardFilterImpl;
import magic.model.target.MagicOtherPermanentTargetFilter;
import magic.model.target.MagicOtherTargetFilter;
import magic.model.target.MagicPermanentFilterImpl;
import magic.model.target.MagicPlayerFilterImpl;
import magic.model.target.MagicStackFilterImpl;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.target.MagicTargetType;

/**
 * Reads rules text with the ordered tables of regex, in which the first match wins.
 * The parts of a text have to be read by this parser as well, even if the game uses another one.
 */
final class RegexParser implements RulesParser {

    // but not the one in "half your life, rounded up"
    private static final String COMMA = "\\s*,(?!\\s*rounded)\\s*";

    private static final Pattern INTERVENING_IF = Pattern.compile("if " + ARG.COND + ", " + ARG.ANY, Pattern.CASE_INSENSITIVE);

    private static final Pattern OTHER = Pattern.compile("^(an)?other ", Pattern.CASE_INSENSITIVE);

    private static final Pattern SUB_ABILITY_LIST = Pattern.compile(
        "(?:has |have )?\"([^\"]+)\"(?:, and | and )?|" +
        "(?:has |have )?‘([^']+)'(?:, and | and )?|" +
        "(?:has |have )?([A-Za-z][^,]+)(?:, and | and )|" +
        "(?:has |have )?([A-Za-z][^,]+)"
    );

    @Override
    public void addAbility(final String text, final MagicAbilityStore store) {
        MagicAbility.getAbility(text).addAbility(store, text);
    }

    @Override
    public void addGranted(final String text, final MagicAbilityStore store) {
        addAbility(text, store);
    }

    @Override
    public MagicAbilityList abilities(final String names) {
        final MagicAbilityList abilityList = new MagicAbilityList();
        final Matcher m = SUB_ABILITY_LIST.matcher(names);
        while (m.find()) {
            final String part = m.group(1) != null ? m.group(1) :
                                m.group(2) != null ? m.group(2) :
                                m.group(3) != null ? m.group(3) :
                                m.group(4);
            addAbility(MagicAbility.renameThis(part), abilityList);
        }
        return abilityList;
    }

    @Override
    public MagicSourceEvent effect(final String text) {
        return buildEffect(MagicRuleEventAction.renameThisThat(text));
    }

    private MagicSourceEvent buildEffect(final String text) {
        final String[] part = text.split("~");
        final String rule = part[0];

        // handle intervening if clause
        final Matcher ifMatcher = INTERVENING_IF.matcher(rule);
        final boolean ifMatched = ifMatcher.matches();
        final MagicCondition ifCond = ifMatched ? composedCondition(ARG.cond(ifMatcher)) : MagicCondition.NONE;
        final String ruleWithoutIf = ifMatched ? ARG.any(ifMatcher) : rule;

        // handle effect with cost
        final MagicRuleEventAction costRuleAction = MagicRuleEventAction.match(ruleWithoutIf);
        final RuleMatch costMatcher = costRuleAction.matched(ruleWithoutIf);

        if (costRuleAction == MagicRuleEventAction.UnlessTheyPay) {
            if (ifMatched || part.length > 1) {
                throw new RuntimeException("unsupported effect \"" + text + "\"");
            }
            return MagicRuleEventAction.unlessTheyPay(costMatcher, buildEffect(ARG.wordrun(costMatcher)));
        }

        // handle actual effect
        final String innerEffect = costRuleAction.getEffect(costMatcher);
        final String ruleWithoutMay = innerEffect.isEmpty() ? ruleWithoutIf : innerEffect;
        final String effect = ruleWithoutMay.replaceFirst("^have ", "");

        final MagicRuleEventAction ruleAction = innerEffect.isEmpty() ? costRuleAction : MagicRuleEventAction.match(effect);
        final RuleMatch matcher = innerEffect.isEmpty() ? costMatcher : ruleAction.matched(effect);

        // handle cost
        final String costText = costRuleAction.getCost(costMatcher);
        final MagicMatchedCostEvent matchedCost = costText.isEmpty() ? MagicRegularCostEvent.NONE : cost(costText);

        final List<MagicSourceEvent> riders = new ArrayList<>();
        for (int i = 1; i < part.length; i++) {
            riders.add(buildEffect(MagicRuleEventAction.getRider(part[i])));
        }

        // only the grammar can write what is shown
        return MagicRuleEventAction.create(part, ifCond, costRuleAction, costMatcher, matchedCost, ruleAction, matcher, riders, choice -> text);
    }

    @Override
    public MagicAmount amount(final String text) {
        if (text == null || text.isEmpty()) {
            return MagicAmountFactory.One;
        }
        final String cleaned = text.replaceAll("^the number of ", "");
        for (final MagicAmountParser rule : MagicAmountParser.values()) {
            final Matcher matcher = rule.matcher(cleaned);
            if (matcher.matches()) {
                return rule.toAmount(matcher);
            }
        }
        throw new RuntimeException("unknown amount \"" + text + "\"");
    }

    @Override
    public MagicRegularCostEvent cost(final String text) {
        final String cost = MagicRuleEventAction.capitalize(
            text.replaceAll("\\.$","")
                .replaceAll("\\b(T|t)his " + ARG.THING + "( |\\.|'s|\\b)" + ARG.EVENQUOTES, "SN$3")
        );
        final MagicCostEvent costEvent = MagicCostEvent.build(cost);
        return new MagicRegularCostEvent(costEvent, RuleMatch.of(costEvent.matched(cost)));
    }

    @Override
    public List<MagicMatchedCostEvent> costs(final String text) {
        final List<MagicMatchedCostEvent> matched = new LinkedList<>();
        for (final String cost : text.split(COMMA)) {
            matched.add(cost(cost));
        }
        return matched;
    }

    @Override
    public List<MagicMatchedCostEvent> costsToCast(final String costs) {
        final String costsWithMana = costs.matches(".*" + ARG.MANACOST + ".*") ? costs : costs + ", {0}";
        return costs(costsWithMana.replaceFirst(ARG.MANACOST, "alt mana cost $1"));
    }

    @Override
    public MagicCondition condition(final String text) {
        final boolean aiOnly = text.startsWith("with AI ");
        final String processed = text
            .replaceFirst("^with AI ", "")
            .replaceFirst("^only ", "")
            .replaceFirst("^if ", "")
            .replaceFirst("\\.$", "");
        for (final MagicConditionParser rule : MagicConditionParser.values()) {
            final Matcher matcher = rule.matcher(processed);
            if (matcher.matches()) {
                final MagicCondition cond = rule.toCondition(matcher);
                return aiOnly ? new MagicArtificialCondition(cond) : cond;
            }
        }
        throw new RuntimeException("unknown condition \"" + text + "\"");
    }

    /** for conditions that all have to be true, such as the one of an effect */
    MagicCondition composedCondition(final String text) {
        final String[] parts = text.split(" and ");
        final MagicCondition[] conds = new MagicCondition[parts.length];
        for (int i = 0; i < parts.length; i++) {
            conds[i] = condition(parts[i]);
        }
        if (conds.length == 1) {
            return conds[0];
        } else {
            return MagicConditionFactory.compose(conds);
        }
    }

    @Override
    public List<MagicMatchedCostEvent> restrictions(final String text) {
        // "with AI" is for all of them
        final String prefix = text.startsWith("with AI ") ? "with AI " : "";
        final List<MagicMatchedCostEvent> matched = new LinkedList<>();
        for (final String part : text.substring(prefix.length()).split("(,)? and ")) {
            matched.add(condition(prefix + part));
        }
        return matched;
    }

    @Override
    @SuppressWarnings("unchecked")
    public MagicTargetFilter<MagicPermanent> permanents(final String text) {
        final String arg = MagicTargetFilterFactory.toSingular(text);
        final Matcher matcher = OTHER.matcher(arg);
        final boolean other = matcher.find();
        final String processed = matcher.replaceFirst("");
        final MagicTargetFilter<MagicPermanent> filter = (MagicPermanentFilterImpl)MagicTargetFilterFactory.single(processed);
        if (!filter.acceptType(MagicTargetType.Permanent)) {
            throw new ScriptParseException("unknown permanent filter \"" + text + "\"");
        }
        return other ? new MagicOtherPermanentTargetFilter(filter) : filter;
    }

    @Override
    @SuppressWarnings("unchecked")
    public MagicTargetFilter<MagicCard> cards(final String text) {
        final String arg = MagicTargetFilterFactory.toSingular(text);
        return (MagicCardFilterImpl)MagicTargetFilterFactory.single(arg);
    }

    @Override
    @SuppressWarnings("unchecked")
    public MagicTargetFilter<MagicPlayer> players(final String text) {
        final String arg = MagicTargetFilterFactory.toSingular(text);
        return (MagicPlayerFilterImpl)MagicTargetFilterFactory.single(arg);
    }

    @Override
    @SuppressWarnings("unchecked")
    public MagicTargetFilter<MagicItemOnStack> itemsOnStack(final String text) {
        final String arg = MagicTargetFilterFactory.toSingular(text);
        return (MagicStackFilterImpl)MagicTargetFilterFactory.single(arg);
    }

    @Override
    @SuppressWarnings("unchecked")
    public MagicTargetFilter<MagicTarget> targets(final String text) {
        final String arg = MagicTargetFilterFactory.toSingular(text);
        final Matcher matcher = OTHER.matcher(arg);
        final boolean other = matcher.find();
        final String processed = matcher.replaceFirst("");
        final MagicTargetFilter<MagicTarget> filter = (MagicTargetFilter<MagicTarget>)MagicTargetFilterFactory.single(processed);
        return other ? new MagicOtherTargetFilter(filter) : filter;
    }
}
