package magic.grammar;

import java.util.List;

import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAbilityStore;
import magic.model.event.MagicCostEvent;

/**
 * Grammar for when and for what cost spells can be cast, such as "Cast SN only during combat."
 * or "Red spells you cast cost {1} less to cast."
 * <p>
 * This only describes the sentence, {@link CastingBuilder} decides what it means.
 * As in {@link TriggerGrammar}, every sentence must have exactly one derivation.
 */
public final class CastingGrammar {

    private static final String START = "Casting";

    private static final Grammar GRAMMAR = create();
    private static final EarleyParser PARSER = new EarleyParser(GRAMMAR, START);

    private CastingGrammar() {}

    /**
     * Returns the only way to read the text, or null if there is none.
     * Throws ScriptParseException if there is more than one way.
     */
    public static Match match(final String text) {
        final List<ParseTree> trees = parse(text);
        if (trees.size() > 1) {
            throw new ScriptParseException("ambiguous casting ability \"" + text + "\"\n  " + trees.get(0) + "\n  " + trees.get(1));
        }
        return trees.isEmpty() ? null : new Match(trees.get(0));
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
            CastingBuilder.build(tree.child("sentence"), store);
        }
    }

    private static Grammar create() {
        final Grammar g = new Grammar();
        CommonRules.addTo(g);
        ConditionGrammar.addTo(g);
        ConditionGrammar.addRestrictionsTo(g);
        CostGrammar.addTo(g);
        StaticGrammar.addCountedTo(g);

        g.rule(START, "<sentence:Sentence>", "<sentence:Sentence> .");
        g.rule("Spell", "sn", "this spell");
        g.labelled("Sentence", MagicAbility.CannotBeCountered, "this spell can't be countered");

        g.labelled("Sentence", MagicAbility.CastRestriction, "cast <Spell> <restricted:Restricted>");
        g.rule("Restricted", "<restrictions:Restrictions>");
        g.labelled("Restricted", ConditionBuilder.ARTIFICIAL_ONLY, "with ai <restrictions:Restrictions>");

        costs(g);
        reductions(g);
        return g.validate();
    }

    private static void costs(final Grammar g) {
        g.labelled("Sentence", MagicAbility.AdditionalCost, "as an additional cost to cast <Spell> , <cost:Cost>");

        g.rule("ManaCost", "sn's mana cost", "this spell's mana cost");
        g.rule("OneCost", "<last:Cost>");
        g.rule("OneOrTwoCosts", "<last:Cost>", "<costs:OneCost> and <last:Cost>");
        g.labelled("Sentence", MagicAbility.AlternateCost2, "you may <costs:OneOrTwoCosts> rather than pay <ManaCost>");
        g.labelled("Sentence", MagicAbility.AlternateCostIf,
            "if <condition:Conditions> , you may <costs:OneOrTwoCosts> rather than pay <ManaCost>"
        );

        // not rules text, but how a script writes an ability of another kind that comes down to this
        g.terminal("CostName", Terminal.tail(s -> true, "Pay 2 life", "Pay 4R"));
        g.labelled("Sentence", MagicAbility.AlternateCost, "alt cost <costs:NamedCosts> named <name:CostName>");
        // no permanents, as those can be "named" too
        g.rule("NamedCosts", "<last:NamedCost>", "<costs:NamedCosts> , <last:NamedCost>");
        g.labelled("NamedCost", MagicCostEvent.PayMana, "<manacost:Mana>");
        g.labelled("NamedCost", MagicCostEvent.PayLife, "pay <number:Number> life");
    }

    private static void reductions(final Grammar g) {
        g.terminal("GenericMana", Terminal.token(s -> s.matches("\\{[0-9]+\\}"), "{1}", "{3}"));
        g.labelled("Sentence", MagicAbility.SelfLessToCastEach, "<Spell> costs {1} less to cast for each <any:CountedForCost>");
        g.rule("CountedForCost", "<Counted>", "<SpellType> and <SpellType> card in <CardZone>");
        g.labelled("Sentence", MagicAbility.SelfLessToCastCond,
            "<Spell> costs <reduction:GenericMana> less to cast if <condition:Conditions>"
        );

        g.rule("Spells",
            "spells", "<CardAdjectives> spells", "<SubType> and <SubType> spells", "<SpellType> and <SpellType> spells"
        );
        g.labelled("Sentence", MagicAbility.YourCardLessToCast, "<wordrun:Spells> you cast cost <manacost:Mana> less to cast");
        g.labelled("Sentence", MagicAbility.YourCardMoreToCast, "<wordrun:Spells> you cast cost <manacost:Mana> more to cast");
        g.labelled("Sentence", MagicAbility.CardMoreToCast, "<wordrun:Spells> cost <manacost:Mana> more to cast");
    }
}
