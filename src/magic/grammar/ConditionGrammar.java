package magic.grammar;

import java.util.Collections;
import java.util.List;

import magic.exception.ScriptParseException;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicRuleEventAction;

/**
 * Grammar for conditions, such as "you control a creature", and for restrictions on
 * when something can be done, such as "only during combat" or "only if [condition]".
 * <p>
 * This only describes the sentence, {@link ConditionBuilder} decides what it means.
 * As in {@link TriggerGrammar}, every sentence must have exactly one derivation.
 */
public final class ConditionGrammar {

    private static final String START = "Clause";

    private static final Grammar GRAMMAR = create();
    private static final EarleyParser PARSER = new EarleyParser(GRAMMAR, START);

    private ConditionGrammar() {}

    /**
     * Returns the conditions for the only way to read the text, or none if it is not supported.
     * There is one for each restriction, but "[condition] and [condition]" by itself is a single condition.
     * Throws ScriptParseException if there is more than one way.
     */
    public static List<MagicCondition> build(final String text) {
        final List<ParseTree> trees = parse(text);
        if (trees.size() > 1) {
            throw new ScriptParseException("ambiguous condition \"" + text + "\"\n  " + trees.get(0) + "\n  " + trees.get(1));
        }
        return trees.isEmpty() ?
            Collections.<MagicCondition>emptyList() :
            ConditionBuilder.buildAll(trees.get(0));
    }

    static List<ParseTree> parse(final String text) {
        return PARSER.parse(MagicRuleEventAction.renameThisThat(text));
    }

    static Grammar getGrammar() {
        return GRAMMAR;
    }

    private static Grammar create() {
        final Grammar g = new Grammar();
        g.include(CommonRules::addTo);
        g.include(ConditionGrammar::addTo);
        g.rule(START, "<only:Conditions>", "<restrictions:Restrictions>", "<restrictions:Restrictions> .");
        g.labelled(START, ConditionBuilder.ARTIFICIAL_ONLY, "with ai <restrictions:Restrictions>");
        g.labelled(START, ConditionBuilder.ARTIFICIAL_ONLY, "with ai <restrictions:Restrictions> .");
        g.include(ConditionGrammar::addRestrictionsTo);
        return g.validate();
    }

    /** Adds "Restrictions", which are read by ConditionBuilder.buildAll. Needs what {@link #addTo} adds. */
    static void addRestrictionsTo(final Grammar g) {
        g.rule("Restrictions",
            "<last:Restriction>",
            "<restrictions:Restrictions> and <last:Restriction>",
            "<restrictions:Restrictions> , and <last:Restriction>"
        );
        g.rule("Restriction", "only if <only:Conditions>", "only <only:Timing>", "<only:Timing>", "<only:Limit>");
        timings(g);
    }

    /** Adds "Conditions", and "Condition" for just one of them. Needs {@link CommonRules}. */
    static void addTo(final Grammar g) {
        g.rule("Conditions", "<only:Condition>");
        g.labelled("Conditions", ConditionBuilder.Kind.Both, "<first:Condition> and <second:Condition>");
        // the same "you" for both
        g.labelled("Conditions", ConditionBuilder.Kind.Both, "<first:YouControl> and <second:HaveNoCards>");
        g.rule("Condition", "<only:YouControl>");
        g.labelled("HaveNoCards", MagicCondition.HELLBENT, "have no cards in hand");

        g.rule("SomePermanent", "<BarePermanent>", "<first:BarePermanent> or <An> <second:BarePermanent>");
        g.rule("SomePermanents", "<BarePermanents>", "other <BarePermanents>");
        control(g);
        cards(g);
        self(g);
        attached(g);
        battlefield(g);
        players(g);
    }

    private static void condition(final Grammar g, final Object meaning, final String... alternatives) {
        for (final String alternative : alternatives) {
            g.labelled("Condition", meaning, alternative);
        }
    }

