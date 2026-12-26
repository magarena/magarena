package magic.grammar;

import magic.model.target.MagicTargetFilterFactory;

/**
 * Grammar for what can be chosen or affected, without "target", see {@link TargetBuilder}.
 * The words for it are those of the other sentences.
 * <p>
 * One of them and several are described by rules of their own, as words such as "Merfolk" can be either.
 */
final class DescriptionGrammar {

    static final String START = "Description";
    static final String SEVERAL = "SeveralDescription";

    private DescriptionGrammar() {}

    static void addTo(final Grammar g) {
        g.labelled(START, TargetBuilder.Form.Any, "<described:Described>");
        g.labelled(START, TargetBuilder.Form.Any, "<An> <described:Described>");
        g.labelled(START, TargetBuilder.Form.Other, "another <described:Described>");
        g.labelled(START, TargetBuilder.Form.Other, "other <described:Described>");
        g.labelled(START, TargetBuilder.Form.OtherThan, "<is:DescribedPermanent> other than <except:Excepted>");
        g.labelled(SEVERAL, TargetBuilder.Form.OtherThan, "<is:DescribedPermanents> other than <except:Excepted>");
        g.labelled("Described", TargetBuilder.Kind.Permanent, "<is:DescribedPermanent>");
        g.labelled("Described", TargetBuilder.Kind.Card, "<is:DescribedCard> <from:Location>");
        g.labelled("Described", TargetBuilder.Kind.Spell, "<is:DescribedSpell>");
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
        g.labelled("Described", TargetBuilder.Kind.SpellOrAbility, "<is:SpellOrAbility>");
        each(g);
        several(g);
        permanents(g);
        cards(g);
        spells(g, "", "spell", "SpellAdjectives");
        spells(g, "Several", "spells", "AdjectivesOfCards");
        spellsAndAbilities(g);
    }

    private static void each(final Grammar g) {
        g.labelled(START, TargetBuilder.Form.Any, "each <described:Described>");
        g.labelled(START, TargetBuilder.Form.Other, "each other <described:Described>");
        g.labelled(START, TargetBuilder.Form.Any, "each <described:PermanentAndEachPlayer>");
        g.labelled("PermanentAndEachPlayer", TargetBuilder.Kind.PermanentOrPlayer, "<is:PermanentCore> and each player");
        g.labelled(START, MagicTargetFilterFactory.PLAYER, "each player");
        g.labelled(START, MagicTargetFilterFactory.OPPONENT, "each opponent");
        g.labelled(START, MagicTargetFilterFactory.OPPONENT, "each other player");
    }

    private static void several(final Grammar g) {
        for (final String all : new String[]{"", "all "}) {
            g.labelled(SEVERAL, TargetBuilder.Form.Any, all + "<described:DescribedSeveral>");
            g.labelled(SEVERAL, TargetBuilder.Form.Other, all + "other <described:DescribedSeveral>");
        }
        g.labelled(SEVERAL, MagicTargetFilterFactory.PLAYER, "players");
        g.labelled("DescribedSeveral", TargetBuilder.Kind.Permanent, "<is:DescribedPermanents>");
        g.labelled("DescribedSeveral", TargetBuilder.Kind.Card, "<is:Cards> <from:Location>");
        g.labelled("DescribedSeveral", TargetBuilder.Kind.Spell, "<is:SeveralDescribedSpell>");

        g.rule("DescribedPermanents",
            "<is:SomeOfGroup>",
            "<is:SomeOfGroup> on the battlefield",
            "<is:GroupNouns> <who:DefendingControl>",
            "<is:GroupNouns> <has:GroupQualifier> <who:DefendingControl>",
            "<is:EitherPermanents> <has:QualifierOfSeveral>",
            "<is:EitherPermanents> <who:Control> <has:SharedColor>",
            "<size:SizeWord> <is:PermanentCores>",
            "<size:SizeWord> <is:PermanentCores> <who:Control>"
        );
        g.labelled("DescribedPermanents", Quality.EITHER, "<is:PermanentCores> and/or <or:PermanentCores>");
        g.labelled("QualifierOfSeveral", Quality.BLOCKING_SOURCE, "blocking sn");
        g.labelled("QualifierOfSeveral", Quality.BLOCKING_SOURCE, "blocking it");
        g.labelled("QualifierOfSeveral", Quality.BLOCKED_BY_SOURCE, "blocked by sn");
        g.labelled("QualifierOfSeveral", Quality.YOU_OWN, "you own");
        g.labelled("SharedColor", Quality.SHARES_COLOR, "that each share a color with it");
    }

