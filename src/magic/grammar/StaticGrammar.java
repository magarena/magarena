package magic.grammar;

import java.util.EnumSet;
import java.util.Locale;

import magic.model.MagicAbility;
import magic.model.mstatic.MaxHandSizeStatic;

/**
 * Grammar for static abilities, which are statements about how something is.
 * <p>
 * Most consist of a clause, "[who] [is different in some way]", that may only be true
 * "as long as", "unless" or "if" there is some condition, or counts "for each" of something.
 * Every kind of clause can have every modifier in the grammar, {@link StaticBuilder}
 * decides what it means and which of them the game has.
 * <p>
 * An ability in quotes is a sentence of its own that is parsed separately.
 */
final class StaticGrammar {

    private StaticGrammar() {}

    /** Adds "Static". Needs {@link KeywordGrammar}, {@link StatementGrammar} and {@link AmountGrammar}. */
    static void addTo(final Grammar g) {
        g.rule("Static", "<sentence:Sentence>", "<sentence:Sentence> .", "<statement:Statement>", "<statement:Statement> .", "<statement:WithTrigger>");
        g.labelled("Sentence", StaticBuilder.Modifier.Always, "<clause:Clause>");
        g.labelled("Sentence", StaticBuilder.Modifier.AsLongAs, "<clause:Clause> as long as <condition:Conditions>");
        g.labelled("Sentence", StaticBuilder.Modifier.AsLongAs, "as long as <condition:Conditions> , <clause:Clause>");
        g.labelled("Sentence", StaticBuilder.Modifier.Unless, "<clause:Clause> unless <condition:Conditions>");
        g.labelled("Sentence", StaticBuilder.Modifier.If, "<clause:Clause> if <condition:Conditions>");
        g.labelled("Sentence", StaticBuilder.Modifier.If, "if <condition:Conditions> , <clause:Clause>");
        g.labelled("Sentence", StaticBuilder.Modifier.ForEach, "<clause:Clause> for each <amount:Counted>");
        g.labelled("Sentence", StaticBuilder.Modifier.WhereX, "<clause:Clause> , where x is <amount:Amounts>");
        g.labelled("Sentence", StaticBuilder.Modifier.Paired, "as long as <SN> is paired with another creature , <Pair> <effect:Change>");
        g.rule("Pair", "both creatures", "each of those creatures");

        affected(g);
        changes(g);
        entering(g);
        costs(g);
        characteristics(g);
        damage(g);
        handSize(g);
        others(g);
    }

    private static void entering(final Grammar g) {
        g.rule("Itself", "<SN>", "it");
        for (final String enters : new String[]{"<affected:Itself> enters", "<affected:Group> <Enter>"}) {
            g.labelled("Clause", StaticBuilder.Clause.EntersTapped, enters + " the battlefield tapped");
            for (final String with : CommonRules.counters(enters + " the battlefield with", "AmountOrX", CommonRules.COUNTER, "on it")) {
                g.labelled("Clause", StaticBuilder.Clause.EntersWithCounters, with);
            }
        }
        // the same as without "additional", as counters from other abilities are not replaced
        for (final String counter : new String[]{CommonRules.COUNTER, "additional " + CommonRules.COUNTER}) {
            for (final String with : CommonRules.counters("<affected:Itself> enters the battlefield with", "Amount", counter, "on it")) {
                if (!counter.equals(CommonRules.COUNTER)) {
                    g.labelled("Clause", StaticBuilder.Clause.EntersWithCounters, with);
                }
                g.labelled("Clause", StaticBuilder.Clause.EntersWithCounters, with + " and with <abilities:GainedAbilities>");
            }
        }
        g.rule("AmountOrX", "<Amount>", "x");
    }

