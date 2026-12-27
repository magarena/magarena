package magic.grammar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import magic.model.MagicAbility;
import magic.model.event.MagicRuleEventAction;

/**
 * Grammar for what a spell or ability does, labelled with the action it stands for.
 * <p>
 * An effect may have a condition, and be optional or have a cost, no matter which action it is.
 * <p>
 * It is part of the abilities in {@link AbilityGrammar}, but also stands by itself on instants and sorceries.
 * <p>
 * It can refer to something as "that creature" or "that player", see {@link ReferenceResolver}.
 */
final class EffectGrammar {

    static final String START = "EffectSentence";
    /** the same, but there is more of the effect after it */
    static final String CONTINUED = "ContinuedEffectSentence";
    static final String WITH_RIDERS = "Effects";
    static final String GRANTED = "Granted";

    private EffectGrammar() {}

    /** Adds "Effects", and "EffectSentence" for just one of them. Needs {@link TargetGrammar}. */
    static void addTo(final Grammar g) {
        g.rule(WITH_RIDERS, "<first:" + START + ">", "<first:" + CONTINUED + "> ~ <riders:Riders>");
        // sentences of their own, which refer to the first one in a way that is not rules text
        g.terminal("Riders", Terminal.tailBefore(ActivatedGrammar.RESTRICTED, s -> true, "draw a card.", "then you gain 1 life."));
        g.rule("UnendedEffect", "<action:Effect>");
        g.rule("Penalty", "<effect:UnendedEffect>");
        g.labelled("Penalty", MagicRuleEventAction.OptionalEffect, "you may <effect:UnendedEffect>");
        g.rule("Payer", "<ThatPayer>", "<ThatThings> controller", "he or she");
        // another player is asked, so not together with a condition, a rider or as a mode
        for (final String end : new String[]{"", " ."}) {
            g.labelled("UnlessPaid", MagicRuleEventAction.UnlessTheyPay, "<wordrun:Penalty> unless <payer:Payer> pays <manacost:Mana>" + end);
        }
        g.rule(START, "<main:UnlessPaid>");
        g.rule("EndedSteps", "<action:EffectInSteps>", "<action:EffectInSteps> .");
        g.rule("EndedCost", "<cost:Cost>", "<cost:Cost> .");
        sentence(g, "");
        sentence(g, "Continued");
        modal(g);
        chance(g);

        // when
        g.rule("AtNextEndStep", "at the beginning of the next end step");
        g.rule("AtEndOfCombat", "at end of combat");

        // players
        life(g);
        drawAndDiscard(g);
        sacrifice(g);
        newKinds(g);
        tokens(g);
        otherActions(g);

        // permanents
        destroyAndTap(g);
        leaveBattlefield(g);
        pump(g);
        abilities(g);
        counters(g);
        becomes(g);
        combat(g);

        // cards
        describedCards(g);
        graveyardAndHand(g);
        library(g);
        search(g);
        counterSpell(g);

        // damage
        damage(g);
        preventDamage(g);
    }

    private static void sentence(final Grammar g, final String continued) {
        final String whole = continued + "WholeEffect";
        final String may = continued + "MayEffect";
        final String ended = continued + "EndedEffect";
        for (final String main : new String[]{"<main:" + whole + ">", "<main:ModalEffect>"}) {
            g.rule(continued + START, main, "if <condition:Conditions> , " + main);
        }
        g.rule(whole, "<effect:" + ended + ">");
        g.labelled(whole, MagicRuleEventAction.OptionalEffect, "you may <effect:" + may + ">");
        g.labelled(whole, MagicRuleEventAction.MayPayEffect, "you may <cost:Cost> . if you do , <effect:" + ended + ">");
        g.labelled(whole, MagicRuleEventAction.MayPayPenalty, "you may <cost:Cost> . if you don't , <effect:" + ended + ">");
        g.labelled(whole, MagicRuleEventAction.MustPayEffect, "<cost:Cost> . if you do , <effect:" + ended + ">");
        g.labelled(whole, MagicRuleEventAction.MustPayPenalty, "<cost:Cost> . if you can't , <effect:" + ended + ">");
        g.labelled(whole, MagicRuleEventAction.UnlessYou, "<wordrun:UnendedEffect> unless you <cost:EndedCost>");
        g.rule(may, "<ended:" + ended + ">", "have <ended:" + ended + ">");
        g.rule(ended, "<action:Effect>", "<action:Effect> .");
        if (!continued.isEmpty()) {
            g.rule(ended, "<action:Effect> ,");
        }

        // cannot follow a cost, as it would not be clear what "if you do" refers to
        g.rule(may, "<ended:EndedSteps>");
        g.rule(whole, "<effect:EndedSteps>");
    }

    /** Each mode is an effect of its own, but cannot be modal itself. */
    private static void modal(final Grammar g) {
        g.rule("ModalEffect", "<effect:Modes>");
        g.labelled("ModalEffect", MagicRuleEventAction.OptionalEffect, "you may <effect:Modes>");
        g.rule("Modes", "<action:Modal>");
        final String two = "choose one \u2014 (1) <effect1:Mode> (2) <effect2:Mode>";
        final String three = two + " (3) <effect3:Mode>";
        g.labelled("Modal", MagicRuleEventAction.ChooseOneOfTwo, two);
        g.labelled("Modal", MagicRuleEventAction.ChooseOneOfThree, three);
        g.labelled("Modal", MagicRuleEventAction.ChooseOneOfFour, three + " (4) <effect4:Mode>");
        g.rule("Mode", "<WholeEffect>", "if <Conditions> , <WholeEffect>");
    }

    /** What happens depends on chance, and is an effect of its own. */
    private static void chance(final Grammar g) {
        g.labelled("Modal", MagicRuleEventAction.Clash, "clash with an opponent . if you win , <effect:Mode>");
        // here the period is not part of what happens
        g.labelled("Modal", MagicRuleEventAction.FlipCoin, "flip a coin . if you win the flip , <win:Effect>");
        g.labelled("Modal", MagicRuleEventAction.FlipCoin, "flip a coin . if you win the flip , <win:Effect> .");
        g.labelled("Modal", MagicRuleEventAction.FlipCoin, "flip a coin . if you lose the flip , <lose:Mode>");
        g.labelled("Modal", MagicRuleEventAction.FlipCoin,
            "flip a coin . if you win the flip , <win:Mode> if you lose the flip , <lose:Mode>"
        );
    }

    private static void effect(final Grammar g, final MagicRuleEventAction action, final String... alternatives) {
        for (final String alternative : alternatives) {
            g.labelled("Effect", action, alternative);
        }
    }

