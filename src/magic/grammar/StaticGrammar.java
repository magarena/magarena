package magic.grammar;

import java.util.EnumSet;
import java.util.Locale;

import magic.model.MagicAbility;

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
        g.labelled("Sentence", StaticBuilder.Modifier.Paired, "as long as sn is paired with another creature , <Pair> <effect:Change>");
        g.rule("Pair", "both creatures", "each of those creatures");

        affected(g);
        changes(g);
        entering(g);
        costs(g);
        characteristics(g);
        damage(g);
        others(g);
    }

    private static void entering(final Grammar g) {
        g.terminal("Enter", CommonRules.words("enter", "enters"));
        g.rule("Itself", "sn");
        for (final String enters : new String[]{"<affected:Itself> enters", "<affected:Group> <Enter>"}) {
            g.labelled("Clause", StaticBuilder.Clause.EntersTapped, enters + " the battlefield tapped");
            // word1 is how many and word2 is the type of counter
            g.labelled("Clause", StaticBuilder.Clause.EntersWithCounters,
                enters + " the battlefield with <word1:An> <word2:CounterType> counter on it"
            );
            g.labelled("Clause", StaticBuilder.Clause.EntersWithCounters,
                enters + " the battlefield with <word1:AmountOrX> <word2:CounterType> counters on it"
            );
        }
        g.rule("AmountOrX", "<Amount>", "x");
    }

    private static void costs(final Grammar g) {
        g.terminal("CostOrCosts", CommonRules.words("cost", "costs"));
        g.labelled("Clause", StaticBuilder.Clause.CostsLess, "<spells:SpellsWithCost> <CostOrCosts> <manacost:Mana> less to cast");
        g.labelled("Clause", StaticBuilder.Clause.CostsMore, "<spells:SpellsWithCost> <CostOrCosts> <manacost:Mana> more to cast");
        g.labelled("SpellsWithCost", StaticBuilder.Caster.Self, "sn");
        g.labelled("SpellsWithCost", StaticBuilder.Caster.You, "<wordrun:Spells> you cast");
        g.labelled("SpellsWithCost", StaticBuilder.Caster.You, "<wordrun:SpellsCore> you cast <has:QualifierOfCard>");
        g.labelled("SpellsWithCost", StaticBuilder.Caster.Anyone, "<wordrun:Spells>");
        // these are still cards, so they are described like them
        g.rule("Spells", "<SpellsCore>", "<SpellsCore> <QualifierOfCard>");
        g.rule("SpellsCore", "spells", "<AdjectivesOfCards> spells");

        g.labelled("Clause", StaticBuilder.Clause.HasAlternativeCost, "you may <costs:OneOrTwoCosts> rather than pay sn's mana cost");
        g.rule("OneOrTwoCosts", "<last:Cost>", "<costs:OneCost> and <last:Cost>");
        g.rule("OneCost", "<last:Cost>");
    }

    private static void characteristics(final Grammar g) {
        g.labelled("Clause", StaticBuilder.Clause.HasCharacteristic, "<characteristic:OwnPT> equal to <any:Amounts>");
        g.labelled("Clause", StaticBuilder.Clause.HasCharacteristic,
            "<characteristic:OwnPT> equal to <number:Number> plus <any:Amounts>"
        );
        g.labelled("OwnPT", MagicAbility.CDAPT, "sn's power and toughness are each");
        g.labelled("OwnPT", MagicAbility.CDAPower, "sn's power is");
        g.labelled("OwnPT", MagicAbility.CDAToughness, "sn's toughness is");
    }

    private static void damage(final Grammar g) {
        g.labelled("Clause", StaticBuilder.Clause.PreventsDamage,
            "prevent all <damage:Damage> that would be dealt to <wordrun:Protected>"
        );
        g.labelled("Damage", MagicAbility.PreventDamageDealtTo, "damage");
        g.labelled("Damage", MagicAbility.PreventCombatDamageDealtTo, "combat damage");
        g.labelled("Damage", MagicAbility.PreventNonCombatDamageDealtTo, "noncombat damage");
        g.rule("Protected", "you", "sn", "<Attached>", "<Group>");
    }

    private static void others(final Grammar g) {
        g.labelled("Clause", StaticBuilder.Clause.CantBlockSelf, "<wordrun:SomeOfGroup> can't block it");
        g.labelled("Clause", StaticBuilder.Clause.ControlsEnchanted, "you control enchanted <any:EnchantedNoun>");
        g.rule("EnchantedNoun", "<PermanentNoun>", "<PermanentType> <PermanentNoun>", "<SubType>");
    }

    private static void affected(final Grammar g) {
        g.rule("Affected", "sn", "it", "<Attached>", "<Group>");

        g.rule("Group",
            "<SomeOfGroup>",
            "all <SomeOfGroup>",
            "other <SomeOfGroup>",
            "each <EachOfGroup>",
            "each other <EachOfGroup>"
        );
        // like several permanents, but there can be more kinds of them
        CommonRules.bare(g, "SomeOfGroup", "GroupNouns", "GroupQualifier");
        CommonRules.controlled(g, "SomeOfGroup", "GroupNouns", "GroupQualifier");
        g.rule("SomeOfGroup", "<GroupNouns> played by your opponents");
        CommonRules.list(g, "ListOfPermanents", "PermanentCores", "and");
        g.rule("GroupNouns",
            "<EitherPermanents>",
            "<PermanentCores> and <PermanentCores>",
            "<ListOfPermanents>"
        );
        g.rule("GroupQualifier",
            "<PermanentQualifiers>",
            "with power or toughness <Number> <Bound>",
            "with power less than sn's power",
            "with power greater than sn's power",
            "blocking or blocked by sn"
        );
        g.rule("EachOfGroup", "<Permanent>", "<EitherPermanent> <ThatIs>", "<EitherPermanent> <Control> <ThatIs>");
        g.rule("ThatIs",
            "that's <An> <SubType>",
            "that's <An> <SubType> or <An> <SubType>",
            "that's <OneOfSubTypes>"
        );
    }

    private static void changes(final Grammar g) {
        g.labelled("Clause", StaticBuilder.Clause.Changes, "<affected:Affected> <effect:Change>");
        g.terminal("PT", Terminal.token(Terminal.matching("[+-][0-9]+/[+-][0-9]+"), "+1/+1", "-2/-0", "+0/+3"));
        g.terminal("XPT", Terminal.token(Terminal.matching("[+-][x0]/[+-][x0]"), "+x/+x", "-x/-0"));
        g.terminal("Get", CommonRules.words("get", "gets"));
        g.terminal("Have", CommonRules.words("have", "has"));
        g.terminal("Quoted", Terminal.quoted("\"When SN dies, draw a card.\"", "\"{T}: Draw a card.\""));

        g.rule("Change",
            "<Get> <pt:PT>",
            "<Get> <x:XPT>",
            "<Get> <pt:PT> <Separator> <abilities:Abilities>",
            "<abilities:Abilities>"
        );
        // any is an ability by itself
        for (final String attached : new String[]{"<wordrun:Attached> ", "<wordrun:Attached> <any:Change> <Separator> "}) {
            for (final String is : new String[]{
                "is <all:NewColors>",
                "is <An> <all:NewKind> <additionTo:InAddition>",
                "is <An> <all:NewKind> with base power and toughness <pt2:BasePT> <additionTo:InAddition>",
                "is <all:EveryBasicLand> <additionTo:InAddition>"
            }) {
                g.labelled("Clause", StaticBuilder.Clause.Is, attached + is);
            }
        }
        for (final String still : new String[]{" <additionTo:ThatIsStill>", " . <additionTo:ItIsStill>"}) {
            for (final String abilities : new String[]{"", " with <ability:GainedAbilities>"}) {
                g.labelled("Clause", StaticBuilder.Clause.Is, "<wordrun:Attached> is <An> <pt:BasePT> <all:NewKind>" + abilities + still);
            }
        }
        for (final String abilities : new String[]{"", " and has <ability:GainedAbilities>"}) {
            g.labelled("Clause", StaticBuilder.Clause.Is, "<wordrun:Attached> has base power and toughness <pt2:BasePT>" + abilities);
        }
        g.rule("EveryBasicLand", "every basic land type");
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
        g.labelled("CombatLimitation", MagicAbility.CanBlockShadow, "can block creatures with shadow as though sn had shadow");
        g.labelled("CombatLimitation", MagicAbility.AttacksEachTurnIfAble, "attack each combat if able");
        g.labelled("CombatLimitation", MagicAbility.AttacksEachTurnIfAble, "attacks each combat if able");
        g.labelled("CombatLimitation", MagicAbility.CantActivateAbilities, "can't activate abilities");
        g.terminal("ItOrThey", CommonRules.words("it", "they"));
        g.rule("Blockers", "<SomeOfGroup>", "artifact creatures and/or <OtherColor> creatures");
        g.terminal("OtherColor", CommonRules.words("blue", "black", "green"));
        g.rule("WhiteOrRedBlockers", "artifact creatures and/or white creatures", "artifact creatures and/or red creatures");
    }
}