    private static void costs(final Grammar g) {
        g.terminal("CostOrCosts", CommonRules.words("cost", "costs"));
        g.labelled("Clause", StaticBuilder.Clause.CostsLess, "<spells:SpellsWithCost> <CostOrCosts> <manacost:Mana> less to cast");
        g.labelled("Clause", StaticBuilder.Clause.CostsMore, "<spells:SpellsWithCost> <CostOrCosts> <manacost:Mana> more to cast");
        g.labelled("SpellsWithCost", StaticBuilder.Caster.Self, "<SN>");
        g.labelled("SpellsWithCost", StaticBuilder.Caster.You, "<wordrun:Spells> you cast");
        g.labelled("SpellsWithCost", StaticBuilder.Caster.You, "<wordrun:SpellsCore> you cast <has:QualifierOfCard>");
        g.labelled("SpellsWithCost", StaticBuilder.Caster.Anyone, "<wordrun:Spells>");
        // these are still cards, so they are described like them
        g.rule("Spells", "<SpellsCore>", "<SpellsCore> <QualifierOfCard>");
        g.rule("SpellsCore", "spells", "<AdjectivesOfCards> spells");

        g.labelled("Clause", StaticBuilder.Clause.HasAlternativeCost, "you may <costs:OneOrTwoCosts> rather than pay <SNs> mana cost");
        g.rule("OneOrTwoCosts", "<last:Cost>", "<costs:OneCost> and <last:Cost>");
        g.rule("OneCost", "<last:Cost>");
    }

    private static void characteristics(final Grammar g) {
        g.labelled("Clause", StaticBuilder.Clause.HasCharacteristic, "<characteristic:OwnPT> equal to <any:Amounts>");
        g.labelled("Clause", StaticBuilder.Clause.HasCharacteristic,
            "<characteristic:OwnPT> equal to <number:Number> plus <any:Amounts>"
        );
        g.labelled("OwnPT", MagicAbility.CDAPT, "<SNs> power and toughness are each");
        g.labelled("OwnPT", MagicAbility.CDAPower, "<SNs> power is");
        g.labelled("OwnPT", MagicAbility.CDAToughness, "<SNs> toughness is");
    }

    private static void damage(final Grammar g) {
        g.labelled("Clause", StaticBuilder.Clause.PreventsDamage,
            "prevent all <damage:Damage> that would be dealt to <wordrun:Protected>"
        );
        g.labelled("Damage", MagicAbility.PreventDamageDealtTo, "damage");
        g.labelled("Damage", MagicAbility.PreventCombatDamageDealtTo, "combat damage");
        g.labelled("Damage", MagicAbility.PreventNonCombatDamageDealtTo, "noncombat damage");
        g.rule("Protected", "you", "<SN>", "<Attached>", "<Group>");
    }

    private static void handSize(final Grammar g) {
        g.labelled("Clause", StaticBuilder.Clause.MaxHandSize, "<who:WithoutMaximum> no maximum hand size");
        g.labelled("WithoutMaximum", MaxHandSizeStatic.Who.You, "you have");
        g.labelled("WithoutMaximum", MaxHandSizeStatic.Who.Everyone, "players have");

        g.labelled("Clause", StaticBuilder.Clause.MaxHandSize, "<who:WithMaximum> maximum hand size is <maximum:Maximum>");
        g.labelled("WithMaximum", MaxHandSizeStatic.Who.You, "your");
        g.labelled("WithMaximum", MaxHandSizeStatic.Who.Opponents, "each opponent's");
        g.labelled("WithMaximum", MaxHandSizeStatic.Who.ChosenPlayer, "the chosen player's");
        g.labelled("Maximum", MaxHandSizeStatic.Change.Set, "<amount:Count>");
        g.labelled("Maximum", MaxHandSizeStatic.Change.Set, "equal to <amount:Amounts>");
        g.labelled("Maximum", MaxHandSizeStatic.Change.Reduce, "reduced by <amount:Count>");
        g.labelled("Maximum", MaxHandSizeStatic.Change.Increase, "increased by <amount:Count>");
    }

    private static void others(final Grammar g) {
        g.labelled("Clause", StaticBuilder.Clause.CantBlockSelf, "<wordrun:SomeOfGroup> can't block it");
        g.labelled("Clause", StaticBuilder.Clause.ControlsEnchanted, "you control enchanted <any:EnchantedNoun>");
        g.rule("EnchantedNoun", "<PermanentNoun>", "<PermanentType> <PermanentNoun>", "<SubType>");
    }