    /** What you do is also written without "you". */
    private static void forPlayers(final Grammar g, final MagicRuleEventAction action, final String verb, final String what) {
        effect(g, action, verb + " " + what);
        // either form of the verb is used after "have", as in "you may have target player lose 1 life"
        effect(g, action, "<players:AffectedPlayers> " + CommonRules.eitherForm(verb) + " " + what);
    }

    private static void life(final Grammar g) {
        forPlayers(g, MagicRuleEventAction.GainLife, "gain", "<what:Life>");
        forPlayers(g, MagicRuleEventAction.LoseLife, "lose", "<what:Life>");
        g.rule("Life",
            "<amount:AmountOrX> life",
            "<amount:AmountOrX> life " + TargetGrammar.FOR_EACH,
            "<amount:AmountOrX> life " + TargetGrammar.WHERE_X,
            "life equal to <wordrun:Amounts>"
        );

        effect(g, MagicRuleEventAction.DrainLife, "<players:AffectedPlayers> <Lose> <drained:LostAndGained>");
        g.rule("LostAndGained",
            "<amount:AmountOrX> life and you gain <amount2:AmountOrX> life",
            "<amount:AmountOrX> life and you gain <amount2:AmountOrX> life <times:Multiplier>"
        );

        effect(g, MagicRuleEventAction.DrainLifeAlt,
            "<players:AffectedPlayers> <Lose> <what:Life> . you gain life equal to the life lost this way"
        );
        effect(g, MagicRuleEventAction.SetLife, "<players:OnePlayers> life total becomes <amount:AmountOrX>");
        effect(g, MagicRuleEventAction.SetLife, "<players:Your> life total becomes <amount:AmountOrX>");
    }

    private static void drawAndDiscard(final Grammar g) {
        forPlayers(g, MagicRuleEventAction.Draw, "draw", "<what:CardsToDraw>");
        g.rule("CardsToDraw",
            "<amount:An> card",
            "<amount:An> additional card",
            "<amount:An> card " + TargetGrammar.FOR_EACH,
            "<amount:AmountOrX> cards",
            "<amount:AmountOrX> additional cards",
            "<amount:AmountOrX> cards " + TargetGrammar.FOR_EACH,
            "<amount:AmountOrX> cards " + TargetGrammar.WHERE_X,
            "cards equal to <wordrun:Amounts>"
        );

        effect(g, MagicRuleEventAction.DrawLosePlayers, "<players:AffectedPlayers> <Draw> <drawn:DrawnAndLost>");
        forPlayers(g, MagicRuleEventAction.DrawDiscard, "draw", "<what:DrawnThenDiscarded>");
        for (final String drawn : new String[]{"<amount:An> card", "<amount:AmountOrX> cards"}) {
            for (final String lost : new String[]{" and <Lose> ", " and you lose "}) {
                g.rule("DrawnAndLost",
                    drawn + lost + "<amount2:AmountOrX> life",
                    drawn + lost + "<amount2:AmountOrX> life <times:Multiplier>"
                );
            }
            for (final String discarded : new String[]{"<amount2:An> card", "<amount2:AmountOrX> cards"}) {
                g.rule("DrawnThenDiscarded",
                    drawn + " , then <Discard> " + discarded,
                    drawn + " , then <Discard> " + discarded + " <random:AtRandom>"
                );
                g.rule("DrawnToDiscard", drawn + " . if you do , discard " + discarded);
            }
        }
        g.labelled("EffectInSteps", MagicRuleEventAction.DrawDiscard, "draw <what:DrawnToDiscard>");
        effect(g, MagicRuleEventAction.DrawSelfNextUpkeep, "draw a card at the beginning of the next turn's upkeep");
        effect(g, MagicRuleEventAction.DrawSelfNextUpkeep, "you draw a card at the beginning of the next turn's upkeep");

        forPlayers(g, MagicRuleEventAction.Discard, "discard", "<what:Discarded>");
        g.rule("Discarded",
            "<amount:An> card",
            "<amount:An> card <random:AtRandom>",
            "<amount:An> card " + TargetGrammar.FOR_EACH,
            "<amount:AmountOrX> cards",
            "<amount:AmountOrX> cards <random:AtRandom>",
            "<amount:AmountOrX> cards " + TargetGrammar.FOR_EACH,
            "<amount:AmountOrX> cards " + TargetGrammar.WHERE_X
        );
        g.rule("AtRandom", "at random");

        forPlayers(g, MagicRuleEventAction.DiscardHand, "discard", "<what:WholeHand>");
        g.rule("WholeHand", "your hand", "his or her hand", "their hand");
    }

    private static void sacrifice(final Grammar g) {
        effect(g, MagicRuleEventAction.SacrificeSelf, "sacrifice <SN>");
        effect(g, MagicRuleEventAction.SacrificeSelf, "its controller sacrifices <SN>");
        effect(g, MagicRuleEventAction.SacrificeChosen, "sacrifice <what:OnlyIt>");
        g.rule("OnlyIt", "<wordrun:JustIt>");
        g.rule("JustIt", "it");
        forPlayers(g, MagicRuleEventAction.SacrificeChosen, "sacrifice", "<what:Sacrificed>");
        g.rule("Sacrificed",
            "<amount:An> <wordrun:BarePermanent>",
            "<amount:An> <wordrun:ListOfTypes>",
            "<another:Another> <wordrun:BarePermanent>",
            "<amount:Amount> <wordrun:BarePermanents>"
        );

        effect(g, MagicRuleEventAction.SacrificeEndStep,
            "sacrifice <permanents:AffectedPermanents> <AtNextEndStep>"
        );
        effect(g, MagicRuleEventAction.SacrificeEndStep,
            "its controller sacrifices <permanents:AffectedPermanents> <AtNextEndStep>"
        );

        effect(g, MagicRuleEventAction.SacrificeEndCombat, "sacrifice <permanents:AffectedPermanents> <AtEndOfCombat>");
        effect(g, MagicRuleEventAction.SacrificeEndCombat, "its controller sacrifices <permanents:AffectedPermanents> <AtEndOfCombat>");
    }

    /** What a token is, or a permanent becomes, starts with any of these. */
    private static final String[] LOOKS = {"", "<legendary:Legendary> ", "<pt:BasePT> ", "<legendary:Legendary> <pt:BasePT> "};

