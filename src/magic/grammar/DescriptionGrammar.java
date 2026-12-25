package magic.grammar;

import magic.model.target.MagicTargetFilterFactory;

/**
 * Grammar for what can be chosen or affected, in the singular and without "target",
 * see {@link TargetBuilder}. The words for it are those of the other sentences.
 */
final class DescriptionGrammar {

    static final String START = "Description";

    private DescriptionGrammar() {}

    static void addTo(final Grammar g) {
        g.labelled(START, TargetBuilder.Form.Any, "<described:Described>");
        g.labelled(START, TargetBuilder.Form.Any, "<An> <described:Described>");
        g.labelled(START, TargetBuilder.Form.Other, "another <described:Described>");
        g.labelled(START, TargetBuilder.Form.Other, "other <described:Described>");
        g.labelled("Described", TargetBuilder.Kind.Permanent, "<is:DescribedPermanent>");
        g.labelled("Described", TargetBuilder.Kind.Card, "<is:OneOfCards> <from:Location>");
        g.labelled("Described", TargetBuilder.Kind.Spell, "<is:DescribedItem>");
        g.labelled("Described", TargetBuilder.Kind.PermanentOrPlayer, "<is:PermanentCore> or player");
        g.labelled("Described", TargetBuilder.Kind.PermanentOrPlayer, "player or <is:PermanentCore>");
        // these have no parts, so there is nothing to build
        g.labelled(START, MagicTargetFilterFactory.PLAYER, "player");
        g.labelled(START, MagicTargetFilterFactory.PLAYER, "a player");
        g.labelled(START, MagicTargetFilterFactory.YOU, "you");
        g.labelled(START, MagicTargetFilterFactory.OPPONENT, "opponent");
        g.labelled(START, MagicTargetFilterFactory.OPPONENT, "an opponent");
        g.labelled(START, MagicTargetFilterFactory.OPPONENT, "other player");
        g.labelled(START, MagicTargetFilterFactory.OPPONENT, "your opponents");
        g.labelled(START, MagicTargetFilterFactory.DEFENDING_PLAYER, "defending player");
        g.labelled(START, MagicTargetFilterFactory.PLAYER_LOST_LIFE, "player who lost life this turn");
        g.labelled(START, MagicTargetFilterFactory.PLAYER_CONTROLS_CREATURE, "player that controls a creature");
        g.labelled("Described", MagicTargetFilterFactory.SPELL_OR_PERMANENT, "spell or permanent");
        g.labelled("Described", MagicTargetFilterFactory.SPELL_OR_ABILITY, "spell or ability");
        g.labelled("Described", MagicTargetFilterFactory.SPELL_OR_ABILITY, "spell , activated ability , or triggered ability");
        g.labelled("Described", MagicTargetFilterFactory.SPELL_OR_ABILITY_YOU_CONTROL, "spell or ability you control");
        g.labelled("Described", MagicTargetFilterFactory.SPELL_OR_ABILITY_OPPONENT_CONTROL, "spell or ability an opponent controls");
        g.labelled("Described", MagicTargetFilterFactory.ACTIVATED_ABILITY, "activated ability");
        g.labelled("Described", MagicTargetFilterFactory.ACTIVATED_OR_TRIGGERED_ABILITY, "activated or triggered ability");
        g.labelled("Described", MagicTargetFilterFactory.ACTIVATED_OR_TRIGGERED_ABILITY_OPP_CONTROL,
            "activated or triggered ability you don't control"
        );
        permanents(g);
        cards(g);
        spells(g);
        // the text is in lower case, so only the words themselves tell a name apart from the rest
        final String notInName = "you|your|from|in|or|a|an|with|to|defending|card";
        g.rule("LowerName", "<FirstOfName>", "<LowerName> <RestOfName>");
        g.terminal("FirstOfName", Terminal.cased(s -> s.matches("[a-z].*") && !s.matches("of|the|" + notInName), "biovisionary", "kookus"));
        g.terminal("RestOfName", Terminal.cased(s -> s.matches("[a-z].*") && !s.matches(notInName), "of", "the", "beast"));
    }

