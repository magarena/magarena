package magic.grammar;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import magic.exception.ScriptParseException;
import magic.model.MagicAbilityStore;
import magic.model.event.MagicCostEvent;

/**
 * Grammar for "[costs]: [effect]", including mana and loyalty abilities, which may
 * be followed by restrictions such as "Activate this ability only once each turn."
 * <p>
 * This only describes the sentence, {@link ActivatedBuilder} decides what it means.
 * As in {@link TriggerGrammar}, every sentence must have exactly one derivation.
 */
public final class ActivatedGrammar {

    private static final String START = "Activated";
    private static final String RESTRICTED = "activate this ability";

    private static final Pattern ACTIVATED = Pattern.compile("[^\"\u2018]+: .*");

    private static final Grammar GRAMMAR = create();
    private static final EarleyParser PARSER = new EarleyParser(GRAMMAR, START);

    private ActivatedGrammar() {}

    /**
     * Returns the only way to read the text, or null if there is none.
     * Throws ScriptParseException if there is more than one way.
     */
    public static Match match(final String text) {
        final List<ParseTree> trees = parse(text);
        if (trees.size() > 1) {
            throw new ScriptParseException("ambiguous activated ability \"" + text + "\"\n  " + trees.get(0) + "\n  " + trees.get(1));
        }
        return trees.isEmpty() ? null : new Match(trees.get(0));
    }

    /** True if the text has something in front of a colon, so it should be one that the grammar covers. */
    static boolean isActivated(final String text) {
        return ACTIVATED.matcher(text).matches();
    }

    static List<ParseTree> parse(final String text) {
        return PARSER.parse(text);
    }

    static Grammar getGrammar() {
        return GRAMMAR;
    }

    public static final class Match {
        private final ParseTree tree;

        private Match(final ParseTree aTree) {
            tree = aTree;
        }

        /** Throws ScriptParseException if it has a part that is not supported. */
        public void addAbility(final MagicAbilityStore store) {
            ActivatedBuilder.build(tree, store);
        }
    }

    private static Grammar create() {
        final Grammar g = new Grammar();
        CommonRules.addTo(g);
        ConditionGrammar.addTo(g);
        ConditionGrammar.addRestrictionsTo(g);
        CostGrammar.addTo(g);

        // effects are not part of the grammar yet, only the restrictions after them are
        g.terminal("Effect", Terminal.tailBefore(RESTRICTED,
            s -> !s.toLowerCase(Locale.ENGLISH).startsWith("add "),
            "draw a card.", "SN deals 1 damage to each creature, then you gain 1 life."
        ));
        g.labelled(START, ActivatedBuilder.Kind.Effect, "<costs:Costs> : <effect:Effect>");
        g.labelled(START, ActivatedBuilder.Kind.Effect, "<costs:Costs> : <effect:Effect> <limits:Limits>");
        g.rule("Limits", "<last:Restricted>", "<limits:Limits> <last:Restricted>");
        g.rule("Restricted", RESTRICTED + " <restrictions:Restrictions> .");
        g.labelled("Restricted", ConditionBuilder.ARTIFICIAL_ONLY, RESTRICTED + " with ai <restrictions:Restrictions> .");

        mana(g);

        g.terminal("Loyalty", Terminal.token(s -> s.matches("[+\u2212]?[0-9]+"), "+1", "0", "\u22123"));
        g.terminal("LoyaltyEffect", Terminal.tail(s -> true, "draw a card."));
        g.labelled(START, ActivatedBuilder.Kind.Loyalty, "<Loyalty> : <LoyaltyEffect>");
        return g.validate();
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