    /** The kind of permanent that a token is, or that another one becomes, for one ("NewKind") or several ("NewKinds"). */
    private static void newKinds(final Grammar g) {
        g.rule("Legendary", "legendary");
        g.rule("NewColors", "colorless", "<Color>", "<Color> and <Color>", "<ListOfColors>");
        CommonRules.list(g, "ListOfColors", "Color", "and");
        g.rule("NewSubTypes", "<SubType>", "<NewSubTypes> <SubType>");
        for (final String s : new String[]{"", "s"}) {
            for (final String type : new String[]{
                "creature", "artifact", "enchantment", "artifact creature", "enchantment creature", "enchantment artifact creature"
            }) {
                g.rule("NewType" + s, type + s);
            }
            g.rule("TypedKind" + s, "<NewType" + s + ">", "<NewSubTypes> <NewType" + s + ">");
            g.rule("ColoredKind" + s, "<NewColors> <TypedKind" + s + ">");
            g.rule("NewKind" + s, "<TypedKind" + s + ">", "<ColoredKind" + s + ">");
        }
        // only for something that already has a type
        g.rule("NewKind", "<NewSubTypes>", "<NewColors> <NewSubTypes>");
    }

    private static void tokens(final Grammar g) {
        forPlayers(g, MagicRuleEventAction.CreateTokens, "create", "<what:CreatedTokens>");
        for (final String tokens : new String[]{"<amount:An> <name:NewToken>", "<amount:AmountOrX> <name:NewTokens>"}) {
            for (final String mods : new String[]{
                "", " that's <mods:TokenStatus>", " . <mods:TokenEnd>", " , <mods:TokenEnd>", " that's <mods:TokenStatusAndEnd>"
            }) {
                g.rule("CreatedTokens", tokens + mods, tokens + mods + " <times:Multiplier>");
            }
        }
        g.rule("TokenStatus", "tapped", "attacking", "tapped and attacking");
        g.rule("TokenStatusAndEnd", "<TokenStatus> . <TokenEnd>");
        g.rule("TokenEnd",
            "exile <TheTokens> <AtNextEndStep>",
            "exile it at the beginning of your next end step",
            "exile <TheToken> <AtEndOfCombat>",
            "sacrifice <TheTokens> <AtNextEndStep>",
            "sacrifice <TheToken> <AtEndOfCombat>",
            "destroy <TheTokens> <AtNextEndStep>"
        );
        g.rule("TheToken", "it", "that token", "the token");
        g.rule("TheTokens", "it", "them", "that token", "those tokens");

        // the whole description is the name of the card script of the token
        for (final String look : LOOKS) {
            for (final String details : new String[]{
                "", " with <TokenAbilities>", " named <Name>", " with <TokenAbilities> named <Name>"
            }) {
                g.rule("NewToken", look + "<all:ColoredKind> token" + details);
                g.rule("NewTokens", look + "<all:ColoredKind> tokens" + details);
            }
        }

        // only keywords, as in "with can't be blocked by creatures named ..." the name could be that of either
        g.rule("TokenAbilities", "<Listed>", "<TokenAbilities> <Separator> <Listed>");

        for (final String create : new String[]{"create", "you create"}) {
            final String copy = create + " a token that's a copy of <permanents:AffectedPermanents>";
            effect(g, MagicRuleEventAction.CreateTokenCopy, copy);
            effect(g, MagicRuleEventAction.CreateTokenCopy, copy + " and that's <mods:TokenStatus>");
            effect(g, MagicRuleEventAction.CreateTokenCopy, copy + " and that's <mods:StatusAndChanges>");
            effect(g, MagicRuleEventAction.CreateTokenCopy, copy + " . <mods:Changes>");
        }

        effect(g, MagicRuleEventAction.Populate, "populate");
        effect(g, MagicRuleEventAction.Manifest, "manifest the top card of your library");
        effect(g, MagicRuleEventAction.Manifest, "manifest the top <amount:Amount> cards of your library");
    }

    private static void otherActions(final Grammar g) {
        forPlayers(g, MagicRuleEventAction.Energy, "get", "<what:EnergyCounters>");
        g.rule("EnergyCounters", "<energy:Energy>", "<energy:Energy> <times:Multiplier>");
        effect(g, MagicRuleEventAction.Emblem, "<players:AffectedPlayers> <Get> an emblem with <any:EmblemAbilities>");
        g.rule("EmblemAbilities", "<Quoted>", "<Quoted> and <Quoted>");

        effect(g, MagicRuleEventAction.Scry1, "scry 1");
        effect(g, MagicRuleEventAction.Rebound, "rebound");
        effect(g, MagicRuleEventAction.Investigate, "investigate");
        effect(g, MagicRuleEventAction.Bolster, "bolster <amount:AmountOrX>");

        final String theyGet = "<players:AffectedPlayers> <Get>";
        effect(g, MagicRuleEventAction.Poison, CommonRules.counters(theyGet, "AmountOrX", "poison counter", ""));
        effect(g, MagicRuleEventAction.Experience, CommonRules.counters(theyGet, "AmountOrX", "experience counter", ""));
        forPlayers(g, MagicRuleEventAction.ExtraTurn, "take", "<what:ExtraTurns>");
        g.rule("ExtraTurns", "<amount:An> extra turn after this one", "<amount:Amount> extra turns after this one");
        effect(g, MagicRuleEventAction.CantCastSpells, "<players:AffectedPlayers> can't cast spells this turn");
        effect(g, MagicRuleEventAction.BecomesMonarch, "you become the monarch");
        effect(g, MagicRuleEventAction.Surveil1, "surveil 1");
        effect(g, MagicRuleEventAction.Surveil1, "pn surveil 1");
        effect(g, MagicRuleEventAction.Explore, "<SN> explores");
        effect(g, MagicRuleEventAction.Monstrosity, "monstrosity <amount:AmountOrX>");
        effect(g, MagicRuleEventAction.Adapt, "adapt <number:Number>");
        effect(g, MagicRuleEventAction.Ascend, "ascend");
        effect(g, MagicRuleEventAction.Cipher, "cipher");

        effect(g, MagicRuleEventAction.WinGame, "<players:AffectedPlayers> <Win> the game");
        effect(g, MagicRuleEventAction.LoseGame, "<players:AffectedPlayers> <Lose> the game");
        effect(g, MagicRuleEventAction.PayLose, "at the beginning of your next upkeep , pay <manacost:Mana> . if you don't , you lose the game");
    }