    private static void affected(final Grammar g) {
        g.rule("Affected", "<SN>", "it", "<Attached>", "<Group>");

        g.rule("Group", "<SeveralInGroup>", "<EachInGroup>");
        g.rule("SeveralInGroup", "<SomeOfGroup>", "all <SomeOfGroup>", "other <SomeOfGroup>", "<SomeOfGroup> other than <Excepted>");
        g.rule("EachInGroup", "each <EachOfGroup>", "each other <EachOfGroup>");
        // like several permanents, but there can be more kinds of them
        CommonRules.bare(g, "SomeOfGroup", "GroupNouns", "GroupQualifier");
        CommonRules.controlled(g, "SomeOfGroup", "GroupNouns", "GroupQualifier");
        g.rule("SomeOfGroup", "<is:GroupNouns> <who:PlayedByOpponents>");
        g.labelled("PlayedByOpponents", Quality.OPPONENT_CONTROLS, "played by your opponents");
        CommonRules.list(g, "ListOfPermanents", "PermanentCores", "and");
        g.rule("GroupNouns", "<is:EitherPermanents>", "<is:ListOfPermanents>");
        g.labelled("GroupNouns", Quality.EITHER, "<is:PermanentCores> and <or:PermanentCores>");
        g.rule("GroupQualifier", "<is:PermanentQualifiers>");
        g.labelled("GroupQualifier", Quality.POWER_OR_TOUGHNESS, "with power or toughness <number:Number> <bound:Bound>");
        g.labelled("GroupQualifier", Quality.LESS_POWER, "with power less than <SNs> power");
        g.labelled("GroupQualifier", Quality.MORE_POWER, "with power greater than <SNs> power");
        g.labelled("GroupQualifier", Quality.BLOCKING_OR_BLOCKED_BY_SOURCE, "blocking or blocked by <SN>");
        g.rule("EachOfGroup", "<Permanent>", "<EitherPermanent> <ThatIs>", "<EitherPermanent> <Control> <ThatIs>");
        g.rule("ThatIs",
            "that's <An> <SubType>",
            "that's <An> <SubType> or <An> <SubType>",
            "that's <OneOfSubTypes>"
        );
    }