    private static void permanents(final Grammar g) {
        g.rule("DescribedPermanent",
            "<is:Targeted>",
            // without a noun
            "<is:NotNoun>",
            "<is:SourceItself>",
            "<is:SourceItself> <who:Control>",
            "<is:PermanentCores> <has:DescribedQualifier>",
            "<is:PermanentCores> <has:DescribedQualifier> <who:AnyControl>",
            "<is:PermanentCores> <who:Control> <has:DescribedQualifier>",
            "<is:PermanentCores> <who:Control> <has:TargetQualifier>",
            "<is:PermanentCores> <has:TargetQualifier> <who:AnyControl>",
            "<is:PermanentCores> <has:PermanentQualifier> <who:DefendingControl>",
            "<size:SizeWord> <is:PermanentCore> <who:Control>",
            "<state:Tapping> <is:OneOfTypes>",
            "<state:Tapping> <is:OneOfTypes> <who:Control>",
            "<is:BarePermanent> <who:ToSacrifice>",
            "<is:WithComma> <who:AnyControl>",
            "<is:WithComma> <has:DescribedName>",
            "<is:OneWithComma>",
            "<is:OneWithComma> <who:AnyControl>"
        );
        g.rule("AnyControl", "<who:Control>", "<who:DefendingControl>");
        g.labelled("OneWithComma", Quality.EITHER, "<is:PermanentCore> or <or:WithComma>");
        g.labelled("OneWithComma", Quality.EITHER, "<is:WithComma> or <or:PermanentCore>");
        g.labelled("OneWithComma", Quality.EITHER, "<is:WithComma> or <or:WithComma>");
        g.labelled("DescribedPermanent", Quality.EITHER, "<is:PermanentOrNamed> or <An> <or:PermanentOrNamed>");
        g.rule("PermanentOrNamed", "<is:BarePermanent>", "<is:PermanentCores> <has:DescribedName>");
        g.labelled("DescribedName", Quality.NAMED, "named <name:LowerName>");
        g.labelled("ToSacrifice", Quality.YOU_CONTROL, "to sacrifice");
        g.terminal("Tapping", CommonRules.words("tapped", "untapped"));
        g.labelled("SourceItself", Quality.SOURCE, "sn");
        g.labelled("SourceItself", Quality.SOURCE, "it");
        g.labelled("SourceItself", Quality.SOURCE, "this creature");
        g.labelled("SourceItself", Quality.SOURCE, "this permanent");
        g.labelled("DescribedQualifier", Quality.BLOCKED_BY_SOURCE, "blocked by sn");
        g.labelled("DescribedQualifier", Quality.BLOCKED_BY_SOURCE, "blocked by it");
        g.labelled("DescribedQualifier", Quality.BLOCKING_OR_BLOCKED_BY_SOURCE, "blocking or blocked by it");
        g.labelled("DescribedQualifier", Quality.MORE_POWER, "with power greater than sn's power");
        g.labelled("DescribedQualifier", Quality.SHARES_COLOR, "that share a color with it");
        g.labelled("DescribedQualifier", Quality.EQUIPPED, "that is equipped");
        g.labelled("DescribedQualifier", Quality.ANOTHER_AURA, "with another aura attached to it");
        g.rule("DescribedQualifier", "<is:DescribedName>", "that's <An> <is:SubType>");
        g.labelled("DescribedQualifier", Quality.NOT_NAMED, "not named <name:LowerName>");
        g.labelled("DescribedQualifier", Quality.EITHER, "that's <An> <is:SubType> or <An> <or:SubType>");
        g.labelled("DescribedQualifier", Quality.EITHER, "that's <An> <is:SubType> , <An> <or:SubType> , or <An> <or2:SubType>");
    }

