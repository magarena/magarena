package magic.grammar;

import magic.model.event.MagicCostEvent;

/**
 * Grammar for "[costs]: [effect]", including mana and loyalty abilities, which may
 * be followed by restrictions such as "Activate this ability only once each turn."
 * <p>
 * This only describes the sentence, {@link ActivatedBuilder} decides what it means.
 */
final class ActivatedGrammar {

    private static final String START = "Activated";
    static final String RESTRICTED = "activate this ability";

    private ActivatedGrammar() {}

    /** Adds "Activated". */
    static void addTo(final Grammar g) {
        g.labelled(START, ActivatedBuilder.Kind.Effect, "<costs:Costs> : <effect:Effects>");
        g.labelled(START, ActivatedBuilder.Kind.Effect, "<costs:Costs> : <effect:Effects> <limits:Limits>");
        g.rule("Limits", "<last:ActivationLimit>", "<limits:Limits> <last:ActivationLimit>");
        g.rule("ActivationLimit", RESTRICTED + " <restrictions:Restrictions> .");
        g.labelled("ActivationLimit", ConditionBuilder.ARTIFICIAL_ONLY, RESTRICTED + " with ai <restrictions:Restrictions> .");

        mana(g);

        g.terminal("Loyalty", Terminal.token(Terminal.matching("[+\u2212]?" + CommonRules.NUMBER), "+1", "0", "\u22123"));
        g.labelled(START, ActivatedBuilder.Kind.Loyalty, "<Loyalty> : <effect:Effects>");
    }

    private static void mana(final Grammar g) {
        g.labelled(START, ActivatedBuilder.Kind.Mana, "<costs:Costs> : add <mana:ManaChoice> .");
        g.labelled(START, ActivatedBuilder.Kind.Mana, "<costs:Costs> : add <mana:ManaChoice> . <limits:Limits>");
        g.labelled(START, ActivatedBuilder.Kind.Mana, "<costs:Costs> : add <mana:ManaChoice> . <also:SideEffect> .");
        g.terminal("OneMana", Terminal.token(Terminal.matching("\\{[" + CostGrammar.COLORS + "c]\\}"), "{W}", "{C}"));
        g.rule("ManaChoice",
            "<OneMana>", "<OneMana> or <OneMana>", "<OneMana> , <OneMana> , or <OneMana>", "one mana of any color"
        );
        // mana abilities do not use the stack, so these happen together with paying the costs
        g.labelled("SideEffect", MagicCostEvent.DamageYou, "<SN> deals <number:Number> damage to you");
        g.labelled("SideEffect", MagicCostEvent.DoesntUntap, "<SN> doesn't untap during your next untap step");
        g.labelled("SideEffect", MagicCostEvent.AddCounterSelf, "put <amount:An> " + CommonRules.COUNTER + " on <SN>");
    }
}