    private static void control(final Grammar g) {
        g.labelled("YouControl", ConditionBuilder.Kind.YouControl, "you control <An> <wordrun:SomePermanent>");
        g.labelled("YouControl", ConditionBuilder.Kind.YouControlAnother, "you control another <wordrun:SomePermanent>");
        g.labelled("YouControl", ConditionBuilder.Kind.YouControlAtLeast, "you control <amount:Amount> or more <wordrun:SomePermanents>");
        g.labelled("YouControl", ConditionBuilder.Kind.YouControlAtLeast, "you control at least <amount:Amount> <wordrun:SomePermanents>");
        g.labelled("YouControl", ConditionBuilder.Kind.YouControlAtMost, "you control <amount:Amount> or fewer <wordrun:SomePermanents>");
        g.labelled("YouControl", ConditionBuilder.Kind.YouControlNone, "you control no <wordrun:SomePermanents>");
        condition(g, ConditionBuilder.Kind.YouControlOrInGraveyard,
            "you control <An> <wordrun:SubType> or there is <An> <wordrun2:SubType> card in your graveyard"
        );
        condition(g, ConditionBuilder.Kind.OpponentControls,
            "an opponent controls <An> <wordrun:SomePermanent>",
            "defending player controls <An> <wordrun:SomePermanent>"
        );
        condition(g, ConditionBuilder.Kind.OpponentControlsAtLeast, "an opponent controls <amount:Amount> or more <wordrun:SomePermanents>");

        condition(g, MagicCondition.OPP_NOT_CONTROL_CREATURE_CONDITION, "no opponent controls a creature");
        condition(g, MagicCondition.OPP_NOT_CONTROL_WHITE_OR_BLUE_CREATURE_CONDITION, "no opponent controls a white or blue creature");
        condition(g, MagicCondition.MORE_CREATURES_THAN_DEFENDING, "you control more creatures than defending player");
        condition(g, MagicCondition.MORE_CREATURES_THAN_ATTACKING, "you control more creatures than attacking player");
        condition(g, MagicCondition.MORE_LANDS_THAN_DEFENDING, "you control more lands than defending player");
        condition(g, MagicCondition.MORE_LANDS_THAN_ATTACKING, "you control more lands than attacking player");
        condition(g, MagicCondition.OPP_MORE_LANDS, "an opponent controls more lands than you");
        condition(g, MagicCondition.OPP_MORE_CREATURES, "an opponent controls more creatures than you");
        condition(g, MagicCondition.FORMIDABLE, "creatures you control have total power 8 or greater");
        condition(g, MagicCondition.CONTROL_SINCE_LAST_TURN,
            "you've controlled sn continuously since the beginning of your most recent turn"
        );
    }

