package magic.grammar;

import magic.model.event.MagicRuleEventAction;

/**
 * Grammar for what a spell or ability does, labelled with the action it stands for.
 * <p>
 * An effect may have a condition, and be optional or have a cost, no matter which action it is.
 * <p>
 * Only covers some of the actions. The parts of {@link AbilityGrammar} that end with an
 * effect do not look into it yet.
 * <p>
 * The text is that of MagicRuleEventAction.renameThisThat, in which RN stands for "that creature" or "that player".
 */
final class EffectGrammar {

    static final String START = "EffectSentence";

    private EffectGrammar() {}

    /** Adds "EffectSentence". Needs {@link StaticGrammar} for groups of permanents and amounts. */
    static void addTo(final Grammar g) {
        g.rule(START, "<main:WholeEffect>", "if <condition:Conditions> , <main:WholeEffect>");
        g.rule("WholeEffect", "<effect:EndedEffect>");
        g.labelled("WholeEffect", MagicRuleEventAction.OptionalEffect, "you may <effect:MayEffect>");
        g.labelled("WholeEffect", MagicRuleEventAction.MayPayEffect, "you may <cost:Cost> . if you do , <effect:EndedEffect>");
        g.labelled("WholeEffect", MagicRuleEventAction.MayPayPenalty, "you may <cost:Cost> . if you don't , <effect:EndedEffect>");
        g.labelled("WholeEffect", MagicRuleEventAction.MustPayEffect, "<cost:Cost> . if you do , <effect:EndedEffect>");
        g.labelled("WholeEffect", MagicRuleEventAction.MustPayPenalty, "<cost:Cost> . if you can't , <effect:EndedEffect>");
        g.labelled("WholeEffect", MagicRuleEventAction.UnlessYou, "<wordrun:UnendedEffect> unless you <cost:EndedCost>");
        g.rule("MayEffect", "<ended:EndedEffect>", "have <ended:EndedEffect>");
        g.rule("EndedEffect", "<action:Effect>", "<action:Effect> .", "<action:Effect> ,");
        g.rule("UnendedEffect", "<action:Effect>");
        g.rule("EndedCost", "<cost:Cost>", "<cost:Cost> .");
        players(g);
        permanents(g);
        targets(g);

        forPlayers(g, MagicRuleEventAction.Draw, "draw", "draws", "<what:CardsToDraw>");
        forPlayers(g, MagicRuleEventAction.GainLife, "gain", "gains", "<what:Life>");
        forPlayers(g, MagicRuleEventAction.LoseLife, "lose", "loses", "<what:Life>");
        amounts(g);

        g.terminal("Deal", CommonRules.words("deal", "deals"));
        effect(g, MagicRuleEventAction.DamageGroup, "<it:SelfOrThat> <Deal> <amount:AmountOrX> damage to <targets:Damaged>");

        effect(g, MagicRuleEventAction.Destroy, "destroy <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.Destroy, "destroy <permanents:AffectedPermanents> . <noregen:NoRegeneration>");
        g.rule("NoRegeneration", "they can't be regenerated", "it can't be regenerated", "that creature can't be regenerated");
        effect(g, MagicRuleEventAction.Tap, "tap <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.Untap, "untap <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.Regenerate, "regenerate <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.Bounce, "return <permanents:OtherPermanents> to <Hand>");
        effect(g, MagicRuleEventAction.ReturnPermOrSpell, "return sn to its owner's hand");
        g.rule("Hand", "its owner's hand", "their owner's hand", "their owners' hands", "your hand");

        pump(g);
        abilities(g);
        counters(g);
        discardAndSacrifice(g);
        tokens(g);
        cards(g);
        library(g);
        counterSpell(g);
        becomes(g);
        modal(g);
        chance(g);
        moreForPlayers(g);
        morePermanents(g);
        moreCards(g);
        moreDamage(g);
    }

    /** Cards in a graveyard or hand. */
    private static void cards(final Grammar g) {
        g.rule("CardWord", "<CardAdjective>", "permanent", "basic", "nonlegendary");
        g.rule("CardWords", "<CardWord>", "<CardWords> <CardWord>");
        g.rule("OneOfWords",
            "<CardWords>",
            "<CardWords> or <CardWords>",
            "<CardWords> , <CardWords> , or <CardWords>",
            "<CardWords> , <CardWords> , <CardWords> , or <CardWords>",
            "<CardWords> , <CardWords> , <CardWords> , <CardWords> or <CardWords>",
            "<NonPermanentType> , <NonPermanentType>"
        );
        g.rule("DescribedCard", "card", "card <CardQualifier>", "<OneOfWords> card", "<OneOfWords> card <CardQualifier>");
        g.rule("DescribedCards",
            "cards", "cards <CardQualifier>",
            "<CardWords> cards", "<CardWords> cards <CardQualifier>", "<CardWords> and <CardWords> cards"
        );
        g.rule("CardQualifier",
            "with converted mana cost <Number>",
            "with converted mana cost <Number> <Bound>",
            "with power <Number> <Bound>",
            "with <Keyword>",
            "with <Keyword> , <Keyword> , <Keyword> , or <Keyword>",
            "with a basic land type",
            "named <Name>"
        );

        g.labelled("GraveyardCards", EffectBuilder.Target.CHOICE, "<CardInGraveyard>");
        g.labelled("GraveyardCards", EffectBuilder.Target.GROUP, "<CardsInGraveyards>");
        g.labelled("ExiledCards", EffectBuilder.Target.CHOICE, "<CardInGraveyard>");
        g.labelled("ExiledCards", EffectBuilder.Target.CHOICE, "<An> <DescribedCard> from your hand");
        g.labelled("ExiledCards", EffectBuilder.Target.GROUP, "<CardsInGraveyards>");
        g.rule("CardInGraveyard", "target <DescribedCard> from <AGraveyard>", "another target <DescribedCard> from <AGraveyard>");
        g.rule("CardsInGraveyards", "all <DescribedCards> from <Graveyards>");
        g.rule("AGraveyard", "your graveyard", "a graveyard", "an opponent's graveyard");
        g.rule("Graveyards", "your graveyard", "all graveyards", "your opponents' graveyards");

        effect(g, MagicRuleEventAction.ExilePermOrSpell, "exile sn");
        effect(g, MagicRuleEventAction.ExilePermanents, "exile <permanents:OtherPermanents>");
        effect(g, MagicRuleEventAction.ExileCards, "exile <cards:ExiledCards>");

        effect(g, MagicRuleEventAction.RecoverSelf, "return sn from the graveyard to its owner's hand");
        effect(g, MagicRuleEventAction.RecoverCardSelf, "return sn from your graveyard to your hand");
        effect(g, MagicRuleEventAction.RecoverCards, "return <cards:GraveyardCards> to <Hand>");
        ontoBattlefield(g, MagicRuleEventAction.ReanimateCardSelf, "return sn from your graveyard to the battlefield");
        ontoBattlefield(g, MagicRuleEventAction.Reanimate, "return <cards:GraveyardCards> to the battlefield");
        g.rule("ReturnedStatus", "<TokenStatus>", "flipped");
        g.rule("StatusAndChanges", "<TokenStatus> . <Changes>");
        g.rule("Changes", "<ReturnedChange>", "<Changes> . <ReturnedChange>");
        g.rule("ReturnedChange",
            "<TokenEnd>",
            "it gains haste",
            "that token gains haste",
            "that token has haste",
            "at the beginning of your next end step , exile it",
            "it is black and is a nightmare in addition to its other creature types",
            "it gains haste until end of turn",
            "that creature gains haste until end of turn",
            "it is a black zombie in addition to its other colors and types",
            "that creature is a black zombie in addition to its other colors and types",
            "if it would leave the battlefield , exile it instead of putting it anywhere else",
            "if that creature would leave the battlefield , exile it instead of putting it anywhere else"
        );
    }

    private static void ontoBattlefield(final Grammar g, final MagicRuleEventAction action, final String alternative) {
        effect(g, action, alternative);
        effect(g, action, alternative + " <mods:ReturnedStatus>");
        effect(g, action, alternative + " . <mods:Changes>");
        effect(g, action, alternative + " <mods:StatusAndChanges>");
    }

    private static void library(final Grammar g) {
        forPlayers(g, MagicRuleEventAction.Mill, "put", "puts", "<what:Milled>");
        g.rule("Milled",
            "the top card of <LibraryOwners> library into <LibraryOwners> graveyard",
            "the top <amount:AmountOrX> cards of <LibraryOwners> library into <LibraryOwners> graveyard"
        );
        g.rule("LibraryOwners", "your", "his or her");

        g.rule("SearchedCard", "<An> <DescribedCard>", "<An> <DescribedCard> or <An> <DescribedCard>");
        g.rule("ItOrThatCard", "it", "that card");
        g.rule("ThemOrThoseCards", "them", "those cards");
        g.rule("RevealThem", "reveal them", "reveal those cards");
        g.rule("RevealIt", "reveal it", "reveal that card");
        search(g, "Effect", ", then", ". then");
        // cannot follow a cost, as it would not be clear what "if you do" refers to
        search(g, "EffectInSteps", ". if you do ,");
        g.rule("MayEffect", "<ended:EndedSteps>");
        g.rule("WholeEffect", "<effect:EndedSteps>");
        g.rule("EndedSteps", "<action:EffectInSteps>", "<action:EffectInSteps> .");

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
    }

    private static void search(final Grammar g, final String name, final String... thens) {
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
            final String several = "search your library for up to <amount:AmountOrX> <card:DescribedCards> ";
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
        g.labelled("Countered", EffectBuilder.Target.RN, "rn");
        g.labelled("Countered", EffectBuilder.Target.SN, "sn");
        g.labelled("Countered", EffectBuilder.Target.CHOICE, "target <CounteredItem>");
        effect(g, MagicRuleEventAction.CounterSpell, "counter <items:Countered>");
        effect(g, MagicRuleEventAction.CounterUnless, "counter <items:Countered> unless its controller pays <cost:Mana>");
        g.rule("CounteredItem",
            "<DescribedSpell>",
            "<DescribedSpell> <CounteredQualifier>",
            "activated ability",
            "activated or triggered ability",
            "activated or triggered ability you don't control",
            "spell , activated ability , or triggered ability"
        );
        g.rule("DescribedSpell", "spell", "<OneOfWords> spell");
        g.rule("CounteredQualifier",
            "you don't control",
            "with converted mana cost <Number>",
            "with converted mana cost <Number> <Bound>",
            "with {x} in its mana cost",
            "that targets <An> <Permanent>",
            "that targets a player",
            "that targets you or a permanent you control"
        );
    }

    private static void becomes(final Grammar g) {
        g.terminal("Become", CommonRules.words("become", "becomes"));
        for (final String abilities : new String[]{"", " with <ability:GainedAbilities>", " and gains <ability:GainedAbilities>"}) {
            g.rule("NewForm",
                "<all:TokenColors>" + abilities,
                "<An> <all:NewKind>" + abilities,
                "<An> <pt:BasePT> <all:NewKind>" + abilities,
                "<An> <legendary:Legendary> <pt:BasePT> <all:NewKind>" + abilities,
                "<An> <all:NewKind> with base power and toughness <pt2:BasePT>" + abilities,
                "<all:NewKinds>" + abilities,
                "<pt:BasePT> <all:NewKinds>" + abilities
            );
            g.rule("BasePowerAndToughness", "base power and toughness <pt2:BasePT>" + abilities);
        }
        g.rule("Legendary", "legendary");
        g.rule("NewKind", "<UncoloredKind>", "<NewColors> <UncoloredKind>");
        g.rule("NewKinds", "<PluralKind>", "<NewColors> <PluralKind>");
        g.rule("NewColors", "<Color>", "<Color> and <Color>");
        g.rule("UncoloredKind", "<NewTypes>", "<TokenSubTypes>", "<TokenSubTypes> <NewTypes>");
        g.rule("NewTypes", "<TokenTypes>", "enchantment");
        g.rule("PluralKind", "creatures", "artifact creatures");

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
        g.rule("InAddition", "in addition to its other types", "in addition to its other colors", "in addition to its other creature types");
    }

    /** Each mode is an effect of its own, but cannot be modal itself. */
    private static void modal(final Grammar g) {
        g.rule(START, "<main:ModalEffect>", "if <condition:Conditions> , <main:ModalEffect>");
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

    private static void pump(final Grammar g) {
        // either increases, decreases, or some of both
        g.terminal("Increase", Terminal.token(s -> s.matches("\\+[0-9x]+/\\+[0-9x]+"), "+1/+1", "+3/+0", "+x/+x", "+x/+0"));
        g.terminal("Decrease", Terminal.token(s -> s.matches("-[0-9x]+/-[0-9x]+"), "-1/-1", "-2/-0", "-x/-x"));
        g.terminal("Mixed", Terminal.token(s -> s.matches("\\+[0-9x]+/-[0-9x]+|-[0-9x]+/\\+[0-9x]+"), "+2/-2", "-1/+1", "+x/-x"));
        pump(g, MagicRuleEventAction.Pump, "<pt:Increase>");
        pump(g, MagicRuleEventAction.Weaken, "<pt:Decrease>");
        pump(g, MagicRuleEventAction.ModPT, "<pt:Mixed>");
        effect(g, MagicRuleEventAction.PumpGain, "<it:AffectedPermanents> <Get> <pt:Increase> and <Gain> <ability:GainedAbilities> until end of turn");
        effect(g, MagicRuleEventAction.ModPTGain, "<it:AffectedPermanents> <Get> <pt:Decrease> and gains <ability:GainedAbilities> until end of turn");
        effect(g, MagicRuleEventAction.ModPTGain, "<it:AffectedPermanents> <Get> <pt:Mixed> and gains <ability:GainedAbilities> until end of turn");
        g.rule("Multiplier", "for each <wordrun:Counted>", ", where x is <wordrun:Amounts>");
    }

    private static void pump(final Grammar g, final MagicRuleEventAction action, final String pt) {
        final String gets = "<it:AffectedPermanents> <Get> " + pt + " until end of turn";
        effect(g, action, gets);
        effect(g, action, gets + " <times:Multiplier>");
        effect(g, action, "<it:AffectedPermanents> <Get> an additional " + pt + " until end of turn");
        final String gainsAndGets = "<it:AffectedPermanents> <Gain> <ability:GainedAbilities> and <Get> " + pt + " until end of turn";
        effect(g, action, gainsAndGets);
        effect(g, action, gainsAndGets + " <times:Multiplier>");
    }

    private static void abilities(final Grammar g) {
        g.terminal("Gain", CommonRules.words("gain", "gains"));
        g.rule("GainedAbilities", "<GivenAbility>", "<GainedAbilities> <Separator> <GivenAbility>");
        effect(g, MagicRuleEventAction.GainAbility, "<it:AffectedPermanents> <Gain> <ability:GainedAbilities>");
        effect(g, MagicRuleEventAction.GainAbility, "<it:AffectedPermanents> <Gain> <ability:GainedAbilities> <ueot:UntilEndOfTurn>");
        g.rule("UntilEndOfTurn", "until end of turn");

        effect(g, MagicRuleEventAction.GainAbilityCan, "<it:AffectedPermanents> <ability:CombatLimitation> this turn");
        effect(g, MagicRuleEventAction.GainAbilityCan, "<it:AffectedPermanents> <ability:LimitationThisTurn>");
        g.rule("LimitationThisTurn",
            "attack this turn if able",
            "attacks this turn if able",
            "can attack this turn as though it didn't have defender"
        );
    }

    private static void counters(final Grammar g) {
        effect(g, MagicRuleEventAction.PutCounter, "put <amount:An> <word1:CounterType> counter on <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.PutCounter, "put <amount:AmountOrX> <word1:CounterType> counters on <permanents:AffectedPermanents>");
    }

    private static void discardAndSacrifice(final Grammar g) {
        forPlayers(g, MagicRuleEventAction.Discard, "discard", "discards", "<what:Discarded>");
        g.rule("Discarded",
            "<amount:An> card",
            "<amount:An> card <random:AtRandom>",
            "<amount:An> card for each <wordrun:Counted>",
            "<amount:AmountOrX> cards",
            "<amount:AmountOrX> cards <random:AtRandom>",
            "<amount:AmountOrX> cards for each <wordrun:Counted>",
            "<amount:AmountOrX> cards , where x is <wordrun:Amounts>"
        );
        g.rule("AtRandom", "at random");

        effect(g, MagicRuleEventAction.SacrificeSelf, "sacrifice sn");
        effect(g, MagicRuleEventAction.SacrificeSelf, "its controller sacrifices sn");
        effect(g, MagicRuleEventAction.SacrificeChosen, "sacrifice <what:OnlyIt>");
        g.rule("OnlyIt", "<wordrun:JustIt>");
        g.rule("JustIt", "it");
        forPlayers(g, MagicRuleEventAction.SacrificeChosen, "sacrifice", "sacrifices", "<what:Sacrificed>");
        g.rule("Sacrificed",
            "<amount:An> <wordrun:BarePermanent>",
            "<amount:An> <wordrun:OneOfThreeTypes>",
            "<another:Another> <wordrun:BarePermanent>",
            "<amount:Amount> <wordrun:BarePermanents>"
        );
        g.rule("OneOfThreeTypes", "<Type> , <Type> , or <Type>");
    }

    private static void tokens(final Grammar g) {
        forPlayers(g, MagicRuleEventAction.CreateTokens, "create", "creates", "<what:CreatedTokens>");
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
            "exile <TheTokens> at the beginning of the next end step",
            "exile it at the beginning of your next end step",
            "exile <TheToken> at end of combat",
            "sacrifice <TheTokens> at the beginning of the next end step",
            "sacrifice <TheToken> at end of combat",
            "destroy <TheTokens> at the beginning of the next end step"
        );
        g.rule("TheToken", "it", "that token", "the token");
        g.rule("TheTokens", "it", "them", "that token", "those tokens");

        // the whole description is the name of the card script of the token
        g.rule("NewToken", "<TokenLook> token", "<TokenLook> token <TokenDetails>");
        g.rule("NewTokens", "<TokenLook> tokens", "<TokenLook> tokens <TokenDetails>");
        g.rule("TokenLook", "<TokenBody>", "legendary <TokenBody>");
        g.rule("TokenBody", "<TokenKind>", "<BasePT> <TokenKind>");
        g.terminal("BasePT", Terminal.token(s -> s.matches("[0-9]+/[0-9]+"), "1/1", "2/2", "0/1", "5/5"));
        g.rule("TokenKind", "<TokenColors> <TokenTypes>", "<TokenColors> <TokenSubTypes> <TokenTypes>");
        g.rule("TokenColors", "colorless", "<Color>", "<Color> and <Color>", "<Color> , <Color> , and <Color>");
        g.rule("TokenSubTypes", "<SubType>", "<TokenSubTypes> <SubType>");
        g.rule("TokenTypes", "creature", "artifact", "artifact creature", "enchantment creature", "enchantment artifact creature");
        g.rule("TokenDetails", "with <TokenAbilities>", "named <Name>", "with <TokenAbilities> named <Name>");
        g.rule("TokenAbilities", "<Listed>", "<TokenAbilities> <Separator> <Listed>");
    }

    private static void effect(final Grammar g, final MagicRuleEventAction action, final String alternative) {
        g.labelled("Effect", action, alternative);
    }

    /** What you do is also written without "you". */
    private static void forPlayers(final Grammar g, final MagicRuleEventAction action, final String you, final String player, final String what) {
        effect(g, action, you + " " + what);
        // either form of the verb is used after "have", as in "you may have target player lose 1 life"
        g.rule(action + "Verb", you, player);
        effect(g, action, "<players:AffectedPlayers> <" + action + "Verb> " + what);
    }

    /** Labelled with the argument that stands for this kind of player. */
    private static void players(final Grammar g) {
        g.labelled("AffectedPlayers", EffectBuilder.Target.RN, "rn");
        g.labelled("AffectedPlayers", EffectBuilder.Target.PN, "you");
        g.labelled("AffectedPlayers", EffectBuilder.Target.PN, "pn");
        g.labelled("AffectedPlayers", EffectBuilder.Target.RNC, "rn's controller");
        g.labelled("AffectedPlayers", EffectBuilder.Target.TNC, "<TargetsController>");
        g.labelled("AffectedPlayers", EffectBuilder.Target.CHOICE, "<TargetPlayer>");
        // a rider that refers to the target, see MagicRuleEventAction.getRider
        g.labelled("AffectedPlayers", EffectBuilder.Target.CHOICE, "target permanent");
        g.labelled("AffectedPlayers", EffectBuilder.Target.GROUP, "<EachPlayer>");
        g.rule("TargetsController", "its controller", "that <Thing> controller", "its controller or that player");
        g.terminal("Thing", CommonRules.words("creature's", "permanent's", "artifact's", "land's", "enchantment's", "spell's"));
        g.rule("TargetPlayer", "target player", "target opponent", "target player who lost life this turn");
        g.rule("EachPlayer", "each player", "each opponent", "each other player", "defending player");
    }

    private static void permanents(final Grammar g) {
        otherPermanents(g, "AffectedPermanents");
        g.labelled("AffectedPermanents", EffectBuilder.Target.SN, "sn");
        // returning or exiling itself is an action of its own, as it may still be a spell
        otherPermanents(g, "OtherPermanents");
        g.labelled("OtherPermanents", EffectBuilder.Target.CHOICE, "<APermanent>");
        g.rule("TargetWho", "target player", "target opponent");

        g.rule("TargetPermanent", "target <Targeted>", "another target <Targeted>");
        g.rule("Targeted",
            "<Permanent>",
            "<Type> , <Type> , or <Type>",
            "<Type> , <Type> , or <Type> <Control>",
            "<Type> , <Type> , <Type> , or <Type>",
            "<Type> , tapped <Type> , or tapped <Type>",
            "<PermanentCores> <TargetQualifier>",
            "<PermanentCores> defending player controls <PermanentQualifier>",
            "<PermanentCores> you both own and control",
            "1/1 <PermanentCore>",
            "nonattacking , nonblocking <PermanentHead>",
            "<NonAdjective> , <NonAdjective> <PermanentHead>",
            "<NonAdjective> , <NonAdjective> , <NonAdjective> <PermanentHead>"
        );
        g.rule("Type", "<PermanentType>", "<SubType>");
        g.rule("TargetQualifier",
            "defending player controls",
            "blocking sn",
            "blocking it",
            "blocking or blocked by sn",
            "that's attacking or blocking",
            "attached to a creature",
            "that was dealt damage this turn",
            "that has <An> <CounterType> counter on it",
            "that isn't enchanted",
            "that's one or more colors",
            "with a counter on it",
            "with power less than sn's power",
            "with power less than or equal to sn's power",
            "you own",
            "you own or control",
            "with converted mana cost <Number>",
            "with power or toughness <Number> <Bound>"
        );
        g.rule("AllPermanents", "<Group>", "<OtherGroup>", "all other <SomeOfGroup>");
        g.rule("OtherGroup",
            "it",
            "<Attached>",
            "all <BarePermanents> blocked by sn",
            "all <BarePermanents> blocking sn",
            "all <BarePermanents> you own",
            "<Every> defending player controls",
            "<BarePermanents> defending player controls",
            "<Every> on the battlefield",
            "each <BarePermanent> blocking or blocked by sn",
            "each 1/1 <PermanentCores> <Control>",
            "<Every> blocking it",
            "each <PermanentCores> that isn't enchanted"
        );
        g.rule("Every", "all <BarePermanents>", "each <BarePermanent>");
    }

    private static void otherPermanents(final Grammar g, final String name) {
        g.labelled(name, EffectBuilder.Target.RN, "rn");
        g.labelled(name, EffectBuilder.Target.CHOICE, "<TargetPermanent>");
        g.labelled(name, EffectBuilder.Target.GROUP, "<AllPermanents>");
        g.labelled(name, EffectBuilder.Target.TPGROUP, "<BarePermanents> <tpchoice:TargetWho> controls");
        g.labelled(name, EffectBuilder.Target.TPGROUP, "<Every> <tpchoice:TargetWho> controls");
        g.labelled(name, EffectBuilder.Target.TPGROUP, "all <BarePermanents> and <BarePermanents> <tpchoice:TargetWho> controls");
    }

    private static void targets(final Grammar g) {
        g.labelled("SelfOrThat", EffectBuilder.Target.SN, "sn");
        g.labelled("SelfOrThat", EffectBuilder.Target.RN, "rn");

        damaged(g, "Damaged");
        // damage to one group and another is an action of its own
        g.labelled("Damaged", EffectBuilder.Target.GROUP1, "each <EachOfGroup>");
        g.labelled("Damaged", EffectBuilder.Target.GROUP1, "each other <EachOfGroup>");

        damaged(g, "DamagedOrBoth");
        g.labelled("DamagedOrBoth", EffectBuilder.Target.GROUP1, "<Group>");
        g.labelled("DamagedOrBoth", EffectBuilder.Target.GROUP1, "each creature and each player");

        g.labelled("AlsoDamaged", EffectBuilder.Target.RN2, "rn");
        g.labelled("AlsoDamaged", EffectBuilder.Target.SN2, "sn");
        g.labelled("AlsoDamaged", EffectBuilder.Target.PN2, "you");
        g.labelled("AlsoDamaged", EffectBuilder.Target.TNC2, "<TargetsController>");
        g.labelled("AlsoDamaged", EffectBuilder.Target.GROUP2, "<EachPlayer>");
        g.labelled("AlsoDamaged", EffectBuilder.Target.GROUP2, "each <EachOfGroup>");
        g.labelled("AlsoDamaged", EffectBuilder.Target.GROUP2, "each other <EachOfGroup>");
        g.rule("PlayerOrPermanent",
            "target creature or player",
            "target <SubType> creature or player",
            "another target creature or player",
            "target player or planeswalker",
            "target opponent or planeswalker"
        );
    }

    /** The same arguments as for players and permanents, but with other names. */
    private static void damaged(final Grammar g, final String name) {
        g.labelled(name, EffectBuilder.Target.RN1, "rn");
        g.labelled(name, EffectBuilder.Target.SN1, "sn");
        g.labelled(name, EffectBuilder.Target.PN1, "you");
        g.labelled(name, EffectBuilder.Target.RNC1, "rn's controller");
        g.labelled(name, EffectBuilder.Target.TNC1, "<TargetsController>");
        g.labelled(name, EffectBuilder.Target.CHOICE, "<TargetPlayer>");
        g.labelled(name, EffectBuilder.Target.CHOICE, "<TargetPermanent>");
        g.labelled(name, EffectBuilder.Target.CHOICE, "<PlayerOrPermanent>");
        g.labelled(name, EffectBuilder.Target.GROUP1, "<EachPlayer>");
        g.labelled(name, EffectBuilder.Target.GROUP1, "<OtherGroup>");
    }

    private static void amounts(final Grammar g) {
        g.rule("CardsToDraw",
            "<amount:An> card",
            "<amount:An> additional card",
            "<amount:An> card for each <wordrun:Counted>",
            "<amount:AmountOrX> cards",
            "<amount:AmountOrX> additional cards",
            "<amount:AmountOrX> cards for each <wordrun:Counted>",
            "<amount:AmountOrX> cards , where x is <wordrun:Amounts>",
            "cards equal to <wordrun:Amounts>"
        );
        g.rule("Life",
            "<amount:AmountOrX> life",
            "<amount:AmountOrX> life for each <wordrun:Counted>",
            "<amount:AmountOrX> life , where x is <wordrun:Amounts>",
            "life equal to <wordrun:Amounts>"
        );
    }

    private static void moreDamage(final Grammar g) {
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

        effect(g, MagicRuleEventAction.PreventNextDamage,
            "prevent the next <amount:AmountOrX> damage that would be dealt to <targets:DamagedOrBoth> this turn"
        );
        effect(g, MagicRuleEventAction.PreventAllDamageTo,
            "prevent all damage that would be dealt to <targets:DamagedOrBoth> this turn"
        );
        effect(g, MagicRuleEventAction.PreventAllCombatBy, "prevent all combat damage that would be dealt by <by:AffectedPermanents> this turn");
        effect(g, MagicRuleEventAction.PreventAllCombatBy, "prevent all combat damage that would be dealt this turn by <by:AffectedPermanents>");
        effect(g, MagicRuleEventAction.PreventAllCombatBy, "prevent all combat damage <by:AffectedPermanents> would deal this turn");
    }

    private static void moreForPlayers(final Grammar g) {
        effect(g, MagicRuleEventAction.DrainLife, "<players:AffectedPlayers> <LoseLifeVerb> <drained:LostAndGained>");
        g.rule("LostAndGained",
            "<amount:AmountOrX> life and you gain <amount2:AmountOrX> life",
            "<amount:AmountOrX> life and you gain <amount2:AmountOrX> life <times:Multiplier>"
        );

        effect(g, MagicRuleEventAction.DrawLosePlayers, "<players:AffectedPlayers> <DrawVerb> <drawn:DrawnAndLost>");
        forPlayers(g, MagicRuleEventAction.DrawDiscard, "draw", "draws", "<what:DrawnThenDiscarded>");
        for (final String drawn : new String[]{"<amount:An> card", "<amount:AmountOrX> cards"}) {
            for (final String lost : new String[]{" and <LoseLifeVerb> ", " and you lose "}) {
                g.rule("DrawnAndLost",
                    drawn + lost + "<amount2:AmountOrX> life",
                    drawn + lost + "<amount2:AmountOrX> life <times:Multiplier>"
                );
            }
            for (final String discarded : new String[]{"<amount2:An> card", "<amount2:AmountOrX> cards"}) {
                g.rule("DrawnThenDiscarded",
                    drawn + " , then <DiscardVerb> " + discarded,
                    drawn + " , then <DiscardVerb> " + discarded + " <random:AtRandom>"
                );
                g.rule("DrawnToDiscard", drawn + " . if you do , discard " + discarded);
            }
        }
        g.labelled("EffectInSteps", MagicRuleEventAction.DrawDiscard, "draw <what:DrawnToDiscard>");
        effect(g, MagicRuleEventAction.DrawSelfNextUpkeep, "draw a card at the beginning of the next turn's upkeep");
        effect(g, MagicRuleEventAction.DrawSelfNextUpkeep, "you draw a card at the beginning of the next turn's upkeep");

        forPlayers(g, MagicRuleEventAction.DiscardHand, "discard", "discards", "<what:WholeHand>");
        g.rule("WholeHand", "your hand", "his or her hand", "their hand");
        forPlayers(g, MagicRuleEventAction.Energy, "get", "gets", "<what:EnergyCounters>");
        g.rule("EnergyCounters", "<energy:Energy>", "<energy:Energy> <times:Multiplier>");
        effect(g, MagicRuleEventAction.Emblem, "<players:AffectedPlayers> <Get> an emblem with <any:EmblemAbilities>");
        g.rule("EmblemAbilities", "<Quoted>", "<Quoted> and <Quoted>");

        effect(g, MagicRuleEventAction.Scry1, "scry 1");
        effect(g, MagicRuleEventAction.Rebound, "rebound");
        effect(g, MagicRuleEventAction.Investigate, "investigate");
        effect(g, MagicRuleEventAction.Bolster, "bolster <amount:AmountOrX>");
    }

    private static void morePermanents(final Grammar g) {
        g.labelled("ItselfOnly", EffectBuilder.Target.SN, "sn");
        effect(g, MagicRuleEventAction.GainControl, "gain control of <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.GainControl, "gain control of <permanents:AffectedPermanents> <ueot:UntilEndOfTurn>");
        g.terminal("Lose", CommonRules.words("lose", "loses"));
        effect(g, MagicRuleEventAction.LoseAbility, "<it:AffectedPermanents> <Lose> <ability:GainedAbilities>");
        effect(g, MagicRuleEventAction.LoseAbility, "<it:AffectedPermanents> <Lose> <ability:GainedAbilities> <ueot:UntilEndOfTurn>");
        effect(g, MagicRuleEventAction.GainAbilityAlt, "<ueot:UntilEndOfTurn> , <it:AffectedPermanents> <Gain> <ability:GainedAbilities>");
        effect(g, MagicRuleEventAction.Transform, "transform <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.TapOrUntapChosen, "tap or untap <choice:TargetPermanent>");
        effect(g, MagicRuleEventAction.RemoveCounter, "remove <amount:An> <word1:CounterType> counter from <permanents:AffectedPermanents>");
        effect(g, MagicRuleEventAction.RemoveCounter,
            "remove <amount:AmountOrX> <word1:CounterType> counters from <permanents:AffectedPermanents>"
        );

        for (final String it : new String[]{"and it", ". it", ". rn", ". those creatures", ". that <UntappedThing>"}) {
            effect(g, MagicRuleEventAction.TapParalyze,
                "tap <permanents:AffectedPermanents> " + it + " <DoesNot> untap during <ControllersNextUntapStep>"
            );
        }
        g.terminal("UntappedThing", CommonRules.words("creature", "land", "artifact", "permanent"));
        g.terminal("DoesNot", CommonRules.words("doesn't", "don't"));
        g.rule("ControllersNextUntapStep",
            "its controller's next untap step", "their controller's next untap step", "their controllers' next untap steps"
        );

        for (final String permanents : new String[]{"<permanents:OtherPermanents>", "<permanents:ItselfOnly>"}) {
            effect(g, MagicRuleEventAction.BounceLibTop, "put " + permanents + " on top of <OwnersLibrary>");
        }
        g.rule("OwnersLibrary", "its owner's library", "his or her library", "their owners' libraries");
        effect(g, MagicRuleEventAction.SacrificeEndStep,
            "sacrifice <permanents:AffectedPermanents> at the beginning of the next end step"
        );
        effect(g, MagicRuleEventAction.SacrificeEndStep,
            "its controller sacrifices <permanents:AffectedPermanents> at the beginning of the next end step"
        );
        effect(g, MagicRuleEventAction.ExilePermanentsUntilLeaves, "exile <permanents:OtherPermanents> until sn leaves the battlefield");
        for (final String then : new String[]{" . ", " . if you do , "}) {
            effect(g, MagicRuleEventAction.FlickerEndStep,
                "exile <permanents:AffectedPermanents>" + then
                    + "return <ExiledBefore> to the battlefield under <OwnersOf> control at the beginning of the next end step"
            );
        }
        g.rule("ExiledBefore", "that card", "those cards", "the exiled card", "the exiled cards", "it", "sn");
        g.rule("OwnersOf", "its owner's", "their owner's", "their owners'");

        for (final String create : new String[]{"create", "you create"}) {
            final String copy = create + " a token that's a copy of <permanents:AffectedPermanents>";
            effect(g, MagicRuleEventAction.CreateTokenCopy, copy);
            effect(g, MagicRuleEventAction.CreateTokenCopy, copy + " and that's <mods:TokenStatus>");
            effect(g, MagicRuleEventAction.CreateTokenCopy, copy + " and that's <mods:StatusAndChanges>");
            effect(g, MagicRuleEventAction.CreateTokenCopy, copy + " . <mods:Changes>");
        }
    }

    private static void moreCards(final Grammar g) {
        ontoBattlefield(g, MagicRuleEventAction.FromHandToBattlefield, "put <card:CardFromHand> onto the battlefield");
        g.rule("CardFromHand", "<An> <DescribedCard> from your hand");
        ontoBattlefield(g, MagicRuleEventAction.Reanimate2, "put <cards:GraveyardCards> onto the battlefield under your control");

        final String reveal = "reveal the top <amount:AmountOrX> cards of your library . "
            + "put all <wordrun:DescribedCards> revealed this way into your hand and the rest ";
        effect(g, MagicRuleEventAction.RevealToHand, reveal + "<graveyard:IntoGraveyard>");
        effect(g, MagicRuleEventAction.RevealToHand, reveal + "<bottom:OnBottom>");
        g.rule("IntoGraveyard", "into your graveyard");
        g.rule("OnBottom", "on the bottom of your library in any order");
        for (final String then : new String[]{"", "then "}) {
            effect(g, MagicRuleEventAction.TutorTopReveal,
                "look at the top <amount:AmountOrX> cards of your library . "
                    + "you may reveal <An> <wordrun:DescribedCard> from among them and put it into your hand . "
                    + then + "put the rest <OnBottom>"
            );
        }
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
}