    private static void permanents(final Grammar g) {
        g.rule("DescribedPermanent",
            "<is:Targeted>",
            // without a noun
            "<is:NotNoun>",
            "<is:SourceItself>",
            "<is:SourceItself> <who:Control>",
            "<is:EitherPermanent> <has:DescribedQualifier>",
            "<is:EitherPermanent> <has:DescribedQualifier> <who:AnyControl>",
            "<is:EitherPermanent> <who:Control> <has:DescribedQualifier>",
            "<is:EitherPermanent> <who:Control> <has:TargetQualifier>",
            "<is:EitherPermanent> <has:TargetQualifier> <who:AnyControl>",
            "<is:EitherPermanent> <has:PermanentQualifier> <who:DefendingControl>",
            "<size:SizeWord> <is:PermanentCore> <who:Control>",
            "<state:Tapping> <is:OneOfTypes>",
            "<state:Tapping> <is:OneOfTypes> <who:Control>",
            "<is:BarePermanent> <who:ToSacrifice>",
            "<is:BarePermanent> on the battlefield",
            "<is:EitherPermanent> on the battlefield <has:OnlyName>",
            "<is:OneOfEach>",
            "<is:OneOfEach> <who:Control>",
            "<is:OneWithComma>",
            "<is:NounsWithComma> <has:AnyQualifier>",
            "<is:NounsWithComma> <who:DefendingControl>",
            "<is:NounsWithComma> <has:AnyQualifier> <who:DefendingControl>"
        );
        CommonRules.controlled(g, "DescribedPermanent", "NounsWithComma", "AnyQualifier");
        g.labelled("OnlyName", Quality.NAMED, "named <name:Name>");
        // what is counted by "for each creature and land you control"
        g.labelled("OneOfEach", Quality.EITHER, "<is:PermanentCore> and <or:PermanentCore>");
        g.rule("OneOfEach", "<is:ListOfCores>");
        g.rule("AnyQualifier", "<is:PermanentQualifier>", "<is:TargetQualifier>", "<is:DescribedQualifier>");
        g.rule("NounsWithComma", "<is:WithComma>", "<is:OneWithComma>");
        g.rule("AnyControl", "<who:Control>", "<who:DefendingControl>");
        g.labelled("OneWithComma", Quality.EITHER, "<is:PermanentCore> or <or:WithComma>");
        g.labelled("OneWithComma", Quality.EITHER, "<is:WithComma> or <or:PermanentCore>");
        g.labelled("OneWithComma", Quality.EITHER, "<is:WithComma> or <or:WithComma>");
        g.labelled("DescribedPermanent", Quality.EITHER, "<is:BarePermanent> or <An> <or:BarePermanent>");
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
        g.rule("DescribedQualifier", "that's <An> <is:SubType>");
        g.labelled("DescribedQualifier", Quality.NOT_NAMED, "not named <name:Name>");
        g.labelled("DescribedQualifier", Quality.EITHER, "that's <An> <is:SubType> or <An> <or:SubType>");
        g.rule("DescribedQualifier", "that's <is:OneOfSubTypes>");
        g.rule("ASubType", "<An> <is:SubType>");
        CommonRules.list(g, "OneOfSubTypes", "ASubType", "or");
    }

