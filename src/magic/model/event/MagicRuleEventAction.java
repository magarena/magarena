package magic.model.event;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import magic.data.CardDefinitions;
import magic.data.EnglishPlural;
import magic.grammar.RulesText;
import magic.model.ARG;
import magic.model.MagicAbility;
import magic.model.MagicAbilityList;
import magic.model.MagicAmount;
import magic.model.MagicAmountFactory;
import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicCardList;
import magic.model.MagicCounterType;
import magic.model.MagicDamage;
import magic.model.MagicGame;
import magic.model.MagicLocationType;
import magic.model.MagicManaCost;
import magic.model.MagicMessage;
import magic.model.MagicPermanent;
import magic.model.MagicPermanentList;
import magic.model.MagicPermanentState;
import magic.model.MagicPlayer;
import magic.model.MagicPlayerState;
import magic.model.MagicSource;
import magic.model.MagicType;
import magic.model.RuleMatch;
import magic.model.action.AddStaticAction;
import magic.model.action.AddTriggerAction;
import magic.model.action.AddTurnTriggerAction;
import magic.model.action.AttachAction;
import magic.model.action.BecomeMonarchAction;
import magic.model.action.CastCardAction;
import magic.model.action.ChangeCardDestinationAction;
import magic.model.action.ChangeCountersAction;
import magic.model.action.ChangeExtraTurnsAction;
import magic.model.action.ChangeLifeAction;
import magic.model.action.ChangePlayerStateAction;
import magic.model.action.ChangeStateAction;
import magic.model.action.ChangeTurnPTAction;
import magic.model.action.CipherAction;
import magic.model.action.CopyCardOnStackAction;
import magic.model.action.CounterItemOnStackAction;
import magic.model.action.DealDamageAction;
import magic.model.action.DestroyAction;
import magic.model.action.DetainAction;
import magic.model.action.DrawAction;
import magic.model.action.ExileLinkAction;
import magic.model.action.ExileUntilEndOfTurnAction;
import magic.model.action.FlipAction;
import magic.model.action.GainAbilityAction;
import magic.model.action.GainControlAction;
import magic.model.action.GoadAction;
import magic.model.action.LoseAbilityAction;
import magic.model.action.LoseGameAction;
import magic.model.action.MagicPermanentAction;
import magic.model.action.MagicPlayMod;
import magic.model.action.ManifestAction;
import magic.model.action.MillLibraryAction;
import magic.model.action.MillLibraryUntilAction;
import magic.model.action.PlayTokenAction;
import magic.model.action.PreventDamageAction;
import magic.model.action.PutOntoBattlefieldAction;
import magic.model.action.ReanimateAction;
import magic.model.action.RegenerateAction;
import magic.model.action.RemoveFromCombatAction;
import magic.model.action.RemoveFromPlayAction;
import magic.model.action.RevealAction;
import magic.model.action.SacrificeAction;
import magic.model.action.ShiftCardAction;
import magic.model.action.ShuffleLibraryAction;
import magic.model.action.TapAction;
import magic.model.action.TransformAction;
import magic.model.action.TurnFaceDownAction;
import magic.model.action.TurnFaceUpAction;
import magic.model.action.UntapAction;
import magic.model.choice.MagicChoice;
import magic.model.choice.MagicChoiceFactory;
import magic.model.choice.MagicColorChoice;
import magic.model.choice.MagicFromCardFilterChoice;
import magic.model.choice.MagicMayChoice;
import magic.model.choice.MagicOrChoice;
import magic.model.choice.MagicPayManaCostChoice;
import magic.model.choice.MagicTargetChoice;
import magic.model.condition.MagicArtificialCondition;
import magic.model.condition.MagicCondition;
import magic.model.condition.MagicConditionFactory;
import magic.model.mstatic.MagicLayer;
import magic.model.mstatic.MagicStatic;
import magic.model.stack.MagicCardOnStack;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicBounceTargetPicker;
import magic.model.target.MagicDamageTargetPicker;
import magic.model.target.MagicDeathtouchTargetPicker;
import magic.model.target.MagicDefaultPermanentTargetPicker;
import magic.model.target.MagicDefaultTargetPicker;
import magic.model.target.MagicDestroyTargetPicker;
import magic.model.target.MagicExileTargetPicker;
import magic.model.target.MagicFirstStrikeTargetPicker;
import magic.model.target.MagicFlyingTargetPicker;
import magic.model.target.MagicGraveyardTargetPicker;
import magic.model.target.MagicHasteTargetPicker;
import magic.model.target.MagicIndestructibleTargetPicker;
import magic.model.target.MagicLifelinkTargetPicker;
import magic.model.target.MagicLoseAbilityTargetPicker;
import magic.model.target.MagicMustAttackTargetPicker;
import magic.model.target.MagicNoCombatTargetPicker;
import magic.model.target.MagicOtherPermanentTargetFilter;
import magic.model.target.MagicPreventTargetPicker;
import magic.model.target.MagicPumpTargetPicker;
import magic.model.target.MagicRegenerateTargetPicker;
import magic.model.target.MagicTapTargetPicker;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.target.MagicTargetHint;
import magic.model.target.MagicTargetPicker;
import magic.model.target.MagicTrampleTargetPicker;
import magic.model.target.MagicUnblockableTargetPicker;
import magic.model.target.MagicWeakenTargetPicker;
import magic.model.trigger.AtEndOfCombatTrigger;
import magic.model.trigger.AtEndOfTurnTrigger;
import magic.model.trigger.AtUpkeepTrigger;
import magic.model.trigger.AtYourUpkeepTrigger;
import magic.model.trigger.CantBlockTrigger;
import magic.model.trigger.PreventDamageTrigger;
import magic.model.trigger.ReboundTrigger;
import magic.model.trigger.ThisLeavesBattlefieldTrigger;