    private static void changes(final Grammar g) {
        g.labelled("Clause", StaticBuilder.Clause.Changes, "<affected:Affected> <effect:Change>");
        g.terminal("Have", CommonRules.words("have", "has"));
        g.terminal("Quoted", Terminal.quoted("\"When SN dies, draw a card.\"", "\"{T}: Draw a card.\""));

        g.rule("Change",
            "<Get> <pt:PT>",
            "<Get> <x:XPT>",
            "<Get> <pt:PT> <Separator> <abilities:Abilities>",
            "<abilities:Abilities>"
        );
        g.labelled("Clause", StaticBuilder.Clause.Is, "<is:Is>");
        is(g, "<wordrun:Attached>", "is", "has", "<An> <all:NewKind>", "<An> <pt:BasePT> <all:NewKind>");
        is(g, "<wordrun:EachInGroup>", "is", "has", "<An> <all:NewKind>", "<An> <pt:BasePT> <all:NewKind>");
        is(g, "<wordrun:SeveralInGroup>", "are", "have", "<all:OtherKinds>", "<pt:BasePT> <all:NewKinds>");
        g.rule("IsColor", "is <NewColors>");
        g.rule("AreColor", "are <NewColors>");
        g.rule("EveryBasicLand", "every basic land type");
        // these replace the other types of a land
        for (final String land : new String[]{"plains", "island", "swamp", "mountain", "forest"}) {
            g.rule("BasicLand", land);
            g.rule("BasicLands", land.equals("plains") ? land : land + "s");
        }
        // and these also replace its other card types
        g.rule("OnlyBasicLand", "<BasicLand> land", "<NewColors> <BasicLand> land");
        CommonRules.list(g, "ListOfBasicLands", "BasicLand", "and");
        for (final String one : new String[]{"<wordrun:Attached>", "<wordrun:EachInGroup>"}) {
            g.rule("Is", one + " is <An> <all:BasicLand>", one + " is <An> <all:ListOfBasicLands>", one + " is <An> <all:OnlyBasicLand>");
        }
        g.rule("Is", "<wordrun:SeveralInGroup> are <all:BasicLands>");
        loses(g);
        // like NewKind, these already have a type
        g.rule("OtherSubTypes", "<SubTypes>", "<NewSubTypes> <SubTypes>");
        g.rule("OtherKinds", "<NewKinds>", "<OtherSubTypes>", "<NewColors> <OtherSubTypes>");
        g.rule("Separator", "and", ",", ", and");
        g.labelled("Abilities", StaticBuilder.HAVE, "<Have> <last:GivenAbility>");
        g.rule("Abilities",
            "<last:Limitation>",
            "<last:CombatLimitation>",
            "<abilities:Abilities> <Separator> <last:GivenAbility>",
            "<abilities:Abilities> <Separator> <Have> <last:GivenAbility>"
        );

        g.rule("GivenAbility",
            "<keyword:Listed>",
            "<keyword:WithMana>",
            "<limitation:Limitation>",
            "<limitation:CombatLimitation>",
            "<quoted:Quoted>",
            // these are two abilities
            "<keyword:ProtectionFromColor> and <keyword2:FromColor>"
        );
        for (final MagicAbility ability : EnumSet.range(MagicAbility.ProtectionFromBlack, MagicAbility.ProtectionFromWhite)) {
            final String color = ability.name().replace("ProtectionFrom", "");
            g.labelled("ProtectionFromColor", ability, "protection from " + color.toLowerCase(Locale.ENGLISH));
            g.labelled("FromColor", ability, "from " + color.toLowerCase(Locale.ENGLISH));
        }

        // abilities that are granted by an effect or emblem
        g.rule("GainedAbilities", "<last:GivenAbility>", "<abilities:GainedAbilities> <Separator> <last:GivenAbility>");
        limitations(g);
    }

    /** What permanents are, for one or several of them. The captures are the arguments of {@link MagicAbility#LordIs}. */
    private static void is(final Grammar g, final String affected, final String be, final String have, final String kind, final String kindWithPT) {
        final String having = " and " + have + " <also:GainedAbilities>";
        final String color = be.equals("is") ? "IsColor" : "AreColor";
        // any is an ability by itself
        for (final String start : new String[]{affected + " ", affected + " <any:Change> <Separator> ", affected + " <any:" + color + "> <Separator> "}) {
            g.rule("Is", start + be + " <all:NewColors>");
            for (final String is : new String[]{kind, kind + " with " + CommonRules.BASE_PT, "<all:EveryBasicLand>"}) {
                g.rule("Is", start + be + " " + is + " <additionTo:InAddition>");
                g.rule("Is", start + be + " " + is + " <additionTo:InAddition>" + having);
            }
        }
        for (final String abilities : new String[]{"", " with <ability:GainedAbilities>"}) {
            for (final String still : new String[]{" <additionTo:ThatIsStill>", " . <additionTo:ItIsStill>", " . <additionTo:TheyAreStill>"}) {
                g.rule("Is", affected + " " + be + " " + kindWithPT + abilities + still);
            }
        }
        for (final String abilities : new String[]{"", " and " + have + " <ability:GainedAbilities>"}) {
            g.rule("Is", affected + " " + have + " " + CommonRules.BASE_PT + abilities);
        }
    }