    private static void cards(final Grammar g) {
        g.rule("OneOfCards", "<is:Card>");
        g.labelled("OneOfCards", Quality.EITHER, "<is:Card> or <An> <or:Card>");
        g.rule("DescribedCard", "<is:OneOfCards>", "<types:BothSpellTypes> <head:CardWord>");
        g.labelled("BothSpellTypes", Quality.EITHER, "<is:SpellType> and <or:SpellType>");
        for (final String from : new String[]{"from ", "in "}) {
            g.labelled("Location", TargetBuilder.Location.YourGraveyard, from + "your graveyard");
            g.labelled("Location", TargetBuilder.Location.OpponentsGraveyard, from + "an opponent's graveyard");
            g.labelled("Location", TargetBuilder.Location.OpponentsGraveyard, from + "your opponents' graveyards");
            g.labelled("Location", TargetBuilder.Location.AnyGraveyard, from + "a graveyard");
            g.labelled("Location", TargetBuilder.Location.AnyGraveyard, from + "all graveyards");
            g.labelled("Location", TargetBuilder.Location.YourHand, from + "your hand");
        }
        g.labelled("Location", TargetBuilder.Location.YourLibrary, "from your library");
    }

    /** Adds the rules for one spell, or for several, which have a prefix as other sentences describe those as cards. */
    private static void spells(final Grammar g, final String prefix, final String word, final String adjectives) {
        final String core = "<is:" + prefix + "SpellCore>";
        g.rule(prefix + "DescribedSpell", "<is:" + prefix + "Spell>", "<is:" + prefix + "ControlledSpell>", "<is:" + prefix + "SpellOnYourTurn>");
        g.rule(prefix + "Spell", core, core + " <has:QualifierOfSpell>");
        // not after every qualifier, as "spell that targets a creature you control" is about the creature
        g.rule(prefix + "ControlledSpell",
            core + " <who:Control>",
            core + " <who:Control> <has:QualifierOfSpell>",
            core + " <has:CardOrSpellQualifier> <who:Control>"
        );
        g.rule(prefix + "SpellOnYourTurn", core + " <when:YourTurn>");
        final String head = "<head:" + prefix + "SpellWord>";
        g.rule(prefix + "SpellCore", head, "<adjectives:" + adjectives + "> " + head);
        g.terminal(prefix + "SpellWord", CommonRules.words(word));
    }

    private static void spellsAndAbilities(final Grammar g) {
        g.labelled("YourTurn", Quality.YOUR_TURN, "during your turn");
        g.rule("QualifierOfSpell", "<is:CardOrSpellQualifier>");
        g.labelled("QualifierOfSpell", Quality.X_IN_COST, "with {x} in its mana cost");
        g.labelled("QualifierOfSpell", Quality.TARGETS_YOU, "that targets you");
        g.labelled("QualifierOfSpell", Quality.TARGETS_PLAYER, "that targets a player");
        g.labelled("QualifierOfSpell", Quality.TARGETS_PERMANENT, "that targets <An> <target:BarePermanent>");
        g.labelled("QualifierOfSpell", Quality.TARGETS_PERMANENT, "that targets <An> <target:ControlledPermanent>");
        g.labelled("QualifierOfSpell", Quality.EITHER, "that targets <is:TargetsYou> or <An> <or:TargetsPermanent>");
        g.labelled("TargetsYou", Quality.TARGETS_YOU, "you");
        g.labelled("TargetsPermanent", Quality.TARGETS_PERMANENT, "<target:ControlledPermanent>");

        g.labelled("SpellOrAbility", MagicTargetFilterFactory.SPELL_OR_ABILITY, "spell or ability");
        g.labelled("SpellOrAbility", MagicTargetFilterFactory.SPELL_OR_ABILITY, "spell , activated ability , or triggered ability");
        g.labelled("SpellOrAbility", MagicTargetFilterFactory.SPELL_OR_ABILITY_YOU_CONTROL, "spell or ability you control");
        g.labelled("SpellOrAbility", MagicTargetFilterFactory.ACTIVATED_ABILITY, "activated ability");
        g.labelled("SpellOrAbility", MagicTargetFilterFactory.ACTIVATED_OR_TRIGGERED_ABILITY, "activated or triggered ability");
        for (final String control : new String[]{"an opponent controls", "your opponents control", "you don't control"}) {
            g.labelled("SpellOrAbility", MagicTargetFilterFactory.SPELL_OR_ABILITY_OPPONENT_CONTROL, "spell or ability " + control);
            g.labelled("SpellOrAbility", MagicTargetFilterFactory.ACTIVATED_OR_TRIGGERED_ABILITY_OPP_CONTROL,
                "activated or triggered ability " + control
            );
        }
    }
}