    private static void cards(final Grammar g) {
        g.rule("OneOfCards", "<is:CardWithQualifier>");
        g.labelled("OneOfCards", Quality.EITHER, "<is:CardWithQualifier> or <An> <or:CardWithQualifier>");
        g.rule("CardWithQualifier", "<is:CardCore>", "<is:CardCore> <has:QualifierOfCard>");
        g.rule("CardCore", "<head:CardHead>", "<adjectives:AdjectivesOfCard> <head:CardHead>");
        g.rule("CardHead", "card", "<is:PermanentWord> card");
        g.terminal("PermanentWord", CommonRules.words("permanent"));
        g.rule("AdjectivesOfCard", "<is:AdjectiveOfCard>", "<others:AdjectivesOfCard> <is:AdjectiveOfCard>");
        g.rule("AdjectiveOfCard", "<is:SpellAdjective>", "<is:CardStatus>", "<is:NonAdjective> , <and:NonAdjective>");
        g.terminal("CardStatus", CommonRules.words("basic", "nonbasic", "nonlegendary", "nonsnow"));
        g.labelled("QualifierOfCard", Quality.MANA_COST, "with converted mana cost <number:Number>");
        g.labelled("QualifierOfCard", Quality.MANA_COST, "with converted mana cost <number:Number> <bound:Bound>");
        g.labelled("QualifierOfCard", Quality.POWER, "with power <number:Number> <bound:Bound>");
        g.labelled("QualifierOfCard", Quality.WITH, "with <keyword:Keyword>");
        g.labelled("QualifierOfCard", Quality.WITH,
            "with <keyword:Keyword> , <keyword2:Keyword> , <keyword3:Keyword> , or <keyword4:Keyword>"
        );
        g.labelled("QualifierOfCard", Quality.SCAVENGE, "with scavenge");
        g.labelled("QualifierOfCard", Quality.BASIC_LAND_TYPE, "with a basic land type");
        g.labelled("QualifierOfCard", Quality.NAMED, "named <name:LowerName>");
        g.labelled("Location", TargetBuilder.Location.YourGraveyard, "from your graveyard");
        g.labelled("Location", TargetBuilder.Location.OpponentsGraveyard, "from an opponent's graveyard");
        g.labelled("Location", TargetBuilder.Location.OpponentsGraveyard, "in an opponent's graveyard");
        g.labelled("Location", TargetBuilder.Location.AnyGraveyard, "from a graveyard");
        g.labelled("Location", TargetBuilder.Location.YourHand, "from your hand");
        g.labelled("Location", TargetBuilder.Location.YourLibrary, "from your library");
    }

    private static void spells(final Grammar g) {
        g.rule("DescribedItem",
            "<is:SpellCore>",
            "<is:CardStatus> <and:SpellCore>",
            "<is:SpellCore> <who:Control>",
            "<is:SpellCore> <has:QualifierOfSpell>",
            "<is:SpellCore> <who:Control> <has:QualifierOfSpell>"
        );
        g.rule("QualifierOfSpell", "<is:SpellQualifier>");
        g.labelled("QualifierOfSpell", Quality.MANA_COST, "with converted mana cost <number:Number>");
        g.labelled("QualifierOfSpell", Quality.X_IN_COST, "with {x} in its mana cost");
        g.labelled("QualifierOfSpell", Quality.TARGETS_YOU, "that targets you");
        g.labelled("QualifierOfSpell", Quality.TARGETS_PLAYER, "that targets a player");
        g.labelled("QualifierOfSpell", Quality.TARGETS_PERMANENT, "that targets <An> <target:BarePermanent>");
        g.labelled("QualifierOfSpell", Quality.TARGETS_PERMANENT, "that targets <An> <target:ControlledPermanent>");
        g.labelled("QualifierOfSpell", Quality.EITHER, "that targets <is:TargetsYou> or <An> <or:TargetsPermanent>");
        g.labelled("TargetsYou", Quality.TARGETS_YOU, "you");
        g.labelled("TargetsPermanent", Quality.TARGETS_PERMANENT, "<target:ControlledPermanent>");
        g.rule("ControlledPermanent", "<is:PermanentCores> <who:Control>");
    }
}