    private static void destroyAndTap(final Grammar g) {
        effect(g, MagicRuleEventAction.Destroy, "destroy <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.Destroy, "destroy <permanents:AffectedPermanents> . <noregen:NoRegeneration>");
        g.rule("NoRegeneration", "they can't be regenerated", "it can't be regenerated", "that creature can't be regenerated");
        effect(g, MagicRuleEventAction.Tap, "tap <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.Untap, "untap <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.Regenerate, "regenerate <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.TapOrUntapChosen, "tap or untap <choice:TargetPermanent>");

        for (final String it : new String[]{"and it", ". it", ". those creatures", ". <SameThing>"}) {
            effect(g, MagicRuleEventAction.TapParalyze,
                "tap <permanents:AffectedPermanents> " + it + " <DoesNot> untap during <ControllersNextUntapStep>"
            );
        }
        g.terminal("DoesNot", CommonRules.words("doesn't", "don't"));
        g.rule("ControllersNextUntapStep",
            "its controller's next untap step", "their controller's next untap step", "their controllers' next untap steps"
        );

        effect(g, MagicRuleEventAction.DestroyAtEndOfTurn, "destroy <permanents:AffectedPermanents> <AtNextEndStep>");
        effect(g, MagicRuleEventAction.DestroyAtEndOfCombat, "destroy <permanents:AffectedPermanents> <AtEndOfCombat>");

        effect(g, MagicRuleEventAction.Paralyze, "<permanents:AffectedPermanents> doesn't untap during its controller's next untap step");
        effect(g, MagicRuleEventAction.Exert, "<permanents:AffectedPermanents> <DoesNot> untap during your next untap step");
        for (final String it : new String[]{"it", "<SameThing>"}) {
            effect(g, MagicRuleEventAction.TapRemains,
                "tap <permanents:AffectedPermanents> . " + it
                    + " doesn't untap during its controller's untap step for as long as <SN> remains tapped"
            );
        }
    }

    private static void leaveBattlefield(final Grammar g) {
        effect(g, MagicRuleEventAction.Bounce, "return <permanents:OtherPermanents> to <Hand>");
        effect(g, MagicRuleEventAction.ReturnPermOrSpell, "return <SN> to its owner's hand");
        g.rule("Hand", "<Owner> hand", "their owners' hands", "your hand");
        g.rule("Owner", "its owner's", "their owner's");
        g.rule("Owners", "<Owner>", "their owners'");

        for (final String permanents : new String[]{"<permanents:OtherPermanents>", "<permanents:ItselfOnly>"}) {
            effect(g, MagicRuleEventAction.BounceLibTop, "put " + permanents + " on top of <OwnersLibrary>");
        }
        g.rule("OwnersLibrary", "<ItsOwners> library", "their owners' libraries");

        effect(g, MagicRuleEventAction.ExilePermOrSpell, "exile <SN>");
        effect(g, MagicRuleEventAction.ExilePermanents, "exile <permanents:OtherPermanents>");
        effect(g, MagicRuleEventAction.ExilePermanentsUntilLeaves, "exile <permanents:OtherPermanents> until <SN> leaves the battlefield");
        for (final String then : new String[]{" . ", " . if you do , "}) {
            effect(g, MagicRuleEventAction.FlickerEndStep,
                "exile <permanents:AffectedPermanents>" + then
                    + "return <ExiledBefore> to the battlefield under <Owners> control <AtNextEndStep>"
            );
        }
        g.rule("ExiledBefore", "that card", "those cards", "the exiled card", "the exiled cards", "it", "<SN>");

        effect(g, MagicRuleEventAction.FlickerOwner,
            "exile <permanents:AffectedPermanents> , then return <ItOrThatCard> to the battlefield under its owner's control"
        );
        effect(g, MagicRuleEventAction.FlickerOwner,
            "exile <permanents:AffectedPermanents> , then return <ItOrThatCard> to the battlefield <mods:TokenStatus> under its owner's control"
        );
        effect(g, MagicRuleEventAction.FlickerYour,
            "exile <permanents:AffectedPermanents> , then return <ItOrThatCard> to the battlefield under your control"
        );
        effect(g, MagicRuleEventAction.ExileSpellWithTimeCounters, "exile <SN> with three time counters on it");

        effect(g, MagicRuleEventAction.BounceEndOfCombat, "return <permanents:AffectedPermanents> to <Hand> <AtEndOfCombat>");
        effect(g, MagicRuleEventAction.BounceEndOfTurn, "return <permanents:AffectedPermanents> to <Hand> <AtNextEndStep>");
        for (final String permanents : new String[]{"<permanents:OtherPermanents>", "<permanents:ItselfOnly>"}) {
            effect(g, MagicRuleEventAction.BounceLibBottom, "put " + permanents + " on the bottom of <OwnersLibrary>");
            effect(g, MagicRuleEventAction.BounceLibBottom, "put " + permanents + " on the bottom of your library");
        }
        effect(g, MagicRuleEventAction.ShuffleSelf, "shuffle <SN> into <ItsOwners> library");
        effect(g, MagicRuleEventAction.ShuffleSelf, "<SNs> owner shuffles it into <ItsOwners> library");
        g.rule("ItsOwners", "its owner's", "his or her");
    }

    private static void pump(final Grammar g) {
        pump(g, MagicRuleEventAction.Pump, "<pt:Increase>");
        pump(g, MagicRuleEventAction.Weaken, "<pt:Decrease>");
        pump(g, MagicRuleEventAction.ModPT, "<pt:Mixed>");
        effect(g, MagicRuleEventAction.PumpGain, "<it:AffectedPermanents> <Get> <pt:Increase> and <Gain> <ability:GainedAbilities> <UntilEndOfTurn>");
        effect(g, MagicRuleEventAction.ModPTGain, "<it:AffectedPermanents> <Get> <pt:Decrease> and gains <ability:GainedAbilities> <UntilEndOfTurn>");
        effect(g, MagicRuleEventAction.ModPTGain, "<it:AffectedPermanents> <Get> <pt:Mixed> and gains <ability:GainedAbilities> <UntilEndOfTurn>");

        effect(g, MagicRuleEventAction.PumpGainCan,
            "<permanents:AffectedPermanents> <Get> <pt:Increase> <UntilEndOfTurn> and <ability:CombatLimitation> this turn"
        );
        effect(g, MagicRuleEventAction.PumpGainCan, "<permanents:AffectedPermanents> <Get> <pt:Increase> and <ability:CombatLimitation> this turn");
        effect(g, MagicRuleEventAction.ModPTGainCan, "<permanents:AffectedPermanents> <Get> <pt:Decrease> and <ability:CombatLimitation> this turn");
        effect(g, MagicRuleEventAction.ModPTGainCan, "<permanents:AffectedPermanents> <Get> <pt:Mixed> and <ability:CombatLimitation> this turn");
        effect(g, MagicRuleEventAction.PumpGainAlt,
            "<UntilEndOfTurn> , <permanents:AffectedPermanents> <Get> <pt:Increase> and <Gain> <ability:GainedAbilities>"
        );
        effect(g, MagicRuleEventAction.SwitchPT, "switch <permanents:PermanentsOwn> power and toughness <UntilEndOfTurn>");
    }

    private static void pump(final Grammar g, final MagicRuleEventAction action, final String pt) {
        final String gets = "<it:AffectedPermanents> <Get> " + pt + " <UntilEndOfTurn>";
        effect(g, action, gets);
        effect(g, action, gets + " <times:Multiplier>");
        effect(g, action, "<it:AffectedPermanents> <Get> an additional " + pt + " <UntilEndOfTurn>");
        final String gainsAndGets = "<it:AffectedPermanents> <Gain> <ability:GainedAbilities> and <Get> " + pt + " <UntilEndOfTurn>";
        effect(g, action, gainsAndGets);
        effect(g, action, gainsAndGets + " <times:Multiplier>");
    }

    private static void abilities(final Grammar g) {
        effect(g, MagicRuleEventAction.GainAbility, "<it:AffectedPermanents> <Gain> <ability:GainedAbilities>");
        effect(g, MagicRuleEventAction.GainAbility, "<it:AffectedPermanents> <Gain> <ability:GainedAbilities> <ueot:UntilEndOfTurn>");
        g.rule("UntilEndOfTurn", "until end of turn");

        effect(g, MagicRuleEventAction.GainAbilityCan, "<it:AffectedPermanents> <ability:CombatLimitation> this turn");
        effect(g, MagicRuleEventAction.GainAbilityCan, "<it:AffectedPermanents> <ability:LimitationThisTurn>");
        // only as a rider, which has this for the target of the first part
        effect(g, MagicRuleEventAction.OthersGainAbilityCan, "<wordrun:SomeOfGroup> other than target permanent <ability:CombatLimitation> this turn");
        g.labelled("LimitationThisTurn", MagicAbility.AttacksEachTurnIfAble, "attack this turn if able");
        g.labelled("LimitationThisTurn", MagicAbility.AttacksEachTurnIfAble, "attacks this turn if able");
        g.labelled("LimitationThisTurn", MagicAbility.CanAttackWithDefender, "can attack this turn as though it didn't have defender");

        // when only the abilities are left of an effect, see GrantedBuilder
        g.rule(GRANTED, "<abilities:GainedAbilities>", "<abilities:GainedAbilities> .", "<limitation:LimitationThisTurn>");

        effect(g, MagicRuleEventAction.LoseAbility, "<it:AffectedPermanents> <Lose> <ability:GainedAbilities>");
        effect(g, MagicRuleEventAction.LoseAbility, "<it:AffectedPermanents> <Lose> <ability:GainedAbilities> <ueot:UntilEndOfTurn>");
        effect(g, MagicRuleEventAction.GainAbilityAlt, "<ueot:UntilEndOfTurn> , <it:AffectedPermanents> <Gain> <ability:GainedAbilities>");

        effect(g, MagicRuleEventAction.GainControl, "gain control of <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.GainControl, "gain control of <permanents:AffectedPermanents> <ueot:UntilEndOfTurn>");

        effect(g, MagicRuleEventAction.GainProtection,
            "<permanents:AffectedPermanents> <Gain> protection from the color of your choice <UntilEndOfTurn>"
        );
        effect(g, MagicRuleEventAction.GainAbilityCantBlockSN, "<permanents:AffectedPermanents> can't block <SN> this turn");

        effect(g, MagicRuleEventAction.GainControlControl, "gain control of <permanents:AffectedPermanents> for as long as you control <SN>");
        effect(g, MagicRuleEventAction.GainControlRemainsTapped,
            "gain control of <permanents:AffectedPermanents> for as long as you control <SN> and <SN> remains tapped"
        );
        effect(g, MagicRuleEventAction.GainControlRemainsOnBattlefield,
            "gain control of <permanents:AffectedPermanents> for as long as <SN> remains on the battlefield"
        );
    }

    private static void counters(final Grammar g) {
        effect(g, MagicRuleEventAction.PutCounter,
            CommonRules.counters("put", "AmountOrX", CommonRules.COUNTER, "on <permanents:CounteredPermanents>")
        );
        effect(g, MagicRuleEventAction.RemoveCounter,
            CommonRules.counters("remove", "AmountOrX", CommonRules.COUNTER, "from <permanents:AffectedPermanents>")
        );
        effect(g, MagicRuleEventAction.RemoveAllCounter, "remove all <word1:CounterType> <Counters> from <permanents:AffectedPermanents>");
        g.terminal("Counters", CommonRules.words("counter", "counters"));
        effect(g, MagicRuleEventAction.CounterFromSelfClockwork, "remove a +1/+1 counter from <SN> <AtEndOfCombat>");
        effect(g, MagicRuleEventAction.CounterFromSelfClockwork, "remove a +1/+1 counter from it <AtEndOfCombat>");
    }

    private static void becomes(final Grammar g) {
        for (final String abilities : new String[]{"", " with <ability:GainedAbilities>", " and gains <ability:GainedAbilities>"}) {
            g.rule("NewForm",
                "<all:NewColors>" + abilities,
                "<all:BasicLands>" + abilities,
                "<An> <all:NewKind> with " + CommonRules.BASE_PT + abilities,
                "<all:NewKinds>" + abilities,
                "<pt:BasePT> <all:NewKinds>" + abilities
            );
            for (final String look : LOOKS) {
                g.rule("NewForm", "<An> " + look + "<all:NewKind>" + abilities);
            }
            g.rule("BasePowerAndToughness", CommonRules.BASE_PT + abilities);
        }

        for (final String become : new String[]{
            "<permanents:AffectedPermanents> <Become> <into:NewForm>",
            "<permanents:AffectedPermanents> <Have> <into:BasePowerAndToughness>"
        }) {
            // after an ability in quotes there is no period, as it is within the quotes
            for (final String still : new String[]{"", " <additionTo:ThatIsStill>", " <additionTo:ItIsStill>", " . <additionTo:ItIsStill>", " . <additionTo:TheyAreStill>"}) {
                effect(g, MagicRuleEventAction.Becomes, become + still);
                effect(g, MagicRuleEventAction.Becomes, become + " <duration:UntilEndOfTurn>" + still);
                effect(g, MagicRuleEventAction.BecomesAlt, "<duration:UntilEndOfTurn> , " + become + still);
            }
            effect(g, MagicRuleEventAction.BecomesAddition, become + " <additionTo:InAddition>");
            effect(g, MagicRuleEventAction.BecomesAddition, become + " <additionTo:InAddition> <duration:UntilEndOfTurn>");
        }
        g.rule("ThatIsStill", "that's still <An> <PermanentType>", "that are still <PermanentTypes>");
        g.rule("ItIsStill", "it's still <An> <PermanentType>");
        g.rule("TheyAreStill", "they're still <PermanentTypes>");
        for (final String other : new String[]{"types", "colors", "creature types", "land types", "colors and types"}) {
            g.rule("InAddition", "in addition to its other " + other, "in addition to their other " + other);
        }

        effect(g, MagicRuleEventAction.Transform, "transform <permanents:AffectedPermanents>");

        effect(g, MagicRuleEventAction.LoseAbilityBecomes,
            "<duration:UntilEndOfTurn> , <permanents:AffectedPermanents> <Lose> all abilities and <Become> <into:NewForm>"
        );
        effect(g, MagicRuleEventAction.LoseAbilityBecomes,
            "<duration:UntilEndOfTurn> , <permanents:AffectedPermanents> <Lose> all abilities and <Have> <into:BasePowerAndToughness>"
        );
        effect(g, MagicRuleEventAction.BecomesColor, "<permanents:AffectedPermanents> becomes the color of your choice");
        effect(g, MagicRuleEventAction.BecomesColor, "<permanents:AffectedPermanents> becomes the color of your choice <ueot:UntilEndOfTurn>");
        effect(g, MagicRuleEventAction.BecomesBasicLand,
            "<permanents:AffectedPermanents> becomes the basic land type of your choice <UntilEndOfTurn>"
        );
        effect(g, MagicRuleEventAction.TurnFaceDown, "turn <permanents:AffectedPermanents> face down");
        effect(g, MagicRuleEventAction.TurnFaceUp, "turn <permanents:AffectedPermanents> face up");
        effect(g, MagicRuleEventAction.FlipSelf, "flip <SN>");
    }

    private static void combat(final Grammar g) {
        effect(g, MagicRuleEventAction.Fight, "<it:SelfOrThat> <Fight> <targets:Fought>");
        g.labelled("Fought", EffectBuilder.Target.CHOICE, "<TargetPermanent>");
        effect(g, MagicRuleEventAction.RemoveFromCombat, "remove <permanents:AffectedPermanents> from combat");
        effect(g, MagicRuleEventAction.BecomeBlocked, "<permanents:AffectedPermanents> <Become> blocked");
        effect(g, MagicRuleEventAction.NoCombatDamage, "<it:SelfOrThat> assigns no combat damage this turn");
        effect(g, MagicRuleEventAction.Goad, "goad <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.Detain, "detain <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.AttachSelf, "attach <SN> to <permanents:OtherPermanents>");
    }

    private static void describedCards(final Grammar g) {
        g.labelled("GraveyardCards", EffectBuilder.Target.CHOICE, "<CardInGraveyard>");
        g.labelled("GraveyardCards", EffectBuilder.Target.CHOICE, "<An> <Card> from your graveyard");
        g.labelled("GraveyardCards", EffectBuilder.Target.GROUP, "<CardsInGraveyards>");
        g.labelled("ExiledCards", EffectBuilder.Target.CHOICE, "<CardInGraveyard>");
        g.labelled("ExiledCards", EffectBuilder.Target.CHOICE, "<An> <Card> from your hand");
        g.labelled("ExiledCards", EffectBuilder.Target.GROUP, "<CardsInGraveyards>");
        for (final String graveyard : new String[]{"<AGraveyard>", "that player's graveyard"}) {
            g.rule("CardInGraveyard", "target <Card> from " + graveyard, "another target <Card> from " + graveyard);
        }
        g.rule("CardsInGraveyards", "all <Cards> from <Graveyards>");
    }

    private static void graveyardAndHand(final Grammar g) {
        effect(g, MagicRuleEventAction.ExileCards, "exile <cards:ExiledCards>");

        effect(g, MagicRuleEventAction.RecoverSelf, "return <SN> from the graveyard to its owner's hand");
        effect(g, MagicRuleEventAction.RecoverSelfAtEndOfTurn, "return <SN> from the graveyard to its owner's hand <AtNextEndStep>");
        effect(g, MagicRuleEventAction.ReclaimSelf, "put <SN> from the graveyard on top of its owner's library");
        effect(g, MagicRuleEventAction.ExileSelfFromGraveyard, "exile <SN> from the graveyard");
        effect(g, MagicRuleEventAction.RecoverCardSelf, "return <SN> from your graveyard to your hand");
        effect(g, MagicRuleEventAction.RecoverCards, "return <cards:GraveyardCards> to <Hand>");
        ontoBattlefield(g, MagicRuleEventAction.ReanimateCardSelf, "return <SN> from your graveyard to the battlefield");
        ontoBattlefield(g, MagicRuleEventAction.Reanimate, "return <cards:GraveyardCards> to the battlefield");

        ontoBattlefield(g, MagicRuleEventAction.FromHandToBattlefield, "put <card:CardFromHand> onto the battlefield");
        g.rule("CardFromHand", "<An> <Card> from your hand");
        ontoBattlefield(g, MagicRuleEventAction.Reanimate2, "put <cards:GraveyardCards> onto the battlefield under your control");

        g.rule("ReturnedStatus", "<TokenStatus>", "flipped");
        g.rule("StatusAndChanges", "<TokenStatus> . <Changes>");
        g.rule("Changes", "<ReturnedChange>", "<Changes> . <ReturnedChange>");
        g.rule("ReturnedChange",
            "<TokenEnd>",
            "it gains haste",
            "that token gains haste",
            "that token has haste",
            "at the beginning of your next end step , exile it",
            "it gains haste <UntilEndOfTurn>",
            "that creature gains haste <UntilEndOfTurn>",
            "that <SubType> gains haste <UntilEndOfTurn>",
            "return it to your hand <AtNextEndStep>",
            "<ItIs> <An> <NewKind> <InAddition>",
            "<ItIs> <NewColors> and is <An> <NewKind> <InAddition>",
            "if it would leave the battlefield , exile it instead of putting it anywhere else",
            "if that creature would leave the battlefield , exile it instead of putting it anywhere else"
        );

        g.rule("ItIs", "it is", "it's", "that <PermanentType> is", "that permanent is", "that token is");

        effect(g, MagicRuleEventAction.ReclaimCards, "put <cards:GraveyardCards> on top of <OneOwners> library");
        effect(g, MagicRuleEventAction.TuckCards, "put <cards:GraveyardCards> on the bottom of <OneOwners> library");
        g.rule("OneOwners", "your", "its owner's");
        effect(g, MagicRuleEventAction.RecoverRandomCards, "return <amount:An> <wordrun:Card> at random from your graveyard to your hand");
        effect(g, MagicRuleEventAction.RecoverRandomCards,
            "return <amount:Amount> <wordrun:Cards> at random from your graveyard to your hand"
        );
        effect(g, MagicRuleEventAction.ExilePlayerGraveyard, "exile all cards from <players:OnePlayers> graveyard");

        for (final String cast : new String[]{"cast", "play"}) {
            final String free = cast + " <cards:ExiledCards> without paying its mana cost";
            effect(g, MagicRuleEventAction.CastFreeSpell, free);
            effect(g, MagicRuleEventAction.CastFreeSpell, free + " . <exile:ExiledAfterwards>");
        }
        g.rule("ExiledAfterwards",
            "if <TheCastCard> would be put into your graveyard this turn , exile it instead",
            "if <TheCastCard> would be put into a graveyard this turn , exile it instead"
        );
        g.rule("TheCastCard", "that card", "a card cast this way");
    }

    private static void ontoBattlefield(final Grammar g, final MagicRuleEventAction action, final String alternative) {
        effect(g, action, alternative);
        effect(g, action, alternative + " <mods:ReturnedStatus>");
        effect(g, action, alternative + " . <mods:Changes>");
        effect(g, action, alternative + " <mods:StatusAndChanges>");
    }

    private static void library(final Grammar g) {
        forPlayers(g, MagicRuleEventAction.Mill, "put", "<what:Milled>");
        g.rule("Milled",
            "the top card of <LibraryOwners> library into <LibraryOwners> graveyard",
            "the top <amount:AmountOrX> cards of <LibraryOwners> library into <LibraryOwners> graveyard"
        );
        g.rule("LibraryOwners", "your", "his or her");

        final String reveal = "reveal the top <amount:AmountOrX> cards of your library . "
            + "put all <wordrun:Cards> revealed this way into your hand and the rest ";
        effect(g, MagicRuleEventAction.RevealToHand, reveal + "<graveyard:IntoGraveyard>");
        effect(g, MagicRuleEventAction.RevealToHand, reveal + "<bottom:OnBottom>");
        g.rule("IntoGraveyard", "into your graveyard");
        g.rule("OnBottom", "on the bottom of your library in any order");
        for (final String then : new String[]{"", "then "}) {
            effect(g, MagicRuleEventAction.TutorTopReveal,
                "look at the top <amount:AmountOrX> cards of your library . "
                    + "you may reveal <An> <wordrun:Card> from among them and put it into your hand . "
                    + then + "put the rest <OnBottom>"
            );
        }

        final String look = "look at the top <amount:AmountOrX> cards of your library . put <amount2:AmountOrX> of ";
        for (final String them : new String[]{"them", "those cards"}) {
            effect(g, MagicRuleEventAction.TutorTopBottom, look + them + " into your hand and the <Others> on the bottom of your library");
            effect(g, MagicRuleEventAction.TutorTopBottom, look + them + " into your hand and the <Others> <OnBottom>");
        }
        effect(g, MagicRuleEventAction.TutorTopGraveyard, look + "them into your hand and the <Others> <IntoGraveyard>");
        g.terminal("Others", CommonRules.words("other", "rest"));
        effect(g, MagicRuleEventAction.RevealToHand2,
            "reveal the top <amount:AmountOrX> cards of your library . you may put <An> <wordrun:Card> from among them into your hand . put the rest into your graveyard"
        );

        effect(g, MagicRuleEventAction.PseudoScry,
            "look at the top card of your library . you may put that card on the bottom of your library"
        );

        final String until = "<players:AffectedPlayers> <Reveal> cards from the top of his or her library until he or she reveals ";
        final String thenPut = " , then puts those cards into his or her graveyard";
        effect(g, MagicRuleEventAction.MillUntil, until + "<amount:An> <cardtype:SoughtType> card" + thenPut);
        effect(g, MagicRuleEventAction.MillUntil, until + "<amount:Amount> <cardtype:SoughtType> cards" + thenPut);
        g.rule("SoughtType", "<PermanentType>", "<SpellType>");
        effect(g, MagicRuleEventAction.ShuffleYourLibrary, "shuffle your library");
    }

    private static void search(final Grammar g) {
        g.rule("SearchedCard", "<An> <OneOfCards>");
        g.rule("ItOrThatCard", "it", "that card");
        g.rule("ThemOrThoseCards", "them", "those cards");
        g.rule("RevealThem", "reveal them", "reveal those cards");
        g.rule("RevealIt", "reveal it", "reveal that card");
        searchLibrary(g, "Effect", ", then", ". then");
        searchLibrary(g, "EffectInSteps", ". if you do ,");
        final String searchFor = "search your library for <card:SearchedCard> ";
        effect(g, MagicRuleEventAction.SearchLibraryToTopLibrary, searchFor + ", then <ShuffleAndPutOnTop>");
        effect(g, MagicRuleEventAction.SearchLibraryToTopLibrary, searchFor + ", <reveal:RevealIt> , then <ShuffleAndPutOnTop>");
        effect(g, MagicRuleEventAction.SearchLibraryToTopLibrary, searchFor + "and <reveal:RevealIt> . <ShuffleAndPutOnTop>");
        g.labelled("EffectInSteps", MagicRuleEventAction.SearchLibraryToTopLibrary,
            searchFor + "and <reveal:RevealIt> . if you do , <ShuffleAndPutOnTop>"
        );
        g.rule("ShuffleAndPutOnTop",
            "shuffle your library and put <TheCard> on top of it",
            "shuffle your library , then put <TheCard> on top of it"
        );
        g.rule("TheCard", "that card", "the card");

        for (final String and : new String[]{"and ", ", "}) {
            effect(g, MagicRuleEventAction.SearchLibraryToBattlefieldAlt,
                searchFor + and + "put <ItOrThatCard> onto the battlefield . then shuffle your library . <mods:Changes>"
            );
            effect(g, MagicRuleEventAction.SearchLibraryToBattlefieldAlt,
                searchFor + and + "put <ItOrThatCard> onto the battlefield , then shuffle your library . <mods:Changes>"
            );
        }
    }

    private static void searchLibrary(final Grammar g, final String name, final String... thens) {
        final String search = "search your library for <card:SearchedCard> ";
        for (final String then : thens) {
            final String shuffle = " " + then + " shuffle your library";
            for (final String and : new String[]{"and ", ", ", ", and "}) {
                final String put = and + "put <ItOrThatCard> into your hand" + shuffle;
                g.labelled(name, MagicRuleEventAction.SearchLibraryToHand, search + put);
                g.labelled(name, MagicRuleEventAction.SearchLibraryToHand, search + ", <reveal:RevealIt> " + put);
            }
            for (final String and : new String[]{"and ", ", "}) {
                final String put = and + "put <ItOrThatCard> onto the battlefield";
                g.labelled(name, MagicRuleEventAction.SearchLibraryToBattlefield, search + put + shuffle);
                g.labelled(name, MagicRuleEventAction.SearchLibraryToBattlefield, search + put + " <mods:TokenStatus>" + shuffle);
            }
            final String several = "search your library for up to <amount:AmountOrX> <card:Cards> ";
            for (final String and : new String[]{", ", ", and "}) {
                g.labelled(name, MagicRuleEventAction.SearchMultiLibraryToHand,
                    several + ", <RevealThem> " + and + "put them into your hand" + shuffle
                );
            }
            for (final String and : new String[]{", ", "and "}) {
                final String put = and + "put <ThemOrThoseCards> onto the battlefield";
                g.labelled(name, MagicRuleEventAction.SearchMultiLibraryToBattlefield, several + put + shuffle);
                g.labelled(name, MagicRuleEventAction.SearchMultiLibraryToBattlefield, several + put + " <mods:TokenStatus>" + shuffle);
            }
            if (then.startsWith(".")) {
                g.labelled(name, MagicRuleEventAction.SearchLibraryToGraveyard,
                    search + "and put <ItOrThatCard> into your graveyard" + shuffle
                );
            }
        }
    }

    private static void counterSpell(final Grammar g) {
        g.labelled("Countered", EffectBuilder.Target.RN, "<ThatSpell>");
        g.labelled("Countered", EffectBuilder.Target.SN, "<SN>");
        for (final String item : new String[]{"<Spell>", "<ControlledSpell>", "<SpellOrAbility>"}) {
            g.labelled("Countered", EffectBuilder.Target.CHOICE, "target " + item);
        }
        effect(g, MagicRuleEventAction.CounterSpell, "counter <items:Countered>");
        final String toExile = " . if that spell is countered this way , <exile:Exile> it instead of putting it into its owner's graveyard";
        g.rule("Exile", "exile");
        final String unless = "counter <items:Countered> unless its controller pays ";
        final List<String> payments = new ArrayList<>(Arrays.asList(CostGrammar.countedMana("cost")));
        payments.add("<cost:Mana>");
        for (final String payment : payments) {
            effect(g, MagicRuleEventAction.CounterUnless, unless + payment);
            effect(g, MagicRuleEventAction.CounterUnless, unless + payment + toExile);
        }
        effect(g, MagicRuleEventAction.CounterSpellToExile, "counter <items:Countered>" + toExile);

        effect(g, MagicRuleEventAction.CopySpell, "copy <choice:CopiedSpell> . you may choose new targets for the copy");
        effect(g, MagicRuleEventAction.CopySpell, "copy <choice:CopiedSpell> . you may choose new targets for that copy");
        g.rule("CopiedSpell", "target <Spell>", "target <ControlledSpell>");
    }

    private static void damage(final Grammar g) {
        effect(g, MagicRuleEventAction.DamageGroup, "<it:SelfOrThat> <Deal> <amount:AmountOrX> damage to <targets:Damaged>");

        final String deals = "<it:SelfOrThat> <Deal> ";
        effect(g, MagicRuleEventAction.DamageTwoGroup,
            deals + "<amount:AmountOrX> damage to <targets:Damaged> and <targets2:AlsoDamaged>"
        );
        effect(g, MagicRuleEventAction.DamageEqual, deals + "damage equal to <wordrun:Amounts> to <targets:DamagedOrBoth>");
        effect(g, MagicRuleEventAction.DamageEqualAlt, deals + "damage to <targets:DamagedOrBoth> equal to <wordrun:Amounts>");

        final String wouldDie = " creature would die this turn , exile it instead";
        final String damage = deals + "<amount:AmountOrX> damage to <targets:Damaged> . ";
        for (final String noregen : new String[]{"", "<noregen:NoRegenerationThisTurn> . "}) {
            effect(g, MagicRuleEventAction.DamageGroupExile, damage + noregen + "if <AThatOrThe>" + wouldDie);
            effect(g, MagicRuleEventAction.DamageGroupExile,
                damage + noregen + "if <AThatOrThe> creature <dealt:DealtThisWay> would die this turn , exile it instead"
            );
        }
        g.rule("NoRegenerationThisTurn", "that creature can't be regenerated this turn");
        g.rule("AThatOrThe", "a", "that", "the");
        g.rule("DealtThisWay", "dealt damage this way");

        for (final String additional : new String[]{"", "additional "}) {
            effect(g, MagicRuleEventAction.DamageTwoGroupAlt,
                deals + "<amount:AmountOrX> damage to <targets:Damaged> and <amount2:AmountOrX> " + additional + "damage to <targets2:AlsoDamaged>"
            );
        }
        effect(g, MagicRuleEventAction.DamageEqualX, deals + "x damage to <targets:DamagedOrBoth> " + TargetGrammar.WHERE_X);
    }

    private static void preventDamage(final Grammar g) {
        effect(g, MagicRuleEventAction.PreventNextDamage,
            "prevent the next <amount:AmountOrX> damage that would be dealt to <targets:DamagedOrBoth> this turn"
        );
        effect(g, MagicRuleEventAction.PreventAllDamageTo,
            "prevent all damage that would be dealt to <targets:DamagedOrBoth> this turn"
        );
        effect(g, MagicRuleEventAction.PreventAllCombatBy, "prevent all combat damage that would be dealt by <by:AffectedPermanents> this turn");
        effect(g, MagicRuleEventAction.PreventAllCombatBy, "prevent all combat damage that would be dealt this turn by <by:AffectedPermanents>");
        effect(g, MagicRuleEventAction.PreventAllCombatBy, "prevent all combat damage <by:AffectedPermanents> would deal this turn");

        effect(g, MagicRuleEventAction.PreventAllCombat, "prevent all combat damage that would be dealt this turn");
        effect(g, MagicRuleEventAction.PreventAllCombatTo, "prevent all combat damage that would be dealt to <targets:DamagedOrBoth> this turn");
        effect(g, MagicRuleEventAction.PreventAllCombatToBy,
            "prevent all combat damage that would be dealt to and dealt by <permanents:AffectedPermanents> this turn"
        );
        effect(g, MagicRuleEventAction.PreventAllDamageBy, "prevent all damage that would be dealt by <permanents:AffectedPermanents> this turn");
        effect(g, MagicRuleEventAction.PreventAllDamageBy, "prevent all damage that would be dealt this turn by <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.PreventAllDamageBy, "prevent all damage <permanents:AffectedPermanents> would deal this turn");
    }
}