    private static void cards(final Grammar g) {
        g.rule("CardAdjective", "<Color>", "<NonColor>", "<SubType>", "<PermanentType>", "<NonPermanentType>", "<SpellType>", "<Quality>");
        g.rule("CardAdjectives", "<CardAdjective>", "<CardAdjectives> <CardAdjective>");
        g.rule("Card", "card", "<CardAdjectives> card");
        g.rule("Cards", "cards", "<CardAdjectives> cards", "<SpellType> and/or <SpellType> cards");

        condition(g, ConditionBuilder.Kind.GraveyardAtLeast,
            "there are <amount:Amount> or more <wordrun:Cards> in your graveyard",
            "you have <amount:Amount> or more <wordrun:Cards> in your graveyard",
            "<amount:Amount> or more <wordrun:Cards> are in your graveyard"
        );
        condition(g, ConditionBuilder.Kind.InGraveyard,
            "there is <An> <wordrun:Card> in your graveyard",
            "you have <An> <wordrun:Card> in your graveyard",
            "<An> <wordrun:Card> is in your graveyard"
        );
        condition(g, MagicCondition.EMPTY_GRAVEYARD_CONDITION, "there are no cards in your graveyard");
        condition(g, MagicCondition.DELIRIUM_CONDITION, "there are four or more card types among cards in your graveyard");
        condition(g, MagicCondition.OPP_GRAVEYARD_WITH_10_OR_MORE_CARDS_CONDTITION, "an opponent has ten or more cards in his or her graveyard");
        condition(g, MagicCondition.CREATURE_IN_A_GRAVEYARD, "there is a creature card in a graveyard");
        condition(g, MagicCondition.INSTANT_OR_SORCERY_IN_A_GRAVEYARD, "there is an instant or sorcery card in a graveyard");
        condition(g, MagicCondition.LIBRARY_HAS_20_OR_LESS_CARDS_CONDITION, "a library has twenty or fewer cards in it");

        condition(g, ConditionBuilder.Kind.YourHandAtLeast, "you have <amount:Amount> or more cards in hand");
        condition(g, ConditionBuilder.Kind.YourHandAtMost, "you have <amount:Amount> or fewer cards in hand");
        condition(g, ConditionBuilder.Kind.ThatHandAtLeast, "rn has <amount:Amount> or more cards in hand");
        condition(g, ConditionBuilder.Kind.ThatHandAtMost, "rn has <amount:Amount> or fewer cards in hand");
        condition(g, MagicCondition.EXACTLY_SEVEN_CARDS_IN_HAND_CONDITION, "you have exactly seven cards in hand");
        condition(g, MagicCondition.HELLBENT, "you have no cards in hand");
        condition(g, MagicCondition.THAT_HELLBENT, "rn has no cards in hand");
        condition(g, MagicCondition.OPPONENT_HELLBENT, "an opponent has no cards in hand");
        condition(g, MagicCondition.ANY_HELLBENT, "a player has no cards in hand");
        condition(g, MagicCondition.MOST_CARDS_IN_HAND_CONDITION, "you have more cards in hand than each opponent");
        condition(g, MagicCondition.HAS_CREATURE_IN_HAND, "you have a creature card in your hand");
        condition(g, MagicCondition.HAS_EQUIPMENT_IN_HAND, "you have an equipment card in your hand");
    }

    private static void self(final Grammar g) {
        g.rule("Self", "sn", "it");
        g.rule("SelfIs", "sn is", "it's");
        condition(g, ConditionBuilder.Kind.SelfIs, "<SelfIs> <An> <wordrun:SomePermanent>");
        condition(g, MagicCondition.IS_NOT_ENCHANTMENT, "<SelfIs> not an enchantment");
        condition(g, MagicCondition.IS_EQUIPPED, "<SelfIs> equipped");
        condition(g, MagicCondition.IS_ENCHANTED, "<SelfIs> enchanted");
        condition(g, MagicCondition.UNTAPPED_CONDITION, "<SelfIs> untapped");
        condition(g, MagicCondition.TAPPED_CONDITION, "<SelfIs> tapped");
        condition(g, MagicCondition.IS_MONSTROUS_CONDITION, "<SelfIs> monstrous");
        condition(g, MagicCondition.IS_RENOWNED_CONDITION, "<SelfIs> renowned");
        condition(g, MagicCondition.IS_BLOCKED_CONDITION, "<SelfIs> blocked");
        condition(g, MagicCondition.IS_ATTACKING_CONDITION, "<SelfIs> attacking");
        condition(g, MagicCondition.IS_ATTACKING_ALONE_CONDITION, "<SelfIs> attacking alone");
        condition(g, MagicCondition.HAS_EQUIPPED_CREATURE, "sn is being equipped");
        condition(g, MagicCondition.EMINENCE, "sn is in the command zone or on the battlefield");
        condition(g, MagicCondition.WAS_KICKED, "sn was kicked", "sn's surge cost was paid");
        condition(g, MagicCondition.CAST_FROM_HAND, "you cast it from your hand");
        condition(g, MagicCondition.ADDENDUM, "you cast sn during your main phase");
        condition(g, ConditionBuilder.Kind.HasKeyword, "<Self> has <keyword:Keyword>");

        condition(g, ConditionBuilder.Kind.CountersAtLeast,
            "<Self> has <amount:Amount> or more <word1:CounterType> counters on <Pronoun>",
            "there are <amount:Amount> or more <word1:CounterType> counters on sn"
        );
        condition(g, ConditionBuilder.Kind.CountersAtMost, "<Self> has <amount:Amount> or fewer <word1:CounterType> counters on <Pronoun>");
        condition(g, ConditionBuilder.Kind.HasCounter, "<Self> has <An> <word1:CounterType> counter on <Pronoun>");
        condition(g, ConditionBuilder.Kind.CountersEqual,
            "there is exactly <amount:Amount> <word1:CounterType> counter on sn",
            "there are exactly <amount:Amount> <word1:CounterType> counters on sn"
        );
        condition(g, ConditionBuilder.Kind.NoCounters,
            "<Self> has no <word1:CounterType> counters on <Pronoun>",
            "<Self> had no <word1:CounterType> counters on <Pronoun>",
            "there are no <word1:CounterType> counters on sn"
        );
    }

