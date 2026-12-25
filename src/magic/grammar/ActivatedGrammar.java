package magic.grammar;

import java.util.Locale;

import magic.model.event.MagicCostEvent;

/**
 * Grammar for "[costs]: [effect]", including mana and loyalty abilities, which may
 * be followed by restrictions such as "Activate this ability only once each turn."
 * <p>
 * This only describes the sentence, {@link ActivatedBuilder} decides what it means.
 */
final class ActivatedGrammar {

    private static final String START = "Activated";
    private static final String RESTRICTED = "activate this ability";

    private ActivatedGrammar() {}

    /** Adds "Activated". */
    static void addTo(final Grammar g) {
        // the effect is a sentence of its own, see EffectBuilder, only the restrictions after it are read here
        g.terminal("ActivatedEffect", Terminal.tailBefore(RESTRICTED,
            s -> !s.toLowerCase(Locale.ENGLISH).startsWith("add "),
            "draw a card.", "SN deals 1 damage to each creature, then you gain 1 life."
        ));
        g.labelled(START, ActivatedBuilder.Kind.Effect, "<costs:Costs> : <effect:ActivatedEffect>");
        g.labelled(START, ActivatedBuilder.Kind.Effect, "<costs:Costs> : <effect:ActivatedEffect> <limits:Limits>");
        g.rule("Limits", "<last:ActivationLimit>", "<limits:Limits> <last:ActivationLimit>");
        g.rule("ActivationLimit", RESTRICTED + " <restrictions:Restrictions> .");
        g.labelled("ActivationLimit", ConditionBuilder.ARTIFICIAL_ONLY, RESTRICTED + " with ai <restrictions:Restrictions> .");

        mana(g);

        g.terminal("Loyalty", Terminal.token(s -> s.matches("[+\u2212]?[0-9]+"), "+1", "0", "\u22123"));
        g.terminal("LoyaltyEffect", Terminal.tail(s -> true, "draw a card."));
        g.labelled(START, ActivatedBuilder.Kind.Loyalty, "<Loyalty> : <effect:LoyaltyEffect>");
    }

    private static void mana(final Grammar g) {
        g.labelled(START, ActivatedBuilder.Kind.Mana, "<costs:Costs> : add <mana:ManaChoice> .");
        g.labelled(START, ActivatedBuilder.Kind.Mana, "<costs:Costs> : add <mana:ManaChoice> . <limits:Limits>");
        g.labelled(START, ActivatedBuilder.Kind.Mana, "<costs:Costs> : add <mana:ManaChoice> . <also:SideEffect> .");
        g.terminal("OneMana", Terminal.token(s -> s.matches("\\{[wubrgc]\\}"), "{W}", "{C}"));
        g.rule("ManaChoice",
            "<OneMana>", "<OneMana> or <OneMana>", "<OneMana> , <OneMana> , or <OneMana>", "one mana of any color"
        );
        // mana abilities do not use the stack, so these happen together with paying the costs
        g.labelled("SideEffect", MagicCostEvent.DamageYou, "sn deals <number:Number> damage to you");
        g.labelled("SideEffect", MagicCostEvent.DoesntUntap, "sn doesn't untap during your next untap step");
        g.labelled("SideEffect", MagicCostEvent.AddCounterSelf, "put <amount:An> <word1:CounterType> counter on sn");
    }
}