public enum MagicRuleEventAction {
    UnlessYou(
        ARG.WORDRUN + " unless you " + ARG.COST
    ) {
        @Override
        public String getEffect(final RuleMatch matcher) {
            return ARG.wordrun(matcher);
        }
        @Override
        public String getCost(final RuleMatch matcher) {
            return ARG.cost(matcher);
        }
        @Override
        public boolean isOptional() {
            return true;
        }
        @Override
        public boolean isPenalty() {
            return true;
        }
        @Override
        public String getEventDesc(final RuleMatch matcher, final String playerRule, final String contextRule) {
            return "PN may$ " + mayTense(personalize(getCost(matcher))) + " If PN doesn't, " + contextRule + ".";
        }
        @Override
        public MagicChoiceFactory getChoiceFactory(final RuleMatch matcher, final MagicChoice choice, final MagicMatchedCostEvent cost) {
            // penalty effect cannot have a choice as MagicMayChoice only prompts for choice in "Yes" case
            if (choice.isValid()) {
                throw new RuntimeException("penalty effect should not have choice: \"" + getEffect(matcher) + "\"");
            }
            return mayPay(getCost(matcher), cost, "? If you don't, " + getEffect(matcher), choice);
        }
    },
    UnlessTheyPay(
        ARG.WORDRUN + " unless (?<payer>rn|rn's controller|he or she) pays " + ARG.MANACOST + "\\.?"
    ),
    MayPayEffect(
        "you may " + ARG.MAY_COST + "\\. if you do, " + ARG.EFFECT
    ) {
        @Override
        public String getEffect(final RuleMatch matcher) {
            return ARG.effect(matcher);
        }
        @Override
        public String getCost(final RuleMatch matcher) {
            return ARG.cost(matcher);
        }
        @Override
        public boolean isOptional() {
            return true;
        }
        @Override
        public String getEventDesc(final RuleMatch matcher, final String playerRule, final String contextRule) {
            return "PN may$ " + mayTense(personalize(getCost(matcher))) + ". If PN does, " + contextRule;
        }
        @Override
        public MagicChoiceFactory getChoiceFactory(final RuleMatch matcher, final MagicChoice choice, final MagicMatchedCostEvent cost) {
            return mayPay(getCost(matcher), cost, "? If you do, " + getEffect(matcher), choice);
        }
    },
    MayPayPenalty(
        "you may " + ARG.COST + "\\. if you don't, " + ARG.EFFECT
    ) {
        @Override
        public String getEffect(final RuleMatch matcher) {
            return ARG.effect(matcher);
        }
        @Override
        public String getCost(final RuleMatch matcher) {
            return ARG.cost(matcher);
        }
        @Override
        public boolean isOptional() {
            return true;
        }
        @Override
        public boolean isPenalty() {
            return true;
        }
        @Override
        public String getEventDesc(final RuleMatch matcher, final String playerRule, final String contextRule) {
            return "PN may$ " + mayTense(personalize(getCost(matcher))) + ". If PN doesn't, " + contextRule;
        }
        @Override
        public MagicChoiceFactory getChoiceFactory(final RuleMatch matcher, final MagicChoice choice, final MagicMatchedCostEvent cost) {
            // penalty effect cannot have a choice as MagicMayChoice only prompts for choice in "Yes" case
            if (choice.isValid()) {
                throw new RuntimeException("penalty effect should not have choice: \"" + getEffect(matcher) + "\"");
            }
            return mayPay(getCost(matcher), cost, "? If you don't, " + getEffect(matcher), choice);
        }
    },
    OptionalEffect(
        "you may " + ARG.EFFECT
    ) {
        @Override
        public String getEffect(final RuleMatch matcher) {
            return ARG.effect(matcher);
        }
        @Override
        public boolean isOptional() {
            return true;
        }
        @Override
        public String getEventDesc(final RuleMatch matcher, final String playerRule, final String contextRule) {
            return "PN may$ " + mayTense(contextRule);
        }
        @Override
        public MagicChoiceFactory getChoiceFactory(final RuleMatch matcher, final MagicChoice choice, final MagicMatchedCostEvent cost) {
            final String pnMayChoice = capitalize(getEffect(matcher)).replaceFirst("\\.", "?");
            return (source, player, ref) -> {
                return new MagicMayChoice(
                    MagicMessage.replaceName(pnMayChoice, source, player, ref),
                    choice
                );
            };
        }
    },
    MustPayEffect(
        ARG.MAY_COST + "\\. if you do, " + ARG.EFFECT
    ) {
        @Override
        public String getEffect(final RuleMatch matcher) {
            return ARG.effect(matcher);
        }
        @Override
        public String getCost(final RuleMatch matcher) {
            return ARG.cost(matcher);
        }
    },
    MustPayPenalty(
        ARG.COST + "\\. if you can't, " + ARG.EFFECT
    ) {
        @Override
        public String getEffect(final RuleMatch matcher) {
            return ARG.effect(matcher);
        }
        @Override
        public String getCost(final RuleMatch matcher) {
            return ARG.cost(matcher);
        }
        @Override
        public boolean isPenalty() {
            return true;
        }
    },
    ChooseOneOfFour(
        "choose one — \\(1\\) (?<effect1>.*) \\(2\\) (?<effect2>.*) \\(3\\) (?<effect3>.*) \\(4\\) (?<effect4>.*)",
        MagicTiming.Pump,
        "Modal"
    ) {
        @Override
        public MagicChoice getChoice(final RuleMatch matcher) {
            final MagicSourceEvent e1 = matcher.createEffect(matcher.group("effect1"));
            final MagicSourceEvent e2 = matcher.createEffect(matcher.group("effect2"));
            final MagicSourceEvent e3 = matcher.createEffect(matcher.group("effect3"));
            final MagicSourceEvent e4 = matcher.createEffect(matcher.group("effect4"));
            return new MagicOrChoice(e1.getChoice(), e2.getChoice(), e3.getChoice(), e4.getChoice());
        }

        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicSourceEvent e1 = matcher.createEffect(matcher.group("effect1"));
            final MagicSourceEvent e2 = matcher.createEffect(matcher.group("effect2"));
            final MagicSourceEvent e3 = matcher.createEffect(matcher.group("effect3"));
            final MagicSourceEvent e4 = matcher.createEffect(matcher.group("effect4"));
            return (game, event) -> event.executeModalEvent(game, e1, e2, e3, e4);
        }
    },
    ChooseOneOfThree(
        "choose one — \\(1\\) (?<effect1>.*) \\(2\\) (?<effect2>.*) \\(3\\) (?<effect3>.*)",
        MagicTiming.Pump,
        "Modal"
    ) {
        @Override
        public MagicChoice getChoice(final RuleMatch matcher) {
            final MagicSourceEvent e1 = matcher.createEffect(matcher.group("effect1"));
            final MagicSourceEvent e2 = matcher.createEffect(matcher.group("effect2"));
            final MagicSourceEvent e3 = matcher.createEffect(matcher.group("effect3"));
            return new MagicOrChoice(e1.getChoice(), e2.getChoice(), e3.getChoice());
        }

        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicSourceEvent e1 = matcher.createEffect(matcher.group("effect1"));
            final MagicSourceEvent e2 = matcher.createEffect(matcher.group("effect2"));
            final MagicSourceEvent e3 = matcher.createEffect(matcher.group("effect3"));
            return (game, event) -> event.executeModalEvent(game, e1, e2, e3);
        }
    },
    ChooseOneOfTwo(
        "choose one — \\(1\\) (?<effect1>.*) \\(2\\) (?<effect2>.*)",
        MagicTiming.Pump,
        "Modal"
    ) {
        @Override
        public MagicChoice getChoice(final RuleMatch matcher) {
            final MagicSourceEvent e1 = matcher.createEffect(matcher.group("effect1"));
            final MagicSourceEvent e2 = matcher.createEffect(matcher.group("effect2"));
            return new MagicOrChoice(e1.getChoice(), e2.getChoice());
        }

        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicSourceEvent e1 = matcher.createEffect(matcher.group("effect1"));
            final MagicSourceEvent e2 = matcher.createEffect(matcher.group("effect2"));
            return (game, event) -> event.executeModalEvent(game, e1, e2);
        }
    },
    DestroyAtEndOfCombat(
        "destroy " + ARG.PERMANENTS + " at end of combat",
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Destroy"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddTurnTriggerAction(
                        it,
                        AtEndOfCombatTrigger.Destroy
                    ));
                }
            };
        }
    },
    DestroyAtEndOfTurn(
        "destroy " + ARG.PERMANENTS + " at the beginning of the next end step",
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Destroy"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddTurnTriggerAction(
                        it,
                        AtEndOfTurnTrigger.Destroy
                    ));
                }
            };
        }
    },
    Destroy(
        "destroy " + ARG.PERMANENTS + "(|\\.| and)(?<noregen> (They|It|That creature) can't be regenerated\\.)?",
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Destroy"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            final boolean cannotRegenerate = matcher.group("noregen") != null;
            return (game, event) -> {
                final Collection<MagicPermanent> targets = permanents.apply(event);
                if (cannotRegenerate) {
                    for (final MagicPermanent it : targets) {
                        game.doAction(ChangeStateAction.Set(it, MagicPermanentState.CannotBeRegenerated));
                    }
                }
                game.doAction(new DestroyAction(targets));
            };
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            return matcher.group("noregen") == null ? MagicDestroyTargetPicker.Destroy : MagicDestroyTargetPicker.DestroyNoRegen;
        }
    },
    CounterUnless(
        "counter " + ARG.ITEMS + " unless its controller pays (?<cost>[^ ,\\.]*)" + ARG.EACH +
        "(?<exile>\\. if that spell is countered this way, exile it instead of putting it into its owner's graveyard)?",
        MagicTargetHint.Negative,
        MagicTiming.Counter,
        "Counter"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicManaCost cost = MagicManaCost.create(matcher.group("cost"));
            final MagicAmount each = ARG.each(matcher);
            final MagicAmount count = cost.hasX() && each == MagicAmountFactory.One ? MagicAmountFactory.XCost : each;
            if (count != MagicAmountFactory.One) {
                cost.checkCountable();
            }
            final MagicLocationType toLocation = matcher.group("exile") != null ? MagicLocationType.Exile : MagicLocationType.Graveyard;
            final Function<MagicEvent, List<MagicItemOnStack>> items = ARG.items(matcher);
            return (game, event) -> {
                final int number = count.getPositiveAmount(event);
                if (count != MagicAmountFactory.One) {
                    game.logAppendValue(event.getPlayer(), number);
                }
                for (final MagicItemOnStack item : items.apply(event)) {
                    game.addEvent(new MagicCounterUnlessEvent(
                        event.getSource(),
                        item,
                        count == MagicAmountFactory.One ? cost : cost.times(number),
                        toLocation
                    ));
                }
            };
        }
    },
    CounterSpellToExile(
        "counter " + ARG.ITEMS + "\\. if that spell is countered this way, exile it instead of putting it into its owner's graveyard",
        MagicTargetHint.Negative,
        MagicTiming.Counter,
        "Counter"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicItemOnStack>> items = ARG.items(matcher);
            return (game, event) -> {
                for (final MagicItemOnStack item : items.apply(event)) {
                    game.doAction(new CounterItemOnStackAction(item, MagicLocationType.Exile));
                }
            };
        }
    },
    CounterSpell(
        "counter " + ARG.ITEMS,
        MagicTargetHint.Negative,
        MagicTiming.Counter,
        "Counter"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicItemOnStack>> items = ARG.items(matcher);
            return (game, event) -> {
                for (final MagicItemOnStack item : items.apply(event)) {
                    game.doAction(new CounterItemOnStackAction(item));
                }
            };
        }
    },
    FlickerYour(
        "exile " + ARG.PERMANENTS + ", then return (it|that card) to the battlefield under your control",
        MagicTargetHint.Positive,
        MagicBounceTargetPicker.create(),
        MagicTiming.Removal,
        "Flicker"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new RemoveFromPlayAction(
                        it,
                        MagicLocationType.Exile
                    ));
                    game.doAction(new PutOntoBattlefieldAction(
                        MagicLocationType.Exile,
                        it.getCard(),
                        event.getPlayer()
                    ));
                }
            };
        }
    },
    FlickerOwner(
        "exile " + ARG.PERMANENTS + ", then return (it|that card) to the battlefield" + ARG.MODS + " under its owner's control",
        MagicTargetHint.Positive,
        MagicBounceTargetPicker.create(),
        MagicTiming.Removal,
        "Flicker"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final List<MagicPermanentAction> mods = ARG.mods(matcher);
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new RemoveFromPlayAction(
                        it,
                        MagicLocationType.Exile
                    ));
                    game.doAction(new PutOntoBattlefieldAction(
                        MagicLocationType.Exile,
                        it.getCard(),
                        it.getOwner(),
                        mods
                    ));
                }
            };
        }
    },
    FlickerEndStep(
        "exile " + ARG.PERMANENTS + "\\. (if you do, )?return (those cards|the exiled card(s)?|that card|it|sn) to the battlefield under (their|its) owner('s|s') control at the beginning of the next end step",
        MagicTargetHint.None,
        MagicBounceTargetPicker.create(),
        MagicTiming.Removal,
        "Flicker"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new ExileUntilEndOfTurnAction(it));
                }
            };
        }
    },
    ExileSelfFromGraveyard(
        "exile sn from the graveyard",
        MagicTiming.Removal,
        "Exile",
        (game, event) -> game.doAction(new ShiftCardAction(
            event.getSourceCard(),
            MagicLocationType.Graveyard,
            MagicLocationType.Exile
        ))
    ),
    ExilePermOrSpell(
        "exile sn",
        MagicTiming.Removal,
        "Exile",
        (game, event) -> {
            if (event.getSource().isPermanent()) {
                game.doAction(new RemoveFromPlayAction(event.getPermanent(), MagicLocationType.Exile));
            } else {
                game.doAction(new ChangeCardDestinationAction(event.getCardOnStack(), MagicLocationType.Exile));
            }
        }
    ),
    ExileSpellWithTimeCounters(
        "exile sn with three time counters on it",
        MagicTiming.Removal,
        "Exile",
        (game, event) -> {
            game.doAction(new ChangeCardDestinationAction(event.getCardOnStack(), MagicLocationType.Exile));
            game.doAction(new ChangeCountersAction(event.getPlayer(), event.getCardOnStack().getCard(), MagicCounterType.Time, 3));
        }
    ),
    ExilePlayerGraveyard(
        "exile all cards from " + ARG.PLAYERS + "'s graveyard",
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Exile"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                for (final MagicPlayer it : players.apply(event)) {
                    final MagicCardList graveyard = new MagicCardList(it.getGraveyard());
                    for (final MagicCard card : graveyard) {
                        game.doAction(new ShiftCardAction(card, MagicLocationType.Graveyard, MagicLocationType.Exile));
                    }
                }
            };
        }
    },
    ExileCards(
        "exile " + ARG.CARDS,
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Exile"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicCard>> cards = ARG.cards(matcher);
            return (game, event) -> {
                for (final MagicCard it : cards.apply(event)) {
                    game.doAction(new ExileLinkAction(
                        event.getSource().isPermanent() ? event.getPermanent() : MagicPermanent.NONE,
                        it,
                        it.getLocation()
                    ));
                }
            };
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            if (matcher.group("choice") != null) {
                if (matcher.group("choice").contains("your")) {
                    return MagicGraveyardTargetPicker.ExileOwn;
                } else {
                    return MagicGraveyardTargetPicker.ExileOpp;
                }
            } else {
                return MagicDefaultTargetPicker.create();
            }
        }
    },
    ExilePermanentsUntilLeaves(
        "exile " + ARG.PERMANENTS + " until SN leaves the battlefield",
        MagicTargetHint.Negative,
        MagicExileTargetPicker.create(),
        MagicTiming.Removal,
        "Exile"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent perm : permanents.apply(event)) {
                    if (event.getPermanent().isValid()) {
                        game.doAction(new ExileLinkAction(event.getPermanent(), perm));
                        game.doAction(new AddTriggerAction(event.getPermanent(), ThisLeavesBattlefieldTrigger.ExileUntilLeaves));
                    }
                }
            };
        }
    },
    ExilePermanents(
        "exile " + ARG.PERMANENTS,
        MagicTargetHint.Negative,
        MagicExileTargetPicker.create(),
        MagicTiming.Removal,
        "Exile"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent perm : permanents.apply(event)) {
                    game.doAction(new ExileLinkAction(
                        event.getSource().isPermanent() ? event.getPermanent() : MagicPermanent.NONE,
                        perm
                    ));
                }
            };
        }
    },
    RemoveFromCombat(
        "remove " + ARG.PERMANENTS + " from combat",
        MagicTargetHint.None,
        MagicBounceTargetPicker.create(),
        MagicTiming.Removal,
        "Remove"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent perm : permanents.apply(event)) {
                    game.doAction(new RemoveFromCombatAction(perm));
                }
            };
        }
    },
    DamageEqual(
        ARG.IT + " deal(s)? damage equal to " + ARG.WORDRUN + " to " + ARG.TARGETS,
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Damage"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount count = matcher.amount(ARG.wordrun(matcher));
            final Function<MagicEvent, List<? extends MagicTarget>> targets = ARG.targets(matcher);
            final Function<MagicEvent, MagicSource> getSource = ARG.itSource(matcher);
            return (game, event) -> {
                final int amount = count.getPositiveAmount(event);
                game.logAppendValue(event.getPlayer(), amount);
                for (final MagicTarget target : targets.apply(event)) {
                    game.doAction(new DealDamageAction(
                        getSource.apply(event),
                        target,
                        amount
                    ));
                }
            };
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            final MagicAmount count = matcher.amount(ARG.wordrun(matcher));
            return new MagicDamageTargetPicker(count);
        }
    },
    DamageEqualAlt(
        ARG.IT + " deal(s)? damage to " + ARG.TARGETS + " equal to " + ARG.WORDRUN,
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Damage"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return DamageEqual.getAction(matcher);
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            return DamageEqual.getPicker(matcher);
        }
    },
    DamageEqualX(
        ARG.IT + " deal(s)? X damage to " + ARG.TARGETS + ", where X is " + ARG.WORDRUN,
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Damage"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return DamageEqual.getAction(matcher);
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            return DamageEqual.getPicker(matcher);
        }
    },
    DamageTwoGroupAlt(
        ARG.IT + " deal(s)? " + ARG.AMOUNT + " damage to " + ARG.TARGETS + " and " + ARG.AMOUNT2 + " (additional )?damage to " + ARG.TARGETS2,
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Damage"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount count = ARG.amountObj(matcher);
            final int amount2 = ARG.amount2(matcher);
            final Function<MagicEvent, List<? extends MagicTarget>> targets = ARG.targets(matcher);
            final Function<MagicEvent, List<? extends MagicTarget>> targets2 = ARG.targets2(matcher);
            final Function<MagicEvent, MagicSource> getSource = ARG.itSource(matcher);
            return (game, event) -> {
                final MagicSource source = getSource.apply(event);
                final int amount1 = count.getAmount(event);
                for (final MagicTarget target : targets.apply(event)) {
                    game.doAction(new DealDamageAction(source, target, amount1));
                }
                for (final MagicTarget target : targets2.apply(event)) {
                    game.doAction(new DealDamageAction(source, target, amount2));
                }
            };
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            return DamageGroup.getPicker(matcher);
        }
    },
    DamageTwoGroup(
        ARG.IT + " deal(s)? " + ARG.AMOUNT + " damage to " + ARG.TARGETS + " and " + ARG.TARGETS2,
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Damage"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount count = ARG.amountObj(matcher);
            final Function<MagicEvent, List<? extends MagicTarget>> targets = ARG.targets(matcher);
            final Function<MagicEvent, List<? extends MagicTarget>> targets2 = ARG.targets2(matcher);
            final Function<MagicEvent, MagicSource> getSource = ARG.itSource(matcher);
            return (game, event) -> {
                final int amount = count.getAmount(event);
                final MagicSource source = getSource.apply(event);
                for (final MagicTarget target : targets.apply(event)) {
                    game.doAction(new DealDamageAction(source, target, amount));
                }
                for (final MagicTarget target : targets2.apply(event)) {
                    game.doAction(new DealDamageAction(source, target, amount));
                }
            };
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            return DamageGroup.getPicker(matcher);
        }
    },
    DamageGroupExile(
        ARG.IT + " deal(s)? " + ARG.AMOUNT + " damage to " + ARG.TARGETS + "\\. " +
            "(?<noregen>That creature can't be regenerated this turn. )?" +
            "If (a|that|the) creature (?<dealt>dealt damage this way )?would die this turn, exile it instead.",
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Damage"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount count = ARG.amountObj(matcher);
            final Function<MagicEvent, List<? extends MagicTarget>> targets = ARG.targets(matcher);
            final Function<MagicEvent, MagicSource> getSource = ARG.itSource(matcher);
            final boolean cannotRegenerate = matcher.group("noregen") != null;
            final boolean isAnyDamage = matcher.group("dealt") == null;
            return (game, event) -> {
                final int amount = count.getAmount(event);
                for (final MagicTarget it : targets.apply(event)) {
                    final MagicDamage damage = new MagicDamage(getSource.apply(event), it, amount);
                    game.doAction(new DealDamageAction(damage));
                    if (it.isPermanent()) {
                        final MagicPermanent perm = (MagicPermanent)it;
                        if (cannotRegenerate) {
                            game.doAction(ChangeStateAction.Set(
                                perm,
                                MagicPermanentState.CannotBeRegenerated
                            ));
                        }
                        if (isAnyDamage || damage.getDealtAmount() > 0) {
                            game.doAction(new AddTurnTriggerAction(
                                perm,
                                ThisLeavesBattlefieldTrigger.IfDieExileInstead
                            ));
                        }
                    }
                }
            };
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            return DamageGroup.getPicker(matcher);
        }
    },
    DamageGroup(
        ARG.IT + " deal(s)? " + ARG.AMOUNT + " damage to " + ARG.TARGETS,
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Damage"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount count = ARG.amountObj(matcher);
            final Function<MagicEvent, List<? extends MagicTarget>> targets = ARG.targets(matcher);
            final Function<MagicEvent, MagicSource> getSource = ARG.itSource(matcher);
            return (game, event) -> {
                final int amount = count.getAmount(event);
                for (final MagicTarget target : targets.apply(event)) {
                    game.doAction(new DealDamageAction(getSource.apply(event), target, amount));
                }
            };
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            final MagicAmount count = ARG.amountObj(matcher);
            return new MagicDamageTargetPicker(count);
        }
    },
    Explore(
        "sn explores",
        MagicTiming.Pump,
        "Explore",
        (game, event) -> {
            game.addEvent(new MagicExploreEvent(event.getPermanent()));
        }
    ),
    Fight(
        ARG.IT + " fight(s)? " + ARG.TARGETS,
        MagicTiming.Removal,
        "Fight"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, MagicPermanent> getPermanent = ARG.itPermanent(matcher);
            return (game, event) -> event.processTargetPermanent(game, (final MagicPermanent other) -> {
                final MagicPermanent it = getPermanent.apply(event);
                game.doAction(new DealDamageAction(it, other, it.getPower()));
                game.doAction(new DealDamageAction(other, it, other.getPower()));
            });
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            if (matcher.group("sn") != null) {
                return new MagicDamageTargetPicker(MagicAmountFactory.SN_Power);
            } else if (matcher.group("rn") != null) {
                return new MagicDamageTargetPicker(MagicAmountFactory.RN_Power);
            } else {
                return MagicDefaultTargetPicker.create();
            }
        }
    },
    PreventNextDamage(
        "prevent the next " + ARG.AMOUNT + " damage that would be dealt to " + ARG.TARGETS + " this turn",
        MagicTargetHint.Positive,
        MagicPreventTargetPicker.create(),
        MagicTiming.Pump,
        "Prevent"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount count = ARG.amountObj(matcher);
            final Function<MagicEvent, List<? extends MagicTarget>> targets = ARG.targets(matcher);
            return (game, event) -> {
                final int amount = count.getAmount(event);
                for (final MagicTarget it : targets.apply(event)) {
                    game.doAction(new PreventDamageAction(it, amount));
                }
            };
        }
    },
    PreventAllCombat(
        "prevent all combat damage that would be dealt this turn",
        MagicTiming.Block,
        "Prevent",
        (game, event) -> game.doAction(new AddTurnTriggerAction(
            PreventDamageTrigger.PreventCombatDamage
        ))
    ),
    PreventAllCombatToBy(
        "prevent all combat damage that would be dealt to and dealt by " + ARG.PERMANENTS + " this turn",
        MagicTiming.Block,
        "Prevent"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddTurnTriggerAction(
                        it,
                        PreventDamageTrigger.PreventCombatDamageDealtToDealtBy
                    ));
                }
            };
        }
    },
    PreventAllCombatTo(
        "prevent all combat damage that would be dealt to " + ARG.TARGETS + " this turn",
        MagicTargetHint.Positive,
        MagicPreventTargetPicker.create(),
        MagicTiming.Block,
        "Prevent"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            if (matcher.group("group1") != null) {
                final MagicTargetFilter<MagicTarget> filter = ARG.targetsParse(matcher);
                return (game, event) -> game.doAction(new AddTurnTriggerAction(
                    PreventDamageTrigger.PreventCombatDamageDealtTo(filter)
                ));
            }
            final Function<MagicEvent, List<? extends MagicTarget>> targets = ARG.targets(matcher);
            return (game, event) -> {
                for (final MagicTarget it : targets.apply(event)) {
                    if (it.isPermanent()) {
                        game.doAction(new AddTurnTriggerAction(
                            (MagicPermanent)it,
                            PreventDamageTrigger.PreventCombatDamageDealtTo
                        ));
                    } else {
                        game.doAction(new AddTurnTriggerAction(
                            PreventDamageTrigger.PreventCombatDamageDealtToYou((MagicPlayer)it)
                        ));
                    }
                }
            };
        }
    },
    PreventAllCombatBy(
        "prevent all combat damage (that would be dealt (this turn )?by )?" + ARG.PERMANENTS + "( would deal)?( this turn)?",
        MagicTargetHint.Negative,
        new MagicNoCombatTargetPicker(true, true, false),
        MagicTiming.Block,
        "Prevent"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            if (matcher.group("group") != null) {
                final MagicTargetFilter<MagicPermanent> filter = ARG.permanentsParse(matcher);
                return (game, event) -> game.doAction(new AddTurnTriggerAction(
                    PreventDamageTrigger.PreventCombatDamageDealtBy(filter)
                ));
            }
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddTurnTriggerAction(it, PreventDamageTrigger.PreventCombatDamageDealtBy));
                }
            };
        }
    },
    PreventAllDamageTo(
        "prevent all damage that would be dealt to " + ARG.TARGETS + " this turn",
        MagicTargetHint.Positive,
        MagicPreventTargetPicker.create(),
        MagicTiming.Pump,
        "Prevent"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            if (matcher.group("group1") != null) {
                final MagicTargetFilter<MagicTarget> filter = ARG.targetsParse(matcher);
                return (game, event) -> game.doAction(new AddTurnTriggerAction(
                    PreventDamageTrigger.PreventDamageDealtTo(filter)
                ));
            }
            final Function<MagicEvent, List<? extends MagicTarget>> targets = ARG.targets(matcher);
            return (game, event) -> {
                for (final MagicTarget it : targets.apply(event)) {
                    if (it.isPermanent()) {
                        game.doAction(new AddTurnTriggerAction(
                            (MagicPermanent)it,
                            PreventDamageTrigger.PreventDamageDealtTo
                        ));
                    } else {
                        game.doAction(new AddTurnTriggerAction(
                            PreventDamageTrigger.PreventDamageDealtToYou((MagicPlayer)it)
                        ));
                    }
                }
            };
        }
    },
    PreventAllDamageBy(
        "prevent all damage (that would be dealt (this turn )?by )?" + ARG.PERMANENTS + "( would deal)?( this turn)?",
        MagicTargetHint.Negative,
        new MagicNoCombatTargetPicker(true, true, false),
        MagicTiming.Pump,
        "Prevent"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            if (matcher.group("group") != null) {
                final MagicTargetFilter<MagicPermanent> filter = ARG.permanentsParse(matcher);
                return (game, event) -> game.doAction(new AddTurnTriggerAction(
                    PreventDamageTrigger.PreventDamageDealtBy(filter)
                ));
            }
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddTurnTriggerAction(it, PreventDamageTrigger.PreventDamageDealtBy));
                }
            };
        }
    },
    Emblem(
        ARG.PLAYERS + " get(s)? an emblem with (?<any>.+?)",
        MagicTargetHint.None,
        MagicTiming.Main,
        "Emblem"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            final MagicAbilityList abilityList = matcher.createAbilities(ARG.any(matcher));
            return (game, event) -> {
                for (final MagicPlayer it : players.apply(event)) {
                    abilityList.giveAbility(game, event.getPermanent(), it);
                }
            };
        }
    },
    DrawLosePlayers(
        ARG.PLAYERS + " draw(s)? " + ARG.AMOUNT + " card(s)? and (you )?lose(s)? " + ARG.AMOUNT2 + " life" + ARG.EACH,
        MagicTiming.Draw,
        "Draw"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount amount1 = ARG.amountObj(matcher);
            final MagicAmount amount2 = ARG.amount2Obj(matcher);
            final MagicAmount eachCount = ARG.each(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                final int total1 = MagicAmount.countEachProduct(amount1, eachCount, event);
                final int total2 = MagicAmount.countEachProduct(amount2, eachCount, event);
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new DrawAction(it, total1));
                    game.doAction(new ChangeLifeAction(it, -total2));
                }
            };
        }
    },
    DrawSelfNextUpkeep(
        "(pn |you )?draw(s)? a card at the beginning of the next turn's upkeep",
        MagicTiming.Draw,
        "Draw"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return (game, event) -> game.doAction(new AddTriggerAction(
                AtUpkeepTrigger.YouDraw(
                    event.getSource(),
                    event.getPlayer()
                )
            ));
        }
    },
    Draw(
        ARG.PLAYERS + "( )?draw(s)?( " + ARG.AMOUNT + ")? (additional )?card(s)?" + ARG.EACH,
        MagicTargetHint.Positive,
        MagicTiming.Draw,
        "Draw"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount cardCount = ARG.amountObj(matcher);
            final MagicAmount eachCount = ARG.each(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                final int total = MagicAmount.countEachProduct(cardCount, eachCount, event);
                if (eachCount != MagicAmountFactory.One) {
                    game.logAppendValue(event.getPlayer(), total);
                }
                for (final MagicPlayer it : players.apply(event)) {
                    game.addEvent(new MagicDrawEvent(event.getSource(), it, total, ""));
                }
            };
        }
    },
    DrawDiscard(
        ARG.PLAYERS + "( )?draw(s)? " + ARG.AMOUNT + " card(s)?(, then|\\. if you do,) discard(s)? " + ARG.AMOUNT2 + " card(s)?(?<random> at random)?",
        MagicTiming.Draw,
        "Draw"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount1 = ARG.amount(matcher);
            final int amount2 = ARG.amount2(matcher);
            final boolean isRandom = matcher.group("random") != null;
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new DrawAction(it, amount1));
                    if (isRandom) {
                        game.addEvent(MagicDiscardEvent.Random(event.getSource(), it, amount2));
                    } else {
                        game.addEvent(new MagicDiscardEvent(event.getSource(), it, amount2));
                    }
                }
            };
        }
    },
    Discard(
        ARG.PLAYERS + "( )?discard(s)? " + ARG.AMOUNT + " card(s)?(?<random> at random)?" + ARG.EACH,
        MagicTargetHint.Negative,
        MagicTiming.Draw,
        "Discard"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount cardCount = ARG.amountObj(matcher);
            final MagicAmount eachCount = ARG.each(matcher);
            final boolean isRandom = matcher.group("random") != null;
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                final int total = MagicAmount.countEachProduct(cardCount, eachCount, event);
                if (eachCount != MagicAmountFactory.One) {
                    game.logAppendValue(event.getPlayer(), total);
                }
                for (final MagicPlayer it : players.apply(event)) {
                    if (isRandom) {
                        game.addEvent(MagicDiscardEvent.Random(event.getSource(), it, total));
                    } else {
                        game.addEvent(new MagicDiscardEvent(event.getSource(), it, total));
                    }
                }
            };
        }
    },
    DiscardHand(
        ARG.PLAYERS + "( )?discard(s)? (your|his or her|their) hand",
        MagicTargetHint.Negative,
        MagicTiming.Draw,
        "Discard"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                for (final MagicPlayer it : players.apply(event)) {
                    game.addEvent(new MagicDiscardHandEvent(event.getSource(), it));
                }
            };
        }
    },
    DrainLife(
        ARG.PLAYERS + " lose(s)? " + ARG.AMOUNT + " life and you gain " + ARG.AMOUNT2 + " life" + ARG.EACH,
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "-Life"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount amount1 = ARG.amountObj(matcher);
            final MagicAmount amount2 = ARG.amount2Obj(matcher);
            final MagicAmount eachCount = ARG.each(matcher);
            final Function<MagicEvent, List<MagicPlayer>> getPlayers = ARG.players(matcher);
            final boolean hasTarget = matcher.group("choice") != null;
            return (game, event) -> {
                final int total1 = MagicAmount.countEachProduct(amount1, eachCount, event);
                final int total2 = MagicAmount.countEachProduct(amount2, eachCount, event);
                final List<MagicPlayer> players = getPlayers.apply(event);
                for (final MagicPlayer it : players) {
                    game.doAction(new ChangeLifeAction(it, -total1));
                }
                //continue to the second part if
                //  there is no target OR
                //  there is a target and it is legal
                if (!hasTarget || !players.isEmpty()) {
                    game.doAction(new ChangeLifeAction(event.getPlayer(), total2));
                }
            };
        }
    },
    DrainLifeAlt(
        ARG.PLAYERS + "( )?lose(s)?( " + ARG.AMOUNT + ")? life" + ARG.EACH + "\\. You gain life equal to the life lost this way",
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "-Life"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount amount = ARG.amountObj(matcher);
            final MagicAmount count = ARG.each(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                final int multiplier = count.getPositiveAmount(event);
                final int total = amount.getAmount(event) * multiplier;
                if (count != MagicAmountFactory.One) {
                    game.logAppendValue(event.getPlayer(), total);
                }
                int totalLost = 0;
                for (final MagicPlayer it : players.apply(event)) {
                    final ChangeLifeAction act = new ChangeLifeAction(it, -total);
                    game.doAction(act);
                    if (act.getLifeChange() < 0) {
                        totalLost += -act.getLifeChange();
                    }
                }
                game.doAction(new ChangeLifeAction(event.getPlayer(), totalLost));
            };
        }
    },
    GainLife(
        ARG.PLAYERS + "( )?gain(s)?( " + ARG.AMOUNT + ")? life" + ARG.EACH,
        MagicTargetHint.Positive,
        MagicTiming.Removal,
        "+Life"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount lifeCount = ARG.amountObj(matcher);
            final MagicAmount eachCount = ARG.each(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                final int multiplier = eachCount.getPositiveAmount(event);
                final int total = lifeCount.getAmount(event) * multiplier;
                if (eachCount != MagicAmountFactory.One) {
                    game.logAppendValue(event.getPlayer(), total);
                }
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new ChangeLifeAction(it, total));
                }
            };
        }
    },
    LoseLife(
        ARG.PLAYERS + "( )?lose(s)?( " + ARG.AMOUNT + ")? life" + ARG.EACH,
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "-Life"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount amount = ARG.amountObj(matcher);
            final MagicAmount eachCount = ARG.each(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                final int total = MagicAmount.countEachProduct(amount, eachCount, event);
                if (eachCount != MagicAmountFactory.One) {
                    game.logAppendValue(event.getPlayer(), total);
                }
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new ChangeLifeAction(it, -total));
                }
            };
        }
    },
    SetLife(
        ARG.PLAYERS + "('s|r) life total becomes " + ARG.AMOUNT,
        MagicTiming.Removal,
        "=Life"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = ARG.amount(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new ChangeLifeAction(it, amount - it.getLife()));
                }
            };
        }
    },
    Pump(
        ARG.PERMANENTS + "( gain(s)? (?<ability>.+?) and)? get(s)? (an additional )?" + ARG.INCREASE + " until end of turn" + ARG.EACH,
        MagicTargetHint.Positive,
        MagicPumpTargetPicker.create(),
        MagicTiming.Pump,
        "Pump"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final String[] pt = ARG.ptStr(matcher);
            final MagicAmount powerCount = matcher.amount(pt[0]);
            final MagicAmount toughnessCount = matcher.amount(pt[1]);
            final MagicAmount eachCount = ARG.each(matcher);
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            final MagicAbilityList abilityList = matcher.group("ability") != null ?
                matcher.createAbilities(matcher.group("ability")) : null;
            return (game, event) -> {
                final int power = MagicAmount.countEachProduct(powerCount, eachCount, event);
                final int toughness = MagicAmount.countEachProduct(toughnessCount, eachCount, event);
                if (eachCount != MagicAmountFactory.One) {
                    game.logAppendMessage(event.getPlayer(), "(" + power + "/" + toughness + ")");
                }
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new ChangeTurnPTAction(it, power, toughness));
                    if (abilityList != null) {
                        game.doAction(new GainAbilityAction(it, abilityList));
                    }
                }
            };
        }
    },
    Weaken(
        ARG.PERMANENTS + "( gain(s)? (?<ability>.+?) and)? get(s)? (an additional )?" + ARG.DECREASE + " until end of turn" + ARG.EACH,
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Weaken"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return Pump.getAction(matcher);
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            final String[] pt = ARG.ptStr(matcher);
            final MagicAmount eachCount = ARG.each(matcher);
            final MagicAmount toughnessCounter = pt[1].equalsIgnoreCase("-x") ? eachCount : matcher.amount(pt[1]);
            return new MagicWeakenTargetPicker(toughnessCounter);
        }
    },
    ModPT(
        ARG.PERMANENTS + "( gain(s)? (?<ability>.+?) and)? get(s)? (an additional )?" + ARG.CHANGE + " until end of turn" + ARG.EACH,
        MagicTiming.Removal,
        "Pump"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return Pump.getAction(matcher);
        }
    },
    PumpGain(
        ARG.PERMANENTS + " get(s)? " + ARG.INCREASE + " and (gain(s)?|is) (?<ability>.+) until end of turn",
        MagicTargetHint.Positive
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final String[] pt = ARG.ptStr(matcher);
            final MagicAmount powerCounter = matcher.amount(pt[0]);
            final MagicAmount toughnessCounter = matcher.amount(pt[1]);
            final MagicAbilityList abilityList = matcher.createAbilities(matcher.group("ability"));
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                final int power = powerCounter.getAmount(event);
                final int toughness = toughnessCounter.getAmount(event);
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new ChangeTurnPTAction(it, power, toughness));
                    game.doAction(new GainAbilityAction(it, abilityList));
                }
            };
        }

        @Override
        public MagicTiming getTiming(final RuleMatch matcher) {
            return GainAbility.getTiming(matcher);
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            return GainAbility.getPicker(matcher);
        }

        @Override
        public String getName(final RuleMatch matcher) {
            return GainAbility.getName(matcher);
        }
    },
    PumpGainAlt(
        "until end of turn, " + ARG.PERMANENTS + " get(s)? " + ARG.INCREASE + " and (gain(s)?|is) (?<ability>.+?)",
        MagicTargetHint.Positive
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return PumpGain.getAction(matcher);
        }

        @Override
        public MagicTiming getTiming(final RuleMatch matcher) {
            return GainAbility.getTiming(matcher);
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            return GainAbility.getPicker(matcher);
        }

        @Override
        public String getName(final RuleMatch matcher) {
            return GainAbility.getName(matcher);
        }
    },
    PumpGainCan(
        ARG.PERMANENTS + " get(s)? " + ARG.INCREASE + " (until end of turn and|and) (?<ability>can('t)? .+) this turn",
        MagicTargetHint.Positive
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return PumpGain.getAction(matcher);
        }

        @Override
        public MagicTiming getTiming(final RuleMatch matcher) {
            return GainAbility.getTiming(matcher);
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            return GainAbility.getPicker(matcher);
        }

        @Override
        public String getName(final RuleMatch matcher) {
            return GainAbility.getName(matcher);
        }
    },
    ModPTGain(
        ARG.PERMANENTS + " get(s)? " + ARG.CHANGE + " and gains (?<ability>.+) until end of turn",
        MagicTiming.Removal
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return PumpGain.getAction(matcher);
        }

        @Override
        public String getName(final RuleMatch matcher) {
            return GainAbility.getName(matcher);
        }
    },
    ModPTGainCan(
        ARG.PERMANENTS + " get(s)? " + ARG.CHANGE + " and (?<ability>can('t)? .+) this turn",
        MagicTiming.Removal
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return PumpGain.getAction(matcher);
        }

        @Override
        public String getName(final RuleMatch matcher) {
            return GainAbility.getName(matcher);
        }
    },
    PutCounter(
        "put " + ARG.AMOUNT + " " + ARG.WORD1 + " counter(s)? on " + ARG.PERMANENTS
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount count = ARG.amountObj(matcher);
            final MagicCounterType counterType = MagicCounterType.getCounterRaw(ARG.word1(matcher));
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                final int amount = count.getAmount(event);
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new ChangeCountersAction(
                        event.getPlayer(),
                        it,
                        counterType,
                        amount
                    ));
                }
            };
        }

        @Override
        public MagicTargetHint getHint(final RuleMatch matcher) {
            final MagicCounterType counterType = MagicCounterType.getCounterRaw(ARG.word1(matcher));
            if (counterType.getName().contains("-") || counterType.getScore() < 0) {
                return MagicTargetHint.Negative;
            } else {
                return MagicTargetHint.Positive;
            }
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            final MagicCounterType counterType = MagicCounterType.getCounterRaw(ARG.word1(matcher));
            if (counterType.getName().contains("-")) {
                final String[] pt = counterType.getName().split("/");
                return new MagicWeakenTargetPicker(-Integer.parseInt(pt[0]), -Integer.parseInt(pt[1]));
            } else if (counterType.getName().contains("+")) {
                return MagicPumpTargetPicker.create();
            } else {
                return MagicDefaultTargetPicker.create();
            }
        }

        @Override
        public MagicTiming getTiming(final RuleMatch matcher) {
            final MagicCounterType counterType = MagicCounterType.getCounterRaw(ARG.word1(matcher));
            if (counterType.getName().contains("-")) {
                return MagicTiming.Removal;
            } else {
                return MagicTiming.Pump;
            }
        }

        @Override
        public String getName(final RuleMatch matcher) {
            return "+Counters";
        }
    },
    CounterFromSelfClockwork(
        "remove a \\+1\\/\\+1 counter from (sn|it) at end of combat",
        MagicTiming.Pump,
        "Remove",
        (game, event) -> game.doAction(new AddTurnTriggerAction(event.getPermanent(), AtEndOfCombatTrigger.Clockwork))
    ),
    RemoveCounter(
        "remove " + ARG.AMOUNT + " " + ARG.WORD1 + " counter(s)? from " + ARG.PERMANENTS,
        MagicTiming.Pump,
        "-Counters"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount count = ARG.amountObj(matcher);
            final MagicCounterType counterType = MagicCounterType.getCounterRaw(ARG.word1(matcher));
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                final int amount = count.getAmount(event);
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new ChangeCountersAction(
                        event.getPlayer(),
                        it,
                        counterType,
                        -amount
                    ));
                }
            };
        }
    },
    RemoveAllCounter(
        "remove all " + ARG.WORD1 + " counter(s)? from " + ARG.PERMANENTS,
        MagicTiming.Pump,
        "-Counters"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicCounterType counterType = MagicCounterType.getCounterRaw(ARG.word1(matcher));
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    final int amount = it.getCounters(counterType);
                    game.doAction(new ChangeCountersAction(
                        event.getPlayer(),
                        it,
                        counterType,
                        -amount
                    ));
                }
            };
        }
    },
    Bolster(
        "bolster " + ARG.AMOUNT,
        MagicTiming.Pump,
        "Bolster"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = ARG.amount(matcher);
            return (game, event) -> {
                game.addEvent(new MagicBolsterEvent(event, amount));
            };
        }
    },
    RecoverCardSelf(
        "return sn from your graveyard to your hand",
        MagicTiming.Draw,
        "Return",
        (game, event) -> game.doAction(new ShiftCardAction(
            event.getSourceCard(),
            MagicLocationType.Graveyard,
            MagicLocationType.OwnersHand
        ))
    ),
    ReanimateCardSelf(
        "return sn from your graveyard to the battlefield" + ARG.MODS,
        MagicTiming.Token,
        "Reanimate"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final List<MagicPermanentAction> mods = ARG.mods(matcher);
            return (game, event) -> game.doAction(new ReanimateAction(
                event.getSourceCard(),
                event.getPlayer(),
                mods
            ));
        }
    },
    RecoverSelf(
        "return sn from the graveyard to its owner's hand",
        MagicTiming.Draw,
        "Return",
        (game, event) -> game.doAction(new ShiftCardAction(
            event.getSourceCard(),
            MagicLocationType.Graveyard,
            MagicLocationType.OwnersHand
        ))
    ),
    RecoverSelfAtEndOfTurn(
        "return sn from the graveyard to its owner's hand at the beginning of the next end step",
        MagicTiming.Draw,
        "Return",
        (game, event) -> game.doAction(new AddTriggerAction(
            AtEndOfTurnTrigger.returnFromGraveyard(event.getSource(), event.getPlayer(), event.getSourceCard())
        ))
    ),
    ReclaimSelf(
        "put sn from the graveyard on top of its owner's library",
        MagicTiming.Draw,
        "Return",
        (game, event) -> game.doAction(new ShiftCardAction(
            event.getSourceCard(),
            MagicLocationType.Graveyard,
            MagicLocationType.TopOfOwnersLibrary
        ))
    ),
    ReturnPermOrSpell(
        "return sn to its owner's hand",
        MagicTiming.Draw,
        "Return",
        (game, event) -> {
            if (event.getSource().isPermanent()) {
                game.doAction(new RemoveFromPlayAction(event.getPermanent(), MagicLocationType.OwnersHand));
            } else {
                game.doAction(new ChangeCardDestinationAction(event.getCardOnStack(), MagicLocationType.OwnersHand));
            }
        }
    ),
    RecoverRandomCards(
        "return " + ARG.AMOUNT + " " + ARG.WORDRUN + " at random from your graveyard to your hand",
        MagicTargetHint.Positive,
        MagicGraveyardTargetPicker.ReturnToHand,
        MagicTiming.Draw,
        "Return"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = ARG.amount(matcher);
            final MagicTargetFilter<MagicCard> filter = matcher.cards(ARG.wordrun(matcher) + " from your graveyard");
            return (game, event) -> {
                final MagicCardList cards = new MagicCardList(filter.filter(event));
                for (final MagicCard card : cards.getRandomCards(amount)) {
                    game.doAction(new ShiftCardAction(
                        card,
                        MagicLocationType.Graveyard,
                        MagicLocationType.OwnersHand
                    ));
                }
            };
        }
    },
    RecoverCards(
        "return " + ARG.CARDS + " to (your hand|its owner's hand|their owner's hand|their owners' hands)",
        MagicTargetHint.Positive,
        MagicGraveyardTargetPicker.ReturnToHand,
        MagicTiming.Draw,
        "Return"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicCard>> cards = ARG.cards(matcher);
            return (game, event) -> {
                for (final MagicCard it : cards.apply(event)) {
                    final MagicLocationType from = it.getLocation();
                    game.doAction(new ShiftCardAction(it, from, MagicLocationType.OwnersHand));
                }
            };
        }
    },
    ReclaimCards(
        "put " + ARG.CARDS + " on top of (your|its owner's) library",
        MagicTargetHint.Positive,
        MagicGraveyardTargetPicker.ReturnToHand,
        MagicTiming.Draw,
        "Reclaim"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicCard>> cards = ARG.cards(matcher);
            return (game, event) -> {
                for (final MagicCard it : cards.apply(event)) {
                    final MagicLocationType from = it.getLocation();
                    game.doAction(new ShiftCardAction(it, from, MagicLocationType.TopOfOwnersLibrary));
                }
            };
        }
    },
    TuckCards(
        "put " + ARG.CARDS + " on the bottom of (your|its owner's) library",
        MagicTargetHint.Negative,
        MagicGraveyardTargetPicker.ExileOpp,
        MagicTiming.Draw,
        "Tuck"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicCard>> cards = ARG.cards(matcher);
            return (game, event) -> {
                for (final MagicCard it : cards.apply(event)) {
                    final MagicLocationType from = it.getLocation();
                    game.doAction(new ShiftCardAction(it, from, MagicLocationType.BottomOfOwnersLibrary));
                }
            };
        }
    },
    Bounce(
        "return " + ARG.PERMANENTS + " to (your hand|its owner's hand|their owner's hand|their owners' hands)",
        MagicTargetHint.None,
        MagicBounceTargetPicker.create(),
        MagicTiming.Removal,
        "Bounce"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new RemoveFromPlayAction(it, MagicLocationType.OwnersHand));
                }
            };
        }
    },
    BounceEndOfCombat(
        "return " + ARG.PERMANENTS + " to (your hand|its owner's hand|their owner's hand|their owners' hands) at end of combat",
        MagicTargetHint.None,
        MagicBounceTargetPicker.create(),
        MagicTiming.Removal,
        "Bounce"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddTriggerAction(
                        it,
                        AtEndOfCombatTrigger.Return
                    ));
                }
            };
        }
    },
    BounceEndOfTurn(
        "return " + ARG.PERMANENTS + " to (your hand|its owner's hand|their owner's hand|their owners' hands) at the beginning of the next end step",
        MagicTargetHint.None,
        MagicBounceTargetPicker.create(),
        MagicTiming.Removal,
        "Bounce"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddTriggerAction(
                        it,
                        AtEndOfTurnTrigger.Return
                    ));
                }
            };
        }
    },
    BounceLibTop(
        "put " + ARG.PERMANENTS + " on top of (its owner's library|his or her library|their owners' libraries)",
        MagicTargetHint.None,
        MagicBounceTargetPicker.create(),
        MagicTiming.Removal,
        "Bounce"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new RemoveFromPlayAction(it, MagicLocationType.TopOfOwnersLibrary));
                }
            };
        }
    },
    BounceLibBottom(
        "put " + ARG.PERMANENTS + " on the bottom of (your library|its owner's library|his or her library|their owners' libraries)",
        MagicTargetHint.None,
        MagicBounceTargetPicker.create(),
        MagicTiming.Removal,
        "Bounce"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new RemoveFromPlayAction(it, MagicLocationType.BottomOfOwnersLibrary));
                }
            };
        }
    },
    RevealToHand(
        "reveal the top " + ARG.AMOUNT + " cards of your library\\. Put all " + ARG.WORDRUN + " revealed this way into your hand and the rest ((?<graveyard>into your graveyard)|(?<bottom>on the bottom of your library in any order))",
        MagicTiming.Draw,
        "Reveal"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int n = ARG.amount(matcher);
            final MagicTargetFilter<MagicCard> filter = matcher.cards(ARG.wordrun(matcher) + " from your library");
            final MagicLocationType restLocation = matcher.group("graveyard") != null ? MagicLocationType.Graveyard : MagicLocationType.BottomOfOwnersLibrary;
            return (game, event) -> {
                final List<MagicCard> topN = event.getPlayer().getLibrary().getCardsFromTop(n);
                game.doAction(new RevealAction(topN));
                for (final MagicCard it : topN) {
                    game.doAction(new ShiftCardAction(
                        it,
                        MagicLocationType.OwnersLibrary,
                        filter.accept(event.getSource(), event.getPlayer(), it) ?
                            MagicLocationType.OwnersHand :
                            restLocation
                    ));
                }
            };
        }
    },
    RevealToHand2(
        "reveal the top " + ARG.AMOUNT + " cards of your library\\. You may put a(n)? " + ARG.WORDRUN + " from among them into your hand. Put the rest into your graveyard",
        MagicTiming.Draw,
        "Reveal"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = ARG.amount(matcher);
            final MagicTargetFilter<MagicCard> filter = matcher.cards(ARG.wordrun(matcher) + " from your library");
            return (game, event) -> game.addEvent(MagicTutorTopEvent.reveal(event, amount, filter));
        }
    },
    SearchLibraryToHand(
        "search your library for (?<card>[^\\.]*?)(?<reveal>, reveal (it|that card))?(, and |, | and )put (it|that card) into your hand(.|,) (If you do, |then )shuffle your library",
        MagicTiming.Draw,
        "Search"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicTargetChoice choice = new MagicTargetChoice(getHint(matcher), matcher.group("card") + " from your library", matcher::targets);
            final boolean isRevealed = matcher.group("reveal") != null;
            return (game, event) -> game.addEvent(new MagicSearchToLocationEvent(
                event,
                choice,
                MagicLocationType.OwnersHand,
                isRevealed
            ));
        }
    },
    SearchMultiLibraryToHand(
        "search your library for up to " + ARG.AMOUNT + " (?<card>[^\\.]*), reveal (them|those cards), (and )?put them into your hand(.|,) (If you do, |then )shuffle your library",
        MagicTiming.Draw,
        "Search"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicTargetFilter<MagicCard> filter = matcher.cards(matcher.group("card") + " from your library");
            final int amount = ARG.amount(matcher);
            return (game, event) -> game.addEvent(new MagicSearchToLocationEvent(
                event,
                new MagicFromCardFilterChoice(
                    filter,
                    amount,
                    true,
                    "to put into your hand"
                ),
                MagicLocationType.OwnersHand
            ));
        }
    },
    SearchLibraryToTopLibrary(
        "search your library for (?<card>[^\\.]*?)(,| and)(?<reveal> reveal (it(,|\\.)|that card\\.))? (If you do, |then )?shuffle your library(, then| and) put (that|the) card on top of it",
        MagicTiming.Draw,
        "Search"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicTargetChoice choice = new MagicTargetChoice(getHint(matcher), matcher.group("card") + " from your library", matcher::targets);
            final boolean isRevealed = matcher.group("reveal") != null;
            return (game, event) -> game.addEvent(new MagicSearchToLocationEvent(
                event,
                choice,
                MagicLocationType.TopOfOwnersLibrary,
                isRevealed
            ));
        }
    },
    SearchLibraryToGraveyard(
        "search your library for (?<card>[^\\.]*) and put (that card|it) into your graveyard\\. (If you do,|Then) shuffle your library",
        MagicTiming.Draw,
        "Search"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicTargetChoice choice = new MagicTargetChoice(getHint(matcher), matcher.group("card") + " from your library", matcher::targets);
            return (game, event) -> game.addEvent(new MagicSearchToLocationEvent(
                event,
                choice,
                MagicLocationType.Graveyard
            ));
        }
    },
    SearchLibraryToBattlefield(
        "search your library for (?<card>[^\\.]*)(,| and) put (it|that card) onto the battlefield" + ARG.MODS + "(\\.|,) (Then|If you do,) shuffle your library",
        MagicTiming.Token,
        "Search"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicTargetChoice choice = new MagicTargetChoice(getHint(matcher), matcher.group("card") + " from your library", matcher::targets);
            final List<MagicPermanentAction> mods = ARG.mods(matcher);
            return (game, event) -> game.addEvent(new MagicSearchOntoBattlefieldEvent(
                event,
                choice,
                mods
            ));
        }
    },
    SearchLibraryToBattlefieldAlt(
        "search your library for (?<card>[^\\.]*)(,| and) put (it|that card) onto the battlefield(\\.|,) Then shuffle your library\\." + ARG.MODS,
        MagicTiming.Token,
        "Search"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return SearchLibraryToBattlefield.getAction(matcher);
        }
    },
    SearchMultiLibraryToBattlefield(
        "search your library for up to " + ARG.AMOUNT + " (?<card>[^\\.]*)(,| and) put (them|those cards) onto the battlefield" + ARG.MODS + "(.|,) (Then|If you do,) shuffle your library",
        MagicTiming.Token,
        "Search"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = ARG.amount(matcher);
            final MagicTargetFilter<MagicCard> filter = matcher.cards(matcher.group("card") + " from your library");
            final List<MagicPermanentAction> mods = ARG.mods(matcher);
            return (game, event) -> game.addEvent(new MagicSearchOntoBattlefieldEvent(
                event,
                new MagicFromCardFilterChoice(
                    filter,
                    amount,
                    true,
                    "to put onto the battlefield"
                ),
                mods
            ));
        }
    },
    FromHandToBattlefield(
        "put (?<card>[^\\.]*hand) onto the battlefield" + ARG.MODS,
        MagicTiming.Token,
        "Put"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicTargetChoice choice = new MagicTargetChoice(getHint(matcher), matcher.group("card"), matcher::targets);
            final List<MagicPermanentAction> mods = ARG.mods(matcher);
            return (game, event) -> game.addEvent(new MagicPutOntoBattlefieldEvent(
                event,
                choice,
                mods
            ));
        }
    },
    Reanimate(
        "return " + ARG.GRAVEYARD_CARDS + " to the battlefield" + ARG.MODS,
        MagicTargetHint.None,
        MagicGraveyardTargetPicker.PutOntoBattlefield,
        MagicTiming.Token,
        "Reanimate"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final List<MagicPermanentAction> mods = ARG.mods(matcher);
            final Function<MagicEvent, List<MagicCard>> cards = ARG.cards(matcher);
            return (game, event) -> {
                for (final MagicCard it : cards.apply(event)) {
                    game.doAction(new ReanimateAction(
                        it,
                        event.getPlayer(),
                        mods
                    ));
                }
            };
        }
    },
    Reanimate2(
        "put " + ARG.GRAVEYARD_CARDS + " onto the battlefield under your control" + ARG.MODS,
        MagicTargetHint.None,
        MagicGraveyardTargetPicker.PutOntoBattlefield,
        MagicTiming.Token,
        "Reanimate"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return Reanimate.getAction(matcher);
        }
    },
    TapOrUntapChosen(
        "tap or untap " + ARG.CHOICE,
        MagicTargetHint.None,
        MagicTapTargetPicker.TapOrUntap,
        MagicTiming.Tapping,
        "Tap/Untap",
        (game, event) -> event.processTargetPermanent(game, perm -> game.addEvent(new MagicTapOrUntapEvent(event.getSource(), perm)))
    ),
    TapParalyze(
        "tap " + ARG.PERMANENTS + "( and it|\\. RN|\\. it|\\. Those creatures|\\. That " + ARG.THING + ") (doesn't|don't) untap during (its|their) controller('s|s') next untap step(s)?",
        MagicTargetHint.Negative,
        MagicTapTargetPicker.Tap,
        MagicTiming.Tapping,
        "Tap"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new TapAction(it));
                    game.doAction(ChangeStateAction.Set(
                        it,
                        MagicPermanentState.DoesNotUntapDuringNext
                    ));
                }
            };
        }
    },
    TapRemains(
        "tap " + ARG.PERMANENTS + "\\. (It|That " + ARG.THING + ") doesn't untap during its controller's untap step for as long as SN remains tapped.",
        MagicTargetHint.Negative,
        MagicTapTargetPicker.Tap,
        MagicTiming.Tapping,
        "Tap"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new TapAction(it));
                    game.doAction(new AddStaticAction(
                        event.getPermanent(),
                        MagicStatic.AsLongAsCond(it, MagicAbility.DoesNotUntap, MagicCondition.TAPPED_CONDITION)
                    ));
                }
            };
        }
    },
    Tap(
        "tap " + ARG.PERMANENTS,
        MagicTargetHint.Negative,
        MagicTapTargetPicker.Tap,
        MagicTiming.Tapping,
        "Tap"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new TapAction(it));
                }
            };
        }
    },
    Paralyze(
        ARG.PERMANENTS + " doesn't untap during its controller's next untap step",
        MagicTargetHint.Negative,
        new MagicNoCombatTargetPicker(true, true, false),
        MagicTiming.Tapping,
        "Paralyze"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(ChangeStateAction.Set(
                        it,
                        MagicPermanentState.DoesNotUntapDuringNext
                    ));
                }
            };
        }
    },
    Exert(
        ARG.PERMANENTS + " (don't|doesn't) untap during your next untap step",
        MagicTargetHint.Negative,
        new MagicNoCombatTargetPicker(true, true, false),
        MagicTiming.Tapping,
        "Paralyze"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(ChangeStateAction.DoesNotUntapDuringNext(it, event.getPlayer()));
                }
            };
        }
    },
    Untap(
        "untap " + ARG.PERMANENTS,
        MagicTargetHint.Positive,
        MagicTapTargetPicker.Untap,
        MagicTiming.Tapping,
        "Untap"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new UntapAction(it));
                }
            };
        }

        @Override
        public MagicCondition[] getConditions(final RuleMatch matcher) {
            return matcher.group("sn") != null ?
                new MagicCondition[]{new MagicArtificialCondition(MagicCondition.TAPPED_CONDITION)} :
                MagicActivation.NO_COND;
        }
    },
    CreateTokenCopy(
        "(you )?create a token that's a copy of " + ARG.PERMANENTS + "(?= and that's|,|\\.|$)( and that's)?" + ARG.MODS,
        MagicTiming.Token,
        "Token"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            final List<MagicPermanentAction> mods = ARG.mods(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new PlayTokenAction(
                        event.getPlayer(),
                        it,
                        mods
                    ));
                }
            };
        }
    },
    CreateTokens(
        ARG.PLAYERS + "( )?create(s)? " + ARG.AMOUNT + " (?<name>[^\\.]*token(s)?[^\\.]*?(?= that's| for each|,|\\.|$))( that's)?" + ARG.MODS + ARG.EACH,
        MagicTiming.Token,
        "Token"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount tokenCount = ARG.amountObj(matcher);
            final MagicAmount eachCount = ARG.each(matcher);
            final String tokenName = matcher.group("name").replace("tokens", "token");
            final MagicCardDefinition tokenDef = CardDefinitions.getToken(tokenName);
            final List<MagicPermanentAction> mods = ARG.mods(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                final int total = MagicAmount.countEachProduct(tokenCount, eachCount, event);
                if (eachCount != MagicAmountFactory.One) {
                    game.logAppendValue(event.getPlayer(), total);
                }
                for (final MagicPlayer it : players.apply(event)) {
                    for (int i = 0; i < total; i++) {
                        game.doAction(new PlayTokenAction(
                            it,
                            tokenDef,
                            mods
                        ));
                    }
                }
            };
        }
    },
    Mill(
        ARG.PLAYERS + "( )?put(s)? the top " + ARG.AMOUNT + "?( )?card(s)? of (your|his or her) library into (your|his or her) graveyard",
        MagicTiming.Draw,
        "Mill"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount count = ARG.amountObj(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                final int amount = count.getAmount(event);
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new MillLibraryAction(it, amount));
                }
            };
        }
    },
    MillUntil(
        ARG.PLAYERS + "( )?reveal(s)? cards from the top of (your|his or her) library until (you|he or she) reveal(s) "
                + ARG.AMOUNT + "?( )?" + ARG.CARDTYPE + " card(s)?, then puts those cards into (your|his or her) graveyard",
        MagicTiming.Draw,
        "MillUntil"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAmount count = ARG.amountObj(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            final MagicType cardType = ARG.cardType(matcher);
            return (game, event) -> {
                final int amount = count.getAmount(event);
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new MillLibraryUntilAction(it, cardType, amount));
                }
            };
        }
    },
    CantCastSpells(
        ARG.PLAYERS + " can't cast spells this turn",
        MagicTargetHint.Negative,
        MagicTiming.FirstMain,
        "Silence"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                for (final MagicPlayer it : players.apply(event)) {
                    final long playerId = it.getId();
                    game.doAction(new AddStaticAction(new MagicStatic(MagicLayer.Player, MagicStatic.UntilEOT) {
                        @Override
                        public void modPlayer(final MagicPermanent source, final MagicPlayer player) {
                            if (player.getId() == playerId) {
                                player.setState(MagicPlayerState.CantCastSpells);
                            }
                        }
                    }));
                }
            };
        }
    },
    Manifest(
        "manifest the top " + ARG.AMOUNT + "?( )?card(s)? of your library",
        MagicTiming.Token,
        "Manifest"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = ARG.amount(matcher);
            return (game, event) -> game.doAction(new ManifestAction(event.getPlayer(), amount));
        }
    },
    SacrificeSelf(
        "(its controller )?sacrifice(s)? sn",
        MagicTiming.Removal,
        "Sacrifice",
        (game, event) -> game.doAction(new SacrificeAction(event.getPermanent()))
    ),
    SacrificeEndStep(
        "(its controller )?sacrifice(s)? " + ARG.PERMANENTS + " at the beginning of the next end step",
        MagicTiming.Removal,
        "Sacrifice"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddTriggerAction(it, AtEndOfTurnTrigger.Sacrifice));
                }
            };
        }
    },
    SacrificeEndCombat(
        "(its controller )?sacrifice(s)? " + ARG.PERMANENTS + " at end of combat",
        MagicTiming.Removal,
        "Sacrifice"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddTriggerAction(it, AtEndOfCombatTrigger.Sacrifice));
                }
            };
        }
    },
    SacrificeChosen(
        ARG.PLAYERS + "( )?sacrifice(s)? (?<another>another )?(" + ARG.AMOUNT + " )?" + ARG.WORDRUN,
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Sacrifice"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            if (matcher.group("pn") != null && ARG.wordrun(matcher).equalsIgnoreCase("it")) {
                // there is nothing to choose, but only its controller can sacrifice it
                return (game, event) -> {
                    if (event.getSource().isPermanent() &&
                        event.getPermanent().isValid() &&
                        event.getPermanent().isController(event.getPlayer())) {
                        game.doAction(new SacrificeAction(event.getPermanent()));
                    }
                };
            }
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            final int amt = ARG.amount(matcher);
            final String chosen = EnglishPlural.describeOne(ARG.wordrun(matcher)) + " you control";
            final MagicTargetFilter<MagicPermanent> regular = matcher.permanents(ARG.wordrun(matcher) + " you control");
            final MagicTargetFilter<MagicPermanent> filter = matcher.group("another") != null ?
                new MagicOtherPermanentTargetFilter(regular) : regular;
            final MagicTargetChoice choice = new MagicTargetChoice(
                filter,
                ("aeiou".indexOf(chosen.charAt(0)) >= 0 ? "an " : "a ") + chosen
            );
            return (game, event) -> {
                for (final MagicPlayer it : players.apply(event)) {
                    for (int i = 0; i < amt; i++) {
                        game.addEvent(new MagicSacrificePermanentEvent(event.getSource(), it, choice));
                    }
                }
            };
        }
    },
    Scry1(
        "(pn )?scry 1",
        MagicTiming.Draw,
        "Scry"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return (game, event) -> game.addEvent(new MagicScryEvent(event));
        }
    },
    Surveil1(
        "(pn )?surveil 1",
        MagicTiming.Draw,
        "Surveil"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return (game, event) -> game.addEvent(new MagicSurveilEvent(event));
        }
    },
    PseudoScry(
        "Look at the top card of your library\\. You may put that card on the bottom of your library",
        MagicTiming.Draw,
        "Scry"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return (game, event) -> game.addEvent(MagicScryEvent.Pseudo(event));
        }
    },
    TutorTopReveal(
        "Look at the top " + ARG.AMOUNT + " cards of your library. You may reveal a(n)? " + ARG.WORDRUN + " from among them and put it into your hand\\. " +
        "(Then )?Put the rest on the bottom of your library in any order",
        MagicTiming.Draw,
        "Look"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = ARG.amount(matcher);
            final MagicTargetFilter<MagicCard> filter = matcher.cards(ARG.wordrun(matcher) + " from your library");
            return (game, event) -> game.addEvent(MagicTutorTopEvent.look(event, amount, filter));
        }
    },
    TutorTopBottom(
        "Look at the top " + ARG.AMOUNT + " cards of your library. Put " + ARG.AMOUNT2 + " of (them|those cards) into your hand and the (other|rest) on the bottom of your library( in any order)?",
        MagicTiming.Draw,
        "Look"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int n = ARG.amount(matcher);
            final int h = ARG.amount2(matcher);
            return (game, event) -> game.addEvent(MagicTutorTopEvent.toBottom(event, n, h));
        }
    },
    TutorTopGraveyard(
        "Look at the top " + ARG.AMOUNT + " cards of your library. Put " + ARG.AMOUNT2 + " of them into your hand and the (other|rest) into your graveyard",
        MagicTiming.Draw,
        "Look"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int n = ARG.amount(matcher);
            final int h = ARG.amount2(matcher);
            return (game, event) -> game.addEvent(MagicTutorTopEvent.toGraveyard(event, n, h));
        }
    },
    LoseGame(
        ARG.PLAYERS + " lose(s)? the game",
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Lose"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new LoseGameAction(it, LoseGameAction.EFFECT_REASON));
                }
            };
        }
    },
    PayLose(
        "At the beginning of your next upkeep, pay " + ARG.MANACOST + "\\. If you don't, you lose the game",
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Lose"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final String cost = ARG.manacost(matcher);
            return (game, event) -> {
                game.doAction(new AddTriggerAction(
                    AtYourUpkeepTrigger.PayOrLose(
                        event.getSource(),
                        event.getPlayer(),
                        cost
                    )
                ));
            };
        }
    },
    WinGame(
        ARG.PLAYERS + " win(s)? the game",
        MagicTargetHint.Positive,
        MagicTiming.Removal,
        "Win"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new LoseGameAction(it.getOpponent(), LoseGameAction.EFFECT_REASON));
                }
            };
        }
    },
    /*
    Scry(
        "(pn )?scry (?<amount>[0-9]+)",
        MagicTiming.Draw,
        "Scry"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = Integer.parseInt(matcher.group("amount"));
            return (final MagicGame game, final MagicEvent event) -> {
                game.addEvent(new MagicScryXEvent(event.getSource(),event.getPlayer(),amount));
            };
        }
    },
    LookHand(
        "look at " + ARG.CHOICE + "'s hand",
        MagicTargetHint.Negative,
        MagicTiming.Flash,
        "Look"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return (final MagicGame game, final MagicEvent event) -> {
                event.processTargetPlayer(game, (final MagicPlayer player) -> {
                    game.doAction(new MagicRevealAction(player.getHand()));
                });
            };
        }
    },
    */
    Regenerate(
        "regenerate " + ARG.PERMANENTS,
        MagicTargetHint.Positive,
        MagicRegenerateTargetPicker.create(),
        MagicTiming.Pump,
        "Regen"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new RegenerateAction(it));
                }
            };
        }

        @Override
        public MagicCondition[] getConditions(final RuleMatch matcher) {
            return matcher.group("sn") != null ?
                new MagicCondition[]{MagicCondition.CAN_REGENERATE_CONDITION} :
                MagicActivation.NO_COND;
        }
    },
    SwitchPT(
        "switch " + ARG.PERMANENTS + "'s power and toughness until end of turn",
        MagicTargetHint.None,
        MagicDefaultPermanentTargetPicker.create(),
        MagicTiming.Pump,
        "Switch"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddStaticAction(it, MagicStatic.SwitchPT));
                }
            };
        }
    },
    ShuffleSelf(
        "(shuffle sn|sn's owner shuffles it) into (its owner's|his or her) library",
        MagicTiming.Removal,
        "Shuffle",
        (game, event) -> {
            final MagicSource source = event.getSource();
            if (source.isPermanent()) {
                game.doAction(new RemoveFromPlayAction(event.getPermanent(), MagicLocationType.OwnersLibrary));
            } else {
                game.doAction(new ChangeCardDestinationAction(event.getCardOnStack(), MagicLocationType.OwnersLibrary));
            }
        }
    ),
    ShuffleYourLibrary(
        "shuffle your library",
        MagicTiming.None,
        "Shuffle",
        (game, event) -> game.doAction(new ShuffleLibraryAction(event.getPlayer()))
    ),
    AttachSelf(
        "attach sn to " + ARG.PERMANENTS,
        MagicTargetHint.Positive,
        MagicPumpTargetPicker.create(),
        MagicTiming.Pump,
        "Attach"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AttachAction(event.getPermanent(), it));
                }
            };
        }
    },
    TurnFaceDown(
        "turn " + ARG.PERMANENTS + " face down",
        MagicTiming.Tapping,
        "Face Down"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new TurnFaceDownAction(it));
                }
            };
        }
    },
    TurnFaceUp(
        "turn " + ARG.PERMANENTS + " face up",
        MagicTiming.Tapping,
        "Face Up"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new TurnFaceUpAction(it));
                }
            };
        }
    },
    FlipSelf(
        "flip sn",
        MagicTiming.Pump,
        "Flip",
        (game, event) -> game.doAction(new FlipAction(event.getPermanent()))
    ),
    Transform(
        "transform " + ARG.PERMANENTS,
        MagicTiming.Pump,
        "Transform"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new TransformAction(it));
                }
            };
        }
    },
    Populate(
        "populate",
        MagicTiming.Token,
        "Populate",
        (game, event) -> game.addEvent(new MagicPopulateEvent(event.getSource()))
    ),
    Cipher(
        "cipher",
        MagicTiming.Main,
        "Cipher",
        (game, event) -> game.doAction(new CipherAction(event.getCardOnStack(), event.getPlayer()))
    ),
    Detain(
        "detain " + ARG.PERMANENTS,
        MagicTargetHint.Negative,
        new MagicNoCombatTargetPicker(true, true, false),
        MagicTiming.FirstMain,
        "Detain"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new DetainAction(event.getPlayer(), it));
                }
            };
        }
    },
    Goad(
        "goad " + ARG.PERMANENTS,
        MagicTargetHint.Negative,
        MagicMustAttackTargetPicker.create(),
        MagicTiming.FirstMain,
        "Goad"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new GoadAction(event.getPlayer(), it));
                }
            };
        }
    },
    CopySpell(
        "copy " + ARG.CHOICE + "\\. You may choose new targets for (the|that) copy",
        MagicTiming.Spell,
        "Copy",
        (game, event) -> event.processTargetCardOnStack(game, (final MagicCardOnStack item) ->
            game.doAction(new CopyCardOnStackAction(event.getPlayer(), item)))
    ),
    Monstrosity(
        "monstrosity " + ARG.AMOUNT,
        MagicTiming.Pump,
        "Monstrous"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = ARG.amount(matcher);
            return (game, event) -> {
                final MagicPermanent SN = event.getPermanent();
                if (MagicCondition.NOT_MONSTROUS_CONDITION.accept(SN)) {
                    game.doAction(new ChangeCountersAction(event.getPlayer(), SN, MagicCounterType.PlusOne, amount));
                    game.doAction(ChangeStateAction.Set(SN, MagicPermanentState.Monstrous));
                }
            };
        }

        @Override
        public MagicCondition[] getConditions(final RuleMatch matcher) {
            return new MagicCondition[]{
                MagicCondition.NOT_MONSTROUS_CONDITION,
            };
        }
    },
    Rebound(
        "rebound"
    ) {
        private final MagicEventAction EVENT_ACTION = (game, event) -> {
            final MagicCardOnStack spell = event.getCardOnStack();
            if (spell.getFromLocation() == MagicLocationType.OwnersHand) {
                game.doAction(new ChangeCardDestinationAction(spell, MagicLocationType.Exile));
                game.doAction(new AddTriggerAction(new ReboundTrigger(spell.getCard())));
            }
        };

        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return EVENT_ACTION;
        }
    },
    Investigate(
        "investigate",
        MagicTiming.Token,
        "Investigate"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return (game, event) -> game.doAction(new PlayTokenAction(event.getPlayer(), CardDefinitions.getToken("colorless Clue artifact token")));
        }
    },
    BecomesMonarch(
        "you become the monarch"
    ){
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return (game, event) -> game.doAction(new BecomeMonarchAction(event.getPlayer()));
        }
    },
    BecomeBlocked(
        ARG.PERMANENTS + " become(s)? blocked",
        MagicTiming.Block,
        "Block"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(ChangeStateAction.Set(it, MagicPermanentState.Blocked));
                }
            };
        }
    },
    BecomesColor(
        ARG.PERMANENTS + " becomes the color of your choice(?<ueot> until end of turn)?",
        MagicTiming.Pump,
        "Color"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            final MagicEventAction action = matcher.group("ueot") != null ? this::ueot : this::forever;
            return (game, event) ->
                game.addEvent(new MagicEvent(
                    event.getSource(),
                    event.getPlayer(),
                    MagicColorChoice.ALL_INSTANCE,
                    new MagicPermanentList(permanents.apply(event)),
                    action,
                    "Chosen color$."
                ));
        }
        private void ueot(final MagicGame game, final MagicEvent event) {
            for (final MagicPermanent it : event.getRefPermanentList()) {
                game.doAction(new AddStaticAction(it, MagicStatic.BecomesColor(event.getChosenColor(), MagicStatic.UntilEOT)));
            }
        }
        private void forever(final MagicGame game, final MagicEvent event) {
            for (final MagicPermanent it : event.getRefPermanentList()) {
                game.doAction(new AddStaticAction(it, MagicStatic.BecomesColor(event.getChosenColor(), MagicStatic.Forever)));
            }
        }
    },
    BecomesBasicLand(
        ARG.PERMANENTS + " becomes the basic land type of your choice until end of turn",
        MagicTiming.Pump,
        "Land"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) ->
                game.addEvent(new MagicBecomesChosenBasicLand(
                    event.getSource(),
                    event.getPlayer(),
                    new MagicPermanentList(permanents.apply(event))
                ));
        }
    },
    LoseAbilityBecomes(
        "(?<duration>until end of turn, )" + ARG.PERMANENTS + " lose(s)? all abilities and" + PermanentSpecParser.BECOMES + PermanentSpecParser.STILL,
        MagicTiming.Removal,
        "Polymorph"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final PermanentSpecParser spec = new PermanentSpecParser(matcher);
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(spec.getAction(it));
                    game.doAction(new AddStaticAction(it, MagicStatic.LoseAbilities));
                }
            };
        }
    },
    BecomesAlt(
        "(?<duration>until end of turn, )" + ARG.PERMANENTS + PermanentSpecParser.BECOMES + PermanentSpecParser.STILL,
        MagicTiming.Animate,
        "Becomes"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return Becomes.getAction(matcher);
        }

        @Override
        public MagicCondition[] getConditions(final RuleMatch matcher) {
            return Becomes.getConditions(matcher);
        }
    },
    BecomesAddition(
        ARG.PERMANENTS + PermanentSpecParser.BECOMES + PermanentSpecParser.ADDITIONTO + PermanentSpecParser.DURATION,
        MagicTiming.Animate,
        "Becomes"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return Becomes.getAction(matcher);
        }

        @Override
        public MagicCondition[] getConditions(final RuleMatch matcher) {
            return Becomes.getConditions(matcher);
        }
    },
    Becomes(
        ARG.PERMANENTS + PermanentSpecParser.BECOMES + PermanentSpecParser.DURATION + PermanentSpecParser.STILL,
        MagicTiming.Animate,
        "Becomes"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final PermanentSpecParser spec = new PermanentSpecParser(matcher);
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(spec.getAction(it));
                }
            };
        }

        @Override
        public MagicCondition[] getConditions(final RuleMatch matcher) {
            return matcher.group("sn") != null ?
                new MagicCondition[]{MagicCondition.NOT_EXCLUDE_COMBAT_CONDITION} :
                MagicActivation.NO_COND;
        }
    },
    GainProtection(
        ARG.PERMANENTS + " gain(s)? protection from the color of your choice until end of turn",
        MagicTargetHint.Positive,
        MagicTiming.Pump,
        "Protection"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.addEvent(new MagicGainProtectionFromEvent(
                        event.getSource(),
                        event.getPlayer(),
                        it
                    ));
                }
            };
        }
    },
    GainAbilityAlt(
        "(?<ueot>until end of turn), " + ARG.PERMANENTS + " gain(s)? (?<ability>.+?)",
        MagicTargetHint.Positive
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return GainAbility.getAction(matcher);
        }

        @Override
        public MagicTiming getTiming(final RuleMatch matcher) {
            return GainAbility.getTiming(matcher);
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            return GainAbility.getPicker(matcher);
        }

        @Override
        public String getName(final RuleMatch matcher) {
            return GainAbility.getName(matcher);
        }

        @Override
        public MagicCondition[] getConditions(final RuleMatch matcher) {
            return GainAbility.getConditions(matcher);
        }
    },
    GainAbility(
        ARG.PERMANENTS + " gain(s)? (?<ability>.+?)(?<ueot> until end of turn)?",
        MagicTargetHint.Positive
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAbilityList abilityList = matcher.createAbilities(matcher.group("ability"));
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            final boolean duration = matcher.group("ueot") != null ? MagicStatic.UntilEOT : MagicStatic.Forever;
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new GainAbilityAction(it, abilityList, duration));
                }
            };
        }

        @Override
        public MagicTiming getTiming(final RuleMatch matcher) {
            final MagicAbility ability = matcher.createAbilities(matcher.group("ability")).getFirst();
            switch (ability) {
                case Haste:
                case Vigilance:
                    return MagicTiming.FirstMain;
                case FirstStrike:
                case DoubleStrike:
                    return MagicTiming.Block;
                default:
                    return MagicTiming.Pump;
            }
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            final MagicAbility ability = matcher.createAbilities(matcher.group("ability")).getFirst();
            switch (ability) {
                case Deathtouch:
                    return MagicDeathtouchTargetPicker.create();
                case Lifelink:
                    return MagicLifelinkTargetPicker.create();
                case FirstStrike:
                case DoubleStrike:
                    return MagicFirstStrikeTargetPicker.create();
                case Haste:
                    return MagicHasteTargetPicker.create();
                case Indestructible:
                    return MagicIndestructibleTargetPicker.create();
                case Trample:
                    return MagicTrampleTargetPicker.create();
                case Flying:
                    return MagicFlyingTargetPicker.create();
                default:
                    return MagicPumpTargetPicker.create();
            }
        }

        @Override
        public String getName(final RuleMatch matcher) {
            return "+" + capitalize(matcher.group("ability"));
        }

        @Override
        public MagicCondition[] getConditions(final RuleMatch matcher) {
            if (matcher.group("sn") != null) {
                final MagicAbility ability = matcher.createAbilities(matcher.group("ability")).getFirst();
                return new MagicCondition[]{
                    MagicConditionFactory.NoAbility(ability)
                };
            } else {
                return MagicActivation.NO_COND;
            }
        }
    },
    GainAbilityCantBlockSN(
        ARG.PERMANENTS + " can't block SN this turn",
        MagicTargetHint.Negative,
        MagicTiming.Attack,
        "Can't Block"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicTargetFilter<MagicPermanent> filter = ARG.permanentsParse(matcher);
            return (game, event) -> {
                final int pIdx = event.getPlayer().getIndex();
                final CantBlockTrigger trigger = CantBlockTrigger.create(event.getPermanent().getId());
                game.doAction(new AddStaticAction(new MagicStatic(MagicLayer.Game, MagicStatic.UntilEOT) {
                    @Override
                    public void modGame(final MagicPermanent source, final MagicGame game) {
                        for (final MagicPermanent it : filter.filter(game.getPlayer(pIdx))) {
                            it.addAbility(trigger);
                        }
                    }
                }));
            };
        }
    },
    OthersGainAbilityCan(
        ARG.WORDRUN + " other than target permanent (?<ability>can't .+?) this turn",
        MagicTargetHint.Negative
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAbilityList abilityList = matcher.createAbilities(matcher.group("ability"));
            final MagicTargetFilter<MagicPermanent> filter = matcher.permanents(ARG.wordrun(matcher));
            return (outerGame, event) -> {
                for (final MagicPermanent target : event.listTargetPermanent()) {
                    final MagicTargetFilter<MagicPermanent> others = new MagicOtherPermanentTargetFilter(filter, target);
                    final int pIdx = event.getPlayer().getIndex();
                    // also those that enter the battlefield later
                    outerGame.doAction(new AddStaticAction(new MagicStatic(MagicLayer.Game, MagicStatic.UntilEOT) {
                        @Override
                        public void modGame(final MagicPermanent source, final MagicGame game) {
                            for (final MagicPermanent it : others.filter(game.getPlayer(pIdx))) {
                                it.addAbility(abilityList);
                            }
                        }
                    }));
                }
            };
        }
    },
    GainAbilityCan(
        ARG.PERMANENTS + " (?<ability>(can('t)?|attack(s)?) .+?)( this turn)?"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAbilityList abilityList = matcher.createAbilities(matcher.group("ability"));
            final MagicTargetFilter<MagicPermanent> filter = ARG.permanentsParse(matcher);
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                if (filter.isStatic()) {
                    for (final MagicPermanent it : permanents.apply(event)) {
                        game.doAction(new GainAbilityAction(it, abilityList));
                    }
                } else {
                    final int pIdx = event.getPlayer().getIndex();
                    game.doAction(new AddStaticAction(new MagicStatic(MagicLayer.Game, MagicStatic.UntilEOT) {
                        @Override
                        public void modGame(final MagicPermanent source, final MagicGame game) {
                            for (final MagicPermanent it : filter.filter(game.getPlayer(pIdx))) {
                                it.addAbility(abilityList);
                            }
                        }
                    }));
                }
            };
        }

        @Override
        public MagicTiming getTiming(final RuleMatch matcher) {
            final MagicAbility ability = matcher.createAbilities(matcher.group("ability")).getFirst();
            switch (ability) {
                case CannotAttack:
                case AttacksEachTurnIfAble:
                    return MagicTiming.MustAttack;
                case CannotBlock:
                case Unblockable:
                    return MagicTiming.Attack;
                default:
                    return MagicTiming.Pump;
            }
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            final MagicAbility ability = matcher.createAbilities(matcher.group("ability")).getFirst();
            switch (ability) {
                case CannotAttack:
                    return new MagicNoCombatTargetPicker(true, false, false);
                case CannotBlock:
                    return new MagicNoCombatTargetPicker(false, true, false);
                case CannotAttackOrBlock:
                    return new MagicNoCombatTargetPicker(true, true, false);
                case AttacksEachTurnIfAble:
                    return MagicMustAttackTargetPicker.create();
                case Unblockable:
                    return MagicUnblockableTargetPicker.create();
                default:
                    return MagicDefaultTargetPicker.create();
            }
        }

        @Override
        public MagicTargetHint getHint(final RuleMatch matcher) {
            final MagicAbility ability = matcher.createAbilities(matcher.group("ability")).getFirst();
            if (ability.getName().contains("be blocked")) {
                return MagicTargetHint.Positive;
            } else {
                return MagicTargetHint.Negative;
            }
        }

        @Override
        public String getName(final RuleMatch matcher) {
            return capitalize(matcher.group("ability"));
        }

        @Override
        public MagicCondition[] getConditions(final RuleMatch matcher) {
            return GainAbility.getConditions(matcher);
        }
    },
    LoseAbility(
        ARG.PERMANENTS + " lose(s)? (?<ability>.+?)(?<ueot> until end of turn)?",
        MagicTargetHint.Negative
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicAbilityList abilityList = matcher.createAbilities(matcher.group("ability"));
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            final boolean duration = matcher.group("ueot") != null ? MagicStatic.UntilEOT : MagicStatic.Forever;
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new LoseAbilityAction(it, abilityList, duration));
                }
            };
        }

        @Override
        public MagicTiming getTiming(final RuleMatch matcher) {
            return GainAbility.getTiming(matcher);
        }

        @Override
        protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
            final MagicAbility ability = matcher.createAbilities(matcher.group("ability")).getFirst();
            return new MagicLoseAbilityTargetPicker(ability);
        }

        @Override
        public String getName(final RuleMatch matcher) {
            return "-" + capitalize(matcher.group("ability"));
        }

        @Override
        public MagicCondition[] getConditions(final RuleMatch matcher) {
            if (matcher.group("sn") != null) {
                final MagicAbility ability = matcher.createAbilities(matcher.group("ability")).getFirst();
                return new MagicCondition[]{
                    MagicConditionFactory.HasAbility(ability)
                };
            } else {
                return MagicActivation.NO_COND;
            }
        }
    },
    NoCombatDamage(
        ARG.IT + " assigns no combat damage this turn"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, MagicPermanent> getPermanent = ARG.itPermanent(matcher);
            return (game, event) -> {
                game.doAction(ChangeStateAction.Set(
                    getPermanent.apply(event),
                    MagicPermanentState.NoCombatDamage
                ));
            };
        }
    },
    GainControlRemainsTapped(
        "gain control of " + ARG.PERMANENTS + " for as long as you control SN and SN remains tapped",
        MagicTargetHint.Negative,
        MagicExileTargetPicker.create(),
        MagicTiming.Removal,
        "Control"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddStaticAction(
                        event.getPermanent(),
                        MagicStatic.ControlAsLongAsYouControlSourceAndSourceIsTapped(
                            event.getPlayer(),
                            it
                        )
                    ));
                }
            };
        }
    },
    GainControlControl(
        "gain control of " + ARG.PERMANENTS + " for as long as you control SN",
        MagicTargetHint.Negative,
        MagicExileTargetPicker.create(),
        MagicTiming.Removal,
        "Control"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddStaticAction(
                        event.getPermanent(),
                        MagicStatic.ControlAsLongAsYouControlSource(
                            event.getPlayer(),
                            it
                        )
                    ));
                }
            };
        }
    },
    GainControlRemainsOnBattlefield(
        "gain control of " + ARG.PERMANENTS + " for as long as SN remains on the battlefield",
        MagicTargetHint.Negative,
        MagicExileTargetPicker.create(),
        MagicTiming.Removal,
        "Control"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new AddStaticAction(
                        event.getPermanent(),
                        MagicStatic.ControlAsLongAsSourceIsOnBattlefield(
                            event.getPlayer(),
                            it
                        )
                    ));
                }
            };
        }
    },
    GainControl(
        "gain control of " + ARG.PERMANENTS + "(?<ueot> until end of turn)?",
        MagicTargetHint.Negative,
        MagicExileTargetPicker.create(),
        MagicTiming.Removal,
        "Control"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final boolean duration = matcher.group("ueot") != null ? MagicStatic.UntilEOT : MagicStatic.Forever;
            final Function<MagicEvent, List<MagicPermanent>> permanents = ARG.permanents(matcher);
            return (game, event) -> {
                for (final MagicPermanent it : permanents.apply(event)) {
                    game.doAction(new GainControlAction(event.getPlayer(), it, duration));
                }
            };
        }
    },
    Clash(
        "clash with an opponent. If you win, (?<effect>.*)",
        MagicTiming.None,
        "Clash"
    ) {
        @Override
        public MagicChoice getChoice(final RuleMatch matcher) {
            final MagicSourceEvent e = matcher.createEffect(matcher.group("effect"));
            return e.getChoice();
        }

        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicSourceEvent e = matcher.createEffect(matcher.group("effect"));
            final MagicEventAction act = e.getAction();
            return (game, event) -> MagicClashEvent.EventAction(act).executeEvent(game, event);
        }
    },
    FlipCoin(
        "Flip a coin\\.( If you win the flip, (?<win>.*?))?( If you lose the flip, (?<lose>.*))?"
    ) {
        @Override
        public MagicChoice getChoice(final RuleMatch matcher) {
            final String[] alts = {"win", "lose"};
            for (final String alt : alts) {
                final String effect = matcher.group(alt);
                if (effect != null) {
                    final MagicSourceEvent e = matcher.createEffect(effect);
                    if (e.getChoice().isValid()) {
                        throw new RuntimeException("flip effect should not have choice: \"" + effect + "\"");
                    }
                }
            }
            return MagicChoice.NONE;
        }

        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final MagicEventAction winAction = matcher.group("win") != null ?
                matcher.createEffect(matcher.group("win")).getAction() :
                MagicEventAction.NONE;

            final MagicEventAction loseAction = matcher.group("lose") != null ?
                matcher.createEffect(matcher.group("lose")).getAction() :
                MagicEventAction.NONE;

            return (game, event) -> game.addEvent(new MagicCoinFlipEvent(event, winAction, loseAction));
        }

        @Override
        public MagicTiming getTiming(final RuleMatch matcher) {
            final MagicSourceEvent e = matcher.group("win") != null ?
                matcher.createEffect(matcher.group("win")) :
                matcher.createEffect(matcher.group("lose"));
            return e.getTiming();
        }

        @Override
        public String getName(final RuleMatch matcher) {
            final MagicSourceEvent e = matcher.group("win") != null ?
                matcher.createEffect(matcher.group("win")) :
                matcher.createEffect(matcher.group("lose"));
            return e.getName();
        }
    },
    Poison(
        ARG.PLAYERS + " get(s)? " + ARG.AMOUNT + " poison counter(s)?",
        MagicTargetHint.Negative,
        MagicTiming.Removal,
        "Poison"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = ARG.amount(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new ChangeCountersAction(event.getPlayer(), it, MagicCounterType.Poison, amount));
                }
            };
        }
    },
    Energy(
        ARG.PLAYERS + "( )?get(s)? " + ARG.ENERGY + ARG.EACH,
        MagicTargetHint.Positive,
        MagicTiming.Pump,
        "Energy"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = ARG.energy(matcher);
            final MagicAmount eachCount = ARG.each(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                final int multiplier = eachCount.getPositiveAmount(event);
                final int total = amount * multiplier;
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new ChangeCountersAction(event.getPlayer(), it, MagicCounterType.Energy, total));
                }
            };
        }
    },
    Experience(
        ARG.PLAYERS + " get(s)? " + ARG.AMOUNT + " experience counter(s)?",
        MagicTargetHint.Positive,
        MagicTiming.Pump,
        "Experience"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = ARG.amount(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new ChangeCountersAction(event.getPlayer(), it, MagicCounterType.Experience, amount));
                }
            };
        }
    },
    ExtraTurn(
        ARG.PLAYERS + "( )?take(s)? " + ARG.AMOUNT + " extra turn(s)? after this one",
        MagicTargetHint.Positive,
        MagicTiming.SecondMain,
        "+Turn"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int amount = ARG.amount(matcher);
            final Function<MagicEvent, List<MagicPlayer>> players = ARG.players(matcher);
            return (game, event) -> {
                for (final MagicPlayer it : players.apply(event)) {
                    game.doAction(new ChangeExtraTurnsAction(it, amount));
                }
            };
        }
    },
    CastFreeSpell(
        "(cast|play) " + ARG.CARDS + " without paying its mana cost(?<exile>\\. If (that card|a card cast this way) would be put into (your|a) graveyard this turn, exile it instead)?",
        MagicTargetHint.None,
        MagicGraveyardTargetPicker.PutOntoBattlefield,
        MagicTiming.Token,
        "Cast"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final Function<MagicEvent, List<MagicCard>> cards = ARG.cards(matcher);
            final MagicLocationType from = MagicLocationType.create(ARG.cardsText(matcher));
            final MagicLocationType to = matcher.group("exile") != null ? MagicLocationType.Exile : MagicLocationType.Graveyard;
            return (game, event) -> {
                for (final MagicCard it : cards.apply(event)) {
                    game.doAction(CastCardAction.WithoutManaCost(
                        event.getPlayer(),
                        it,
                        from,
                        to
                    ));
                }
            };
        }
    },
    Ascend(
        "ascend"
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            return (game, event) -> {
                if (!event.getPlayer().hasState(MagicPlayerState.CitysBlessing) &&
                        event.getPlayer().getNrOfPermanents() >= 10) {
                    game.doAction(new ChangePlayerStateAction(event.getPlayer(), MagicPlayerState.CitysBlessing));
                }
            };
        }

    },
    Adapt(
        "adapt " + ARG.NUMBER
    ) {
        @Override
        public MagicEventAction getAction(final RuleMatch matcher) {
            final int n = ARG.number(matcher);
            return (game, event) -> {
                final MagicPermanent permanent = event.getPermanent();
                if (permanent.getCounters(MagicCounterType.PlusOne) == 0) {
                    game.doAction(new ChangeCountersAction(event.getPlayer(), permanent, MagicCounterType.PlusOne, n));
                }
            };
        }
    },
    ;

    private final Pattern pattern;
    private final MagicTargetHint hint;
    private final MagicEventAction action;
    private final MagicTargetPicker<?> picker;
    private final MagicTiming timing;
    private final String name;
    // not about the source of the effect
    private final boolean independent;

    private MagicRuleEventAction(final String aPattern) {
        this(aPattern, MagicTargetHint.None, MagicDefaultTargetPicker.create(), MagicTiming.None, "", MagicEventAction.NONE);
    }

    private MagicRuleEventAction(final String aPattern, final MagicTargetHint aHint) {
        this(aPattern, aHint, MagicDefaultTargetPicker.create(), MagicTiming.None, "", MagicEventAction.NONE);
    }

    private MagicRuleEventAction(final String aPattern, final MagicTiming timing) {
        this(aPattern, MagicTargetHint.None, MagicDefaultTargetPicker.create(), timing, "", MagicEventAction.NONE);
    }

    private MagicRuleEventAction(final String aPattern, final MagicTiming aTiming, final String aName) {
        this(aPattern, MagicTargetHint.None, MagicDefaultTargetPicker.create(), aTiming, aName, MagicEventAction.NONE);
    }

    private MagicRuleEventAction(final String aPattern, final MagicTiming aTiming, final String aName, final MagicEventAction aAction) {
        this(aPattern, MagicTargetHint.None, MagicDefaultTargetPicker.create(), aTiming, aName, aAction);
    }

    private MagicRuleEventAction(
        final String aPattern,
        final MagicTargetHint aHint,
        final MagicTargetPicker<?> aPicker,
        final MagicTiming aTiming,
        final String aName
    ) {
        this(aPattern, aHint, aPicker, aTiming, aName, MagicEventAction.NONE);
    }

    private MagicRuleEventAction(
        final String aPattern,
        final MagicTargetHint aHint,
        final MagicTiming aTiming,
        final String aName
    ) {
        this(aPattern, aHint, MagicDefaultTargetPicker.create(), aTiming, aName, MagicEventAction.NONE);
    }

    private MagicRuleEventAction(
        final String aPattern,
        final MagicTargetHint aHint,
        final MagicTiming aTiming,
        final String aName,
        final MagicEventAction aAction
    ) {
        this(aPattern, aHint, MagicDefaultTargetPicker.create(), aTiming, aName, aAction);
    }

    private MagicRuleEventAction(
        final String aPattern,
        final MagicTargetHint aHint,
        final MagicTargetPicker<?> aPicker,
        final MagicTiming aTiming,
        final String aName,
        final MagicEventAction aAction
    ) {
        pattern = Pattern.compile(aPattern + "(\\.|,)?", Pattern.CASE_INSENSITIVE);
        hint = aHint;
        picker = aPicker;
        timing = aTiming;
        name = aName;
        action = aAction;
        independent = !pattern.toString().contains("sn");
    }

    public boolean matches(final String rule) {
        return pattern.matcher(rule).matches();
    }

    public final MagicTargetPicker<?> getTargetPicker(final RuleMatch matcher) {
        try {
            return matcher.group("choice") != null ? getPicker(matcher) : MagicDefaultTargetPicker.create();
        } catch (IllegalArgumentException e) {
            return MagicDefaultTargetPicker.create();
        }
    }

    protected MagicTargetPicker<?> getPicker(final RuleMatch matcher) {
        return picker;
    }

    public MagicEventAction getAction(final RuleMatch matcher) {
        return action;
    }

    public MagicTiming getTiming(final RuleMatch matcher) {
        return timing;
    }

    public String getName(final RuleMatch matcher) {
        return name;
    }

    public MagicTargetHint getHint(final RuleMatch matcher) {
        return hint;
    }

    public boolean isIndependent() {
        return independent;
    }

    public MagicChoice getChoice(final RuleMatch matcher) {
        try {
            return matcher.group("choice") != null  ? new MagicTargetChoice(getHint(matcher), matcher.group("choice"), matcher::targets) :
                   matcher.group("tpchoice") != null ? new MagicTargetChoice(getHint(matcher), matcher.group("tpchoice"), matcher::targets) :
                   MagicChoice.NONE;
        } catch (IllegalArgumentException e) {
            return MagicChoice.NONE;
        }
    }

    public MagicCondition[] getConditions(final RuleMatch matcher) {
        return MagicActivation.NO_COND;
    }

    public String getEffect(final RuleMatch matcher) {
        return "";
    }

    public String getCost(final RuleMatch matcher) {
        return "";
    }

    public boolean isOptional() {
        return false;
    }

    public boolean isPenalty() {
        return false;
    }

    public MagicChoiceFactory getChoiceFactory(final RuleMatch matcher, final MagicChoice choice, final MagicMatchedCostEvent cost) {
        return (source, player, ref) -> {
            return choice;
        };
    }

    public String getEventDesc(final RuleMatch matcher, final String playerRule, final String contextRule) {
        return capitalize(playerRule);
    }

    public static MagicRuleEventAction match(final String rule) {
        for (final MagicRuleEventAction ruleAction : MagicRuleEventAction.values()) {
            if (ruleAction.matches(rule)) {
                return ruleAction;
            }
        }
        throw new RuntimeException("unknown effect \"" + rule + "\"");
    }

    public static String capitalize(final String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    public RuleMatch matched(final String rule) {
        final Matcher matcher = pattern.matcher(rule);
        final boolean matches = matcher.matches();
        if (!matches) {
            throw new RuntimeException("unknown effect: \"" + rule + "\"");
        }
        return RuleMatch.of(matcher);
    }

    public static final Pattern TARGET_REFERENCE = Pattern.compile("\\*([^*]+)\\*");

    /** The effect of a part after the first, in which whatever is between asterisks is the target of the first part. */
    public static String getRider(final String part) {
        final Matcher matcher = TARGET_REFERENCE.matcher(part);
        final String rider = matcher.find() && matcher.group().contains("player") ?
            matcher.replaceAll("target player") :
            matcher.replaceAll("target permanent");
        return rider.replaceAll("^(and|then|Then|If you do,) ", "");
    }

    /** What happens if {@link #UnlessTheyPay} is not paid is an effect of its own. */
    public static MagicSourceEvent unlessTheyPay(final RuleMatch matcher, final MagicSourceEvent penalty) {
        if (penalty.getChoice().isValid()) {
            throw new RuntimeException("penalty effect should not have choice: \"" + matcher.group() + "\"");
        }
        return new MagicUnlessPaidEvent(
            penalty,
            MagicManaCost.create(ARG.manacost(matcher)),
            matcher.group("payer").equals("he or she") && ARG.wordrun(matcher).toLowerCase(Locale.ENGLISH).startsWith("each opponent ")
        );
    }

    /** Asks for a cost, which is paid on resolution. How much mana it is does not change after asking. */
    private static MagicChoiceFactory mayPay(final String text, final MagicMatchedCostEvent cost, final String then, final MagicChoice choice) {
        final String pnMayPay = capitalize(text).replaceFirst("\\.$", "");
        return (source, player, ref) -> {
            final MagicChoice payment = cost.getEvent(source).getChoice();
            final MagicManaCost mana = payment instanceof MagicPayManaCostChoice ? ((MagicPayManaCostChoice)payment).getCost() : null;
            return new MagicMayChoice(
                MagicMessage.replaceName((mana != null ? "Pay " + mana.getText() : pnMayPay) + then, source, player, ref),
                new MagicMayChoice.Cost() {
                    @Override
                    public MagicEvent getEvent(final MagicSource it, final MagicPlayer payer) {
                        return mana != null ? new MagicPayManaCostEvent(it, mana) : cost.getEvent(it);
                    }
                },
                choice
            );
        };
    }

    /** Also removes the asterisks from the parts. */
    static MagicEventAction computeEventAction(final MagicEventAction main, final String[] part, final List<MagicSourceEvent> riders) {
        if (riders.isEmpty()) {
            return main;
        }
        final MagicEventAction[] acts = new MagicEventAction[part.length];
        acts[0] = main;
        for (int i = 1; i < part.length; i++) {
            final Matcher matcher = TARGET_REFERENCE.matcher(part[i]);
            final MagicSourceEvent rider = riders.get(i - 1);

            //rider cannot have choices
            if (!matcher.find() && rider.getChoice().isValid()) {
                throw new RuntimeException("rider should not have choice: \"" + part[i] + "\"");
            }
            if (rider.getEventChoice() instanceof MagicMayChoice) {
                throw new RuntimeException("rider should not have choice: \"" + part[i] + "\"");
            }

            acts[i] = rider.getEventAction();
            part[i] = matcher.replaceAll("$1");
        }
        return MagicEventActionFactory.compose(acts);
    }

    public static String personalizeWithChoice(final MagicChoice choice, final String text) {
        return personalize(addChoiceIndicator(choice, text));
    }

    /** what follows "you", and what it is for PN */
    private static final Map<String, String> AFTER_YOU = table(new String[][]{
        {"discard ", "discards "},
        {"draw ", "draws "},
        {"put ", "puts "},
        {"create ", "creates "},
        {"Create ", "creates "},
        {"don't", "doesn't"},
        {"do", "does"},
        {"win", "wins"},
        {"have ", "has "},
        {"cast ", "casts "},
        {"gain ", "gains "},
        {"lose ", "loses "},
        {"become ", "becomes "},
        {"own", "owns"},
        {"control", "controls"},
        {"both own and control", "both owns and controls"},
        {"gained ", "gained "},
        {"attacked ", "attacked "},
        {"controlled", "controlled"},
        {"may ", "may "},
        {"get ", "gets "},
        {"pay ", "pays "}
    });

    /** the other matches of PERSONAL in lower case, the space is the one after "choose one" */
    private static final Map<String, String> OTHER_PERSONAL = table(new String[][]{
        {"you", "PN"},
        {"your ", "PN's "},
        {"you're ", "PN is "},
        {"discard ", "discards "},
        {"reveal ", "reveals "},
        {"draw ", "PN draws "},
        {"put ", "PN puts "},
        {"create ", "PN creates "},
        {"sacrifice ", "PN sacrifices "},
        {"search your ", "PN searches his or her "},
        {"shuffle your ", "PN shuffles his or her "},
        {" ", "$ "}
    });

    private static final Pattern PERSONAL = Pattern.compile(
        "[Yy]ou (?<verb>" + AFTER_YOU.keySet().stream().map(verb -> verb.endsWith(" ") ? verb : verb + "\\b").collect(Collectors.joining("|")) + ")" +
        "|[Yy]our |[Yy]ou're |(?<=to |than )you\\b" +
        "|discard |(?<!may )(reveal |[Dd]raw |[Pp]ut )|[Cc]reate |[Ss]acrifice " +
        "|[Ss]earch your |[Ss]huffle your |(?<=[Cc]hoose one) "
    );

    private static Map<String, String> table(final String[][] entries) {
        final Map<String, String> table = new LinkedHashMap<>();
        for (final String[] entry : entries) {
            table.put(entry[0], entry[1]);
        }
        return table;
    }

    public static String personalize(final String text) {
        final StringBuilder result = new StringBuilder();
        final Matcher matcher = PERSONAL.matcher(text);
        int done = 0;
        while (matcher.find()) {
            final String verb = matcher.group("verb");
            result.append(text, done, matcher.start());
            result.append(verb != null ? "PN " + AFTER_YOU.get(verb) : OTHER_PERSONAL.get(matcher.group().toLowerCase(Locale.ENGLISH)));
            done = matcher.end();
        }
        return result.append(text, done, text.length()).toString();
    }

    public static String mayTense(final String text) {
        return text
            .replaceAll("PN's hand ", "his or her hand ")
            .replaceAll("PN searches ", "search ")
            .replaceAll("PN shuffles ", "shuffle ")
            .replaceAll("PN draws ", "draw ")
            .replaceAll("(D|d)iscards ", "$1iscard ")
            .replaceAll("(D|d)raws ", "$1raw ")
            .replaceAll("(S|s)acrifices ", "$1acrifice ")
            .replaceAll("(G|g)ains ", "$1ain ")
            .replaceAll("(L|l)oses ", "$1lose ")
            .replaceAll("PN puts ", "put ")
            .replaceAll("reveals ", "reveal ")
            .replaceAll("you don't", "he or she doesn't")
            .replaceFirst("^PN ", "")
            ;
    }

    public static String addChoiceIndicator(final MagicChoice choice, final String text) {
        final MagicTargetChoice tchoice = choice.getTargetChoice();
        if (tchoice.isValid()) {
            final Pattern p = Pattern.compile(Pattern.quote(tchoice.getTargetDescription()) + "('s)?", Pattern.CASE_INSENSITIVE);
            final Matcher m = p.matcher(text);
            return m.replaceFirst("$0\\$");
        } else if (choice.isValid()) {
            //replace final period with target indicator and period
            return text.replaceAll("\\.$", "\\$.");
        } else {
            return text;
        }
    }

    private static final Pattern THIS_THAT = Pattern.compile(
        "\\b(?<this>[Tt]his)(?<![Aa]ctivate this) " + ARG.THING + "\\b" +
        "|\\b[Tt]hat (" + ARG.THING + "\\b|" + ARG.PLAYER + "(?! controls)(?=[ .]))"
    );

    private static final Pattern TARGET = Pattern.compile("(?<!becomes? the )\\b[Tt]arget\\b");

    /**
     * Replaces "this creature" by SN and "that creature" by RN, but not in front of or inside quotes. The text may be a
     * whole ability, in which the target of an event is not a target of the effect, so what follows is still about the event.
     */
    public static String renameThisThat(final String text) {
        final Matcher target = TARGET.matcher(text);
        // after it "that" is about the target
        final int firstTarget = target.find() ? target.start() : text.length();
        final int lastQuote = text.lastIndexOf('"');
        final int lastQuoteBeforeTarget = text.lastIndexOf('"', firstTarget);

        final StringBuilder result = new StringBuilder();
        final Matcher matcher = THIS_THAT.matcher(text);
        int done = 0;
        while (matcher.find()) {
            final boolean isThis = matcher.group("this") != null;
            if (isThis ? matcher.start() > lastQuote : matcher.start() > lastQuoteBeforeTarget && matcher.start() < firstTarget) {
                result.append(text, done, matcher.start()).append(isThis ? "SN" : "RN");
                done = matcher.end();
            }
        }
        return result.append(text, done, text.length()).toString();
    }

    private static String concat(final String part0, final String[] parts) {
        final StringBuilder res = new StringBuilder(part0);
        for (int i = 1; i < parts.length; i++) {
            res.append(' ').append(parts[i]);
        }
        return res.toString();
    }

    public static MagicSourceEvent create(final String text) {
        return RulesText.parser().effect(text);
    }

    /**
     * Creates an effect from what a regex or a grammar found in its text.
     *
     * @param part the text of the effect and of each rider
     * @param costRuleAction says if the effect is optional or has a cost, or is the same as ruleAction
     * @param matchedCost MagicRegularCostEvent.NONE if there is no cost
     */
    public static MagicSourceEvent create(
        final String[] part,
        final MagicCondition ifCond,
        final MagicRuleEventAction costRuleAction,
        final RuleMatch costMatcher,
        final MagicMatchedCostEvent matchedCost,
        final MagicRuleEventAction ruleAction,
        final RuleMatch matcher,
        final List<MagicSourceEvent> riders
    ) {
        final String rule = part[0];
        final String innerEffect = costRuleAction.getEffect(costMatcher);
        final String ruleWithoutMay = innerEffect.isEmpty() ? costMatcher.group() : innerEffect;

        final MagicParsedEffect parsed = new MagicParsedEffect(ruleAction, matcher, part, riders);
        final MagicEventAction action = parsed.action;
        final MagicChoice choice = parsed.choice;

        final String contextRule = personalize(addChoiceIndicator(choice, concat(ruleWithoutMay, part)));
        final String playerRule = personalize(addChoiceIndicator(choice, concat(rule, part)));
        final String eventDesc = costRuleAction.getEventDesc(costMatcher, playerRule, contextRule);

        final MagicChoiceFactory choiceFact = costRuleAction.getChoiceFactory(costMatcher, choice, matchedCost);

        final boolean hasCost = matchedCost != MagicRegularCostEvent.NONE;
        final boolean elseAction = costRuleAction.isPenalty();
        final boolean optional = costRuleAction.isOptional();

        final MagicEventAction costAction = (game, event) -> {
            if (!ifCond.accept(event)) {
                return;
            }

            final MagicEvent asked = optional && event.getChoice() instanceof MagicMayChoice ?
                ((MagicMayChoice)event.getChoice()).getCostEvent(event.getSource(), event.getPlayer()) :
                MagicEvent.NONE;
            final MagicEvent costEvent = asked != MagicEvent.NONE ? asked : matchedCost.getEvent(event.getSource());

            if ((!hasCost || costEvent.isSatisfied()) &&
                (!optional || event.isYes())) {
                if (hasCost) {
                    game.addEvent(costEvent);
                }
                if (!elseAction) {
                    action.executeEvent(game, event);
                }
            } else {
                if (elseAction) {
                    action.executeEvent(game, event);
                }
            }
        };

        return new MagicSourceEvent(parsed, ifCond, choiceFact, costAction, eventDesc);
    }
}