    private static void attached(final Grammar g) {
        // a subtype or type by itself is already a permanent
        g.rule("Characteristic", "<Color>", "<NonColor>", "<NonSubType>", "<NonPermanentType>", "<Quality>", "<Status>");
        condition(g, ConditionBuilder.Kind.EquippedIs,
            "equipped creature is <wordrun:Characteristic>",
            "equipped creature is <wordrun:BarePermanent>",
            "equipped creature is <An> <wordrun:SomePermanent>"
        );
        condition(g, ConditionBuilder.Kind.EnchantedIs,
            "enchanted creature is <wordrun:Characteristic>",
            "enchanted creature is <wordrun:BarePermanent>",
            "enchanted creature is <An> <wordrun:SomePermanent>"
        );
        condition(g, MagicCondition.ENCHANTED_IS_BASIC_MOUNTAIN, "enchanted land is a basic mountain");
        condition(g, ConditionBuilder.Kind.EnchantedCountersAtLeast,
            "enchanted creature has <amount:Amount> or more <word1:CounterType> counters on it"
        );
        condition(g, ConditionBuilder.Kind.EnchantedPowerAtLeast, "enchanted creature's power is <amount:Amount> or greater");
    }

    private static void battlefield(final Grammar g) {
        condition(g, ConditionBuilder.Kind.NoneOnBattlefield,
            "there are no <wordrun:SomePermanents> on the battlefield",
            "no <wordrun:SomePermanents> are on the battlefield"
        );
        condition(g, ConditionBuilder.Kind.OnBattlefield,
            "there is <An> <wordrun:SomePermanent> on the battlefield",
            "<An> <wordrun:SomePermanent> is on the battlefield"
        );
        condition(g, ConditionBuilder.Kind.AtLeastOnBattlefield, "there are <amount:Amount> or more <wordrun:SomePermanents> on the battlefield");
    }

