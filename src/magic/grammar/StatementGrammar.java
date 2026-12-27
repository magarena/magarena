package magic.grammar;

import magic.model.MagicAbility;
import magic.model.event.MagicCostEvent;

/**
 * Rules for static abilities that are a fixed sentence, unlike those in {@link StaticGrammar}.
 * Each is labelled with its ability, see {@link StatementBuilder}.
 */
final class StatementGrammar {

    private StatementGrammar() {}

    private static void statement(final Grammar g, final MagicAbility ability, final String... alternatives) {
        for (final String alternative : alternatives) {
            g.labelled("Statement", ability, alternative);
        }
    }

    /** Adds "Statement". */
    static void addTo(final Grammar g) {
        casting(g);
        entering(g);
        others(g);
    }

    private static void casting(final Grammar g) {
        statement(g, MagicAbility.CannotBeCountered, "<SN> can't be countered");
        statement(g, MagicAbility.CastRestriction, "cast <SN> <restricted:Restricted>");
        g.rule("Restricted", "<restrictions:Restrictions>");
        g.labelled("Restricted", ConditionBuilder.ARTIFICIAL_ONLY, "with ai <restrictions:Restrictions>");
        statement(g, MagicAbility.AdditionalCost, "as an additional cost to cast <SN> , <cost:Cost>");

        // not rules text, but how a script writes an ability of another kind that comes down to this
        g.terminal("CostName", Terminal.tail(s -> true, "Pay 2 life", "Pay 4R"));
        statement(g, MagicAbility.AlternateCost, "alt cost <costs:NamedCosts> named <name:CostName>");
        // no permanents, as those can be "named" too
        g.rule("NamedCosts", "<last:NamedCost>", "<costs:NamedCosts> , <last:NamedCost>");
        g.labelled("NamedCost", MagicCostEvent.PayMana, "<manacost:Mana>");
        g.labelled("NamedCost", MagicCostEvent.PayLife, "pay <number:Number> life");
    }

    private static void entering(final Grammar g) {
        statement(g, MagicAbility.EntersChooseOpponent, "as <SN> enters the battlefield , choose an opponent");
        statement(g, MagicAbility.EntersChoosePlayer, "as <SN> enters the battlefield , choose a player");
        statement(g, MagicAbility.EntersAsCopy, "you may have <SN> enter the battlefield as a copy of any <wordrun:Copied>");
        g.rule("Copied", "<BarePermanent> on the battlefield", "<EitherPermanent> <Control>", "<Card> in a graveyard");
        statement(g, MagicAbility.ShockLand,
            "as <SN> enters the battlefield , you may <cost:Cost> . if you don't , <SN> enters the battlefield tapped"
        );

        statement(g, MagicAbility.LibraryInsteadOfGraveyard,
            "if <SN> would be put into a graveyard from anywhere , reveal <SN> and shuffle it into its owner's library instead"
        );
        statement(g, MagicAbility.OpponentDiscardOntoBattlefield,
            "if a spell or ability an opponent controls causes you to discard <SN> , " +
            "put it onto the battlefield instead of putting it into your graveyard"
        );
    }

    private static void others(final Grammar g) {
        statement(g, MagicAbility.ChooseNotUntap, "you may choose not to untap <SN> during your untap step");
        statement(g, MagicAbility.CannotBeTheTargetOfNonGreen,
            "<SN> can't be the target of nongreen spells or abilities from nongreen sources"
        );
        statement(g, MagicAbility.CannotBeTheTargetOfBlackOrRedOpponentSpell,
            "<SN> can't be the target of black or red spells your opponents control"
        );
        statement(g, MagicAbility.ExertWhenAttack, "you may exert <SN> as it attacks");
        // the trigger is part of the choice, it cannot stand by itself, and its effect has a period of its own
        g.labelled("WithTrigger", MagicAbility.ExertTrigger, "you may exert <SN> as it attacks . when you do , <effect:Effects>");
    }
}