    /** What permanents are instead of something else, or without their abilities. */
    private static void loses(final Grammar g) {
        g.rule("OnlyCreatureTypes", "<CreatureType>", "<OnlyCreatureTypes> <CreatureType>");
        g.rule("NewCreatureTypes", "<OnlyCreatureTypes>", "<NewColors> <OnlyCreatureTypes>");
        g.rule("OnlyArtifactCreature", "<OnlyCreatureTypes> artifact creature");
        g.rule("LosesAbilities", "and loses all abilities");
        g.rule("LosesTypes", ", card types , and creature types");
        final String withPT = " with " + CommonRules.BASE_PT + " ";
        for (final String one : new String[]{"<wordrun:Attached>", "<wordrun:EachInGroup>"}) {
            g.rule("Is",
                one + " is <An> <all:NewCreatureTypes>" + withPT + "<lose2:LosesAbilities>",
                one + " is <An> <all:OnlyArtifactCreature>" + withPT +
                    "and has <ability:GainedAbilities> , and it loses all other abilities <loseTypes:LosesTypes>",
                one + " <lose:LoseAll> and has " + CommonRules.BASE_PT
            );
        }
        g.rule("Is", "<wordrun:SeveralInGroup> <lose:LoseAll> and have " + CommonRules.BASE_PT);
        g.rule("LoseAll", "lose all abilities", "loses all abilities");
    }

    /** Also things that must or can be done, all of which stand without "have". */
    private static void limitations(final Grammar g) {
        g.labelled("Limitation", MagicAbility.DoesNotUntap, "doesn't untap during your untap step");
        g.labelled("Limitation", MagicAbility.DoesNotUntap, "doesn't untap during its controller's untap step");
        g.labelled("Limitation", MagicAbility.DoesNotUntap, "don't untap during their controllers' untap steps");
        g.labelled("Limitation", MagicAbility.CantActivateAbilities, "its activated abilities can't be activated");

        g.labelled("CombatLimitation", MagicAbility.CannotAttack, "can't attack");
        g.labelled("CombatLimitation", MagicAbility.CannotBlock, "can't block");
        g.labelled("CombatLimitation", MagicAbility.CannotAttackOrBlock, "can't attack or block");
        g.labelled("CombatLimitation", MagicAbility.CantBlockPermanent, "can't block <wordrun:SomeOfGroup>");
        g.labelled("CombatLimitation", MagicAbility.Unblockable, "can't be blocked");
        g.labelled("CombatLimitation", MagicAbility.CannotBeBlockedByPermanent, "can't be blocked by <wordrun:Blockers>");
        g.labelled("CombatLimitation", MagicAbility.CannotBeBlockedByPermanent,
            "can't be blocked by <wordrun:WhiteOrRedBlockers>"
        );
        g.labelled("CombatLimitation", MagicAbility.CannotBeBlockedExceptByPermanent, "can't be blocked except by <wordrun:Blockers>");
        // similar to fear, which is for black
        g.labelled("CombatLimitation", MagicAbility.WhiteFear, "can't be blocked except by artifact creatures and/or white creatures");
        g.labelled("CombatLimitation", MagicAbility.RedFear, "can't be blocked except by artifact creatures and/or red creatures");
        g.labelled("CombatLimitation", MagicAbility.CannotBlockWithoutFlying, "can block only creatures with flying");
        g.labelled("CombatLimitation", MagicAbility.CanAttackWithDefender, "can attack as though <ItOrThey> didn't have defender");
        g.labelled("CombatLimitation", MagicAbility.CanBlockShadow, "can block creatures with shadow as though they didn't have shadow");
        g.labelled("CombatLimitation", MagicAbility.CanBlockShadow, "can block creatures with shadow as though <SN> had shadow");
        g.labelled("CombatLimitation", MagicAbility.AttacksEachTurnIfAble, "attack each combat if able");
        g.labelled("CombatLimitation", MagicAbility.AttacksEachTurnIfAble, "attacks each combat if able");
        g.labelled("CombatLimitation", MagicAbility.CantActivateAbilities, "can't activate abilities");
        g.terminal("ItOrThey", CommonRules.words("it", "they"));
        g.rule("Blockers", "<SomeOfGroup>", "artifact creatures and/or <OtherColor> creatures");
        g.terminal("OtherColor", CommonRules.words("blue", "black", "green"));
        g.rule("WhiteOrRedBlockers", "artifact creatures and/or white creatures", "artifact creatures and/or red creatures");
    }
}