    private static void players(final Grammar g) {
        condition(g, ConditionBuilder.Kind.YourLifeAtLeast, "you have <number:Number> or more life");
        condition(g, ConditionBuilder.Kind.YourLifeAtMost, "you have <number:Number> or less life");
        condition(g, MagicCondition.OPPONENT_TEN_OR_LESS_LIFE, "an opponent has 10 or less life");
        condition(g, MagicCondition.OPP_MORE_LIFE, "an opponent has more life than you");
        condition(g, MagicCondition.YOU_MORE_LIFE, "you have more life than an opponent");
        condition(g, ConditionBuilder.Kind.YouGainedLife, "you gained life this turn", "you gained <number:Number> or more life this turn");
        condition(g, ConditionBuilder.Kind.OpponentGainedLife,
            "an opponent gained life this turn", "an opponent gained <number:Number> or more life this turn"
        );
        condition(g, ConditionBuilder.Kind.OpponentLostLife,
            "an opponent lost life this turn", "an opponent lost <number:Number> or more life this turn"
        );
        condition(g, ConditionBuilder.Kind.DevotionAtLeast,
            "you have devotion to <color:Color>", "you have at least <number:Number> devotion to <color:Color>"
        );

        condition(g, MagicCondition.YOUR_TURN_CONDITION, "it's your turn");
        condition(g, MagicCondition.NOT_YOUR_TURN_CONDITION, "it's not your turn");
        condition(g, MagicCondition.NO_SPELLS_CAST_LAST_TURN, "no spells were cast last turn");
        condition(g, MagicCondition.TWO_OR_MORE_SPELLS_CAST_BY_PLAYER_LAST_TURN, "a player cast two or more spells last turn");
        condition(g, MagicCondition.CAST_ANOTHER_SPELL_THIS_TURN, "you've cast another spell this turn");
        condition(g, MagicCondition.CAST_A_NONCREATURE_SPELL_THIS_TURN, "you've cast a noncreature spell this turn");
        condition(g, MagicCondition.PERMANENT_YOU_CONTROLLED_LEFT_BATTLEFIELD, "a permanent you controlled left the battlefield this turn");
        condition(g, MagicCondition.CREATURE_DIED_THIS_TURN, "a creature died this turn");
        condition(g, MagicCondition.OPPONENT_WAS_DEALT_DAMAGE,
            "an opponent was dealt damage this turn", "an opponent has been dealt damage this turn"
        );
        condition(g, MagicCondition.YOU_ATTACKED_WITH_CREATURE, "you attacked with a creature this turn");
        condition(g, MagicCondition.BEEN_ATTACKED, "you've been attacked this step");
        condition(g, MagicCondition.DEFENDING_POISONED, "defending player is poisoned");
        condition(g, MagicCondition.YOU_ARE_MONARCH, "you're the monarch");
        condition(g, MagicCondition.HAS_THE_CITYS_BLESSING, "you have the city's blessing");
    }

    private static void timings(final Grammar g) {
        g.labelled("Timing", MagicCondition.YOUR_TURN_CONDITION, "during your turn");
        g.labelled("Timing", MagicCondition.YOUR_UPKEEP_CONDITION, "during your upkeep");
        g.labelled("Timing", MagicCondition.OPPONENTS_UPKEEP_CONDITION, "during an opponent's upkeep");
        g.labelled("Timing", MagicCondition.BEFORE_YOUR_ATTACK_CONDITION, "during your turn , before attackers are declared");
        g.labelled("Timing", MagicCondition.BEFORE_ATTACKERS, "before attackers are declared");
        g.labelled("Timing", MagicCondition.BEFORE_BLOCKERS, "before blockers are declared");
        g.labelled("Timing", MagicCondition.BEFORE_COMBAT_DAMAGE, "before the combat damage step");
        g.labelled("Timing", MagicCondition.BEFORE_END_OF_COMBAT, "before the end of combat step");
        g.labelled("Timing", MagicCondition.DURING_COMBAT, "during combat");
        g.labelled("Timing", MagicCondition.DURING_COMBAT_BEFORE_BLOCKERS, "during combat before blockers are declared");
        g.labelled("Timing", MagicCondition.DURING_COMBAT_AFTER_BLOCKERS, "during combat after blockers are declared");
        g.labelled("Timing", MagicCondition.DECLARE_ATTACKERS, "during the declare attackers step");
        g.labelled("Timing", MagicCondition.DURING_BLOCKERS, "during the declare blockers step");
        g.labelled("Timing", MagicCondition.END_OF_COMBAT_CONDITION, "during the end of combat step");
        g.labelled("Timing", MagicCondition.AFTER_COMBAT, "after combat");
        g.labelled("Timing", MagicCondition.SORCERY_CONDITION, "any time you could cast a sorcery");
        g.labelled("Timing", MagicCondition.ABILITY_ONCE_CONDITION, "once each turn");
        g.labelled("Limit", MagicCondition.ABILITY_TWICE_CONDITION, "no more than twice each turn");
        g.labelled("Limit", MagicCondition.ABILITY_THRICE_CONDITION, "no more than three times each turn");
    }
}
