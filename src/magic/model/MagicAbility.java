package magic.model;

import static magic.model.MagicKeyword.Argument.*;
import static magic.model.MagicKeyword.keyword;
import static magic.model.MagicKeyword.protectionFrom;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import magic.data.EnglishToInt;
import magic.exception.ScriptParseException;
import magic.grammar.RulesText;
import magic.model.condition.MagicCondition;
import magic.model.condition.MagicConditionFactory;
import magic.model.event.MagicAdditionalCost;
import magic.model.event.MagicBestowActivation;
import magic.model.event.MagicCardAbilityActivation;
import magic.model.event.MagicCrewActivation;
import magic.model.event.MagicCyclingActivation;
import magic.model.event.MagicDashActivation;
import magic.model.event.MagicETBEvent;
import magic.model.event.MagicEmbalmActivation;
import magic.model.event.MagicEquipActivation;
import magic.model.event.MagicEternalizeActivation;
import magic.model.event.MagicEventFactory;
import magic.model.event.MagicEvokeActivation;
import magic.model.event.MagicFlashbackActivation;
import magic.model.event.MagicHandCastActivation;
import magic.model.event.MagicJumpStartActivation;
import magic.model.event.MagicKickerCost;
import magic.model.event.MagicLevelUpActivation;
import magic.model.event.MagicManaActivation;
import magic.model.event.MagicMatchedCostEvent;
import magic.model.event.MagicMegamorphActivation;
import magic.model.event.MagicMorphActivation;
import magic.model.event.MagicMorphCastActivation;
import magic.model.event.MagicMultikickerCost;
import magic.model.event.MagicNinjutsuActivation;
import magic.model.event.MagicOutlastActivation;
import magic.model.event.MagicPermanentActivation;
import magic.model.event.MagicPlaneswalkerActivation;
import magic.model.event.MagicReinforceActivation;
import magic.model.event.MagicRetraceActivation;
import magic.model.event.MagicSacrificeManaActivation;
import magic.model.event.MagicSacrificeTapManaActivation;
import magic.model.event.MagicScavengeActivation;
import magic.model.event.MagicSourceEvent;
import magic.model.event.MagicSpectacleActivation;
import magic.model.event.MagicSurgeActivation;
import magic.model.event.MagicSuspendActivation;
import magic.model.event.MagicTransmuteActivation;
import magic.model.event.MagicTypeCyclingActivation;
import magic.model.event.MagicUnearthActivation;
import magic.model.event.PermanentSpecParser;
import magic.model.mstatic.MagicCDA;
import magic.model.mstatic.MagicStatic;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.trigger.ACounterIsPutTrigger;
import magic.model.trigger.AnnihilatorTrigger;
import magic.model.trigger.AtBeginOfCombatTrigger;
import magic.model.trigger.AtDrawTrigger;
import magic.model.trigger.AtEndOfCombatTrigger;
import magic.model.trigger.AtEndOfTurnTrigger;
import magic.model.trigger.AtUntapTrigger;
import magic.model.trigger.AtUpkeepTrigger;
import magic.model.trigger.AtYourUpkeepTrigger;
import magic.model.trigger.AttacksTrigger;
import magic.model.trigger.AttacksUnblockedTrigger;
import magic.model.trigger.BattalionTrigger;
import magic.model.trigger.BattleCryTrigger;
import magic.model.trigger.BecomesBlockedPumpTrigger;
import magic.model.trigger.BecomesBlockedTrigger;
import magic.model.trigger.BecomesStateTrigger;
import magic.model.trigger.BecomesTappedTrigger;
import magic.model.trigger.BecomesTargetTrigger;
import magic.model.trigger.BecomesUntappedTrigger;
import magic.model.trigger.BlocksPumpTrigger;
import magic.model.trigger.BlocksTrigger;
import magic.model.trigger.BloodthirstTrigger;
import magic.model.trigger.CantBeBlockedTrigger;
import magic.model.trigger.CantBlockTrigger;
import magic.model.trigger.CardIsDiscardedTrigger;
import magic.model.trigger.CascadeTrigger;
import magic.model.trigger.ChampionTrigger;
import magic.model.trigger.CumulativeUpkeepTrigger;
import magic.model.trigger.DamageIsDealtTrigger;
import magic.model.trigger.DethroneTrigger;
import magic.model.trigger.DevourTrigger;
import magic.model.trigger.EchoTrigger;
import magic.model.trigger.EntersBattlefieldTrigger;
import magic.model.trigger.EntersTappedTrigger;
import magic.model.trigger.EntersWithCounterTrigger;
import magic.model.trigger.ExaltedTrigger;
import magic.model.trigger.ExtortTrigger;
import magic.model.trigger.FadeVanishCounterTrigger;
import magic.model.trigger.FlankingTrigger;
import magic.model.trigger.FromGraveyardIntoLibraryTrigger;
import magic.model.trigger.HeroicTrigger;
import magic.model.trigger.LeavesBattlefieldTrigger;
import magic.model.trigger.LeavesReturnExiledTrigger;
import magic.model.trigger.LifeIsGainedTrigger;
import magic.model.trigger.LivingWeaponTrigger;
import magic.model.trigger.MadnessTrigger;
import magic.model.trigger.MiracleTrigger;
import magic.model.trigger.ModularTrigger;
import magic.model.trigger.OneOrMoreCountersArePutTrigger;
import magic.model.trigger.OtherCycleTrigger;
import magic.model.trigger.OtherDiesTrigger;
import magic.model.trigger.OtherDrawnTrigger;
import magic.model.trigger.OtherEntersBattlefieldTrigger;
import magic.model.trigger.OtherSpellIsCastTrigger;
import magic.model.trigger.PersistTrigger;
import magic.model.trigger.PreventDamageTrigger;
import magic.model.trigger.ProtectionTrigger;
import magic.model.trigger.ProwessTrigger;
import magic.model.trigger.RampageTrigger;
import magic.model.trigger.SacrificeTrigger;
import magic.model.trigger.SagaChapterTrigger;
import magic.model.trigger.SoulshiftTrigger;
import magic.model.trigger.StormTrigger;
import magic.model.trigger.ThisAttacksTrigger;
import magic.model.trigger.ThisBecomesBlockedByTrigger;
import magic.model.trigger.ThisBecomesBlockedTrigger;
import magic.model.trigger.ThisBlocksTrigger;
import magic.model.trigger.ThisCombatDamagePlayerTrigger;
import magic.model.trigger.ThisCycleTrigger;
import magic.model.trigger.ThisDiesTrigger;
import magic.model.trigger.ThisPutIntoGraveyardTrigger;
import magic.model.trigger.ThisSpellIsCastTrigger;
import magic.model.trigger.TributeTrigger;
import magic.model.trigger.TurnedFaceUpTrigger;
import magic.model.trigger.UndyingTrigger;
import magic.model.trigger.UnleashTrigger;
import magic.model.trigger.WhenTransformsTrigger;
import magic.model.trigger.YouScryTrigger;
import magic.model.trigger.YouSurveilTrigger;

public enum MagicAbility {

    // intrinsic abilities (implemented directly in the game engine)
    AttacksEachTurnIfAble("(SN )?attack(s)? (each|this) (turn|combat) if able",-10),
    CannotBlock("(SN )?can't block",-50),
    CannotAttack("(SN )?can't attack",-50),
    CannotAttackOrBlock("(SN )?can't attack or block",-200),
    CannotBlockWithoutFlying("(SN )?can block only creatures with flying",-40),
    CannotBeCountered("this spell can't be countered\\.",0),
    CannotBeTheTarget0("can't be the target of spells or abilities your opponents control",80),
    CannotBeTheTarget1("can't be the target of spells or abilities your opponents control",80),
    CannotBeTheTargetOfNonGreen("(SN )?can't be the target of nongreen spells or abilities from nongreen sources\\.",10),
    CannotBeTheTargetOfBlackOrRedOpponentSpell("(SN )?can't be the target of black or red spells your opponents control\\.",10),
    CanBlockShadow("(SN )?can block creatures with shadow as though (they didn't have shadow|SN had shadow)",10),
    CanAttackWithDefender("(SN )?can attack (this turn )?as though (it|they) didn't have defender", 10),
    Hexproof(keyword("hexproof"),80),
    Deathtouch(keyword("deathtouch"),60),
    Defender(keyword("defender"),-100),
    DoesNotUntap("(SN )?(doesn't|don't) untap during (your|its controller's|their controllers') untap step(s)?",-30),
    DoubleStrike(keyword("double strike"),100),
    Fear(keyword("fear"),50),
    WhiteFear("(SN )?can't be blocked except by artifact creatures and/or white creatures",50),
    RedFear("(SN )?can't be blocked except by artifact creatures and/or red creatures",50),
    Flash(keyword("flash"),0),
    Flying(keyword("flying"),50),
    FirstStrike(keyword("first strike"),50),

    Plainswalk(keyword("plainswalk"),10),
    Islandwalk(keyword("islandwalk"),10),
    Swampwalk(keyword("swampwalk"),10),
    Mountainwalk(keyword("mountainwalk"),10),
    Forestwalk(keyword("forestwalk"),10),
    Snowlandwalk(keyword("snow landwalk"),10),
    Snowswampwalk(keyword("snow swampwalk"),10),
    Snowforestwalk(keyword("snow forestwalk"),10),
    LegendaryLandwalk(keyword("legendary landwalk"),10),
    NonbasicLandwalk(keyword("nonbasic landwalk"),10),

    Indestructible(keyword("indestructible"),150),
    Haste(keyword("haste"),0),
    Lifelink(keyword("lifelink"),40),
    Reach(keyword("reach"),20),
    Shadow(keyword("shadow"),30),
    Shroud(keyword("shroud"),60),
    Trample(keyword("trample"),30),
    Unblockable("(SN )?can't be blocked",100),
    Vigilance(keyword("vigilance"),20),
    Wither(keyword("wither"),30),
    TotemArmor(keyword("totem armor"),0),
    Intimidate(keyword("intimidate"),45),
    Infect(keyword("infect"),35),
    Horsemanship(keyword("horsemanship"),60),
    Soulbond(keyword("soulbond"),30),
    SplitSecond(keyword("split second"),10),
    CantActivateAbilities("(can't activate abilities|its activated abilities can't be activated)",-20),

    ProtectionFromBlack(protectionFrom("black"),20),
    ProtectionFromBlue(protectionFrom("blue"),20),
    ProtectionFromGreen(protectionFrom("green"),20),
    ProtectionFromRed(protectionFrom("red"),20),
    ProtectionFromWhite(protectionFrom("white"),20),
    ProtectionFromMonoColored(keyword("protection from monocolored"),50),
    ProtectionFromMultiColored(keyword("protection from multicolored"),50),
    ProtectionFromAllColors(keyword("protection from all colors"),150),
    ProtectionFromColoredSpells(keyword("protection from colored spells"),100),
    ProtectionFromEverything(keyword("protection from everything"),200),

    // generalize intrinsic abilities (store a filter inside a trigger)
    ProtectionFromPermanent("protection from " + ARG.WORDRUN, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ProtectionTrigger.create(
                arg.permanents(ARG.wordrun(arg))
            ));
        }
    },
    CannotBeBlockedByPermanent("(SN )?can't be blocked by " + ARG.WORDRUN, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(CantBeBlockedTrigger.create(
                arg.permanents(ARG.wordrun(arg))
            ));
        }
    },
    CannotBeBlockedByPermanent2(ARG.WORDRUN + " can't block it", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(CantBeBlockedTrigger.create(
                arg.permanents(ARG.wordrun(arg))
            ));
        }
    },
    CannotBeBlockedExceptByPermanent("(SN )?can't be blocked except by " + ARG.WORDRUN, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(CantBeBlockedTrigger.createExcept(
                arg.permanents(ARG.wordrun(arg))
            ));
        }
    },
    Skulk(keyword("skulk"), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(CantBeBlockedTrigger.Skulk);
        }
    },

    // keyword abilities
    // One with keyword(...) is known to both the regex and the grammar. Any other needs a rule in KeywordGrammar as well.
    Undying(keyword("undying"),60) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(UndyingTrigger.create());
        }
    },
    Persist(keyword("persist"),60) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(PersistTrigger.create());
        }
    },
    Modular(keyword("modular", NUMBER), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(new EntersWithCounterTrigger(MagicCounterType.PlusOne,n));
            card.add(ModularTrigger.create());
        }
    },
    Flanking(keyword("flanking"),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(FlankingTrigger.create());
        }
    },
    Changeling(keyword("changeling"),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicCDA.Changeling);
        }
    },
    Devoid(keyword("devoid"),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicCDA.Devoid);
        }
    },
    Ingest(keyword("ingest"),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ThisCombatDamagePlayerTrigger.Ingest);
        }
    },
    Exalted(keyword("exalted"),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ExaltedTrigger.create());
        }
    },
    BattleCry(keyword("battle cry"),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BattleCryTrigger.create());
        }
    },
    LivingWeapon(keyword("living weapon"), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(LivingWeaponTrigger.create());
        }
    },
    Bushido(keyword("bushido", NUMBER),20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(new BecomesBlockedPumpTrigger(n,n));
            card.add(new BlocksPumpTrigger(n,n));
        }
    },
    Soulshift(keyword("soulshift", NUMBER),20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(new SoulshiftTrigger(n));
        }
    },
    Fading(keyword("fading", NUMBER),-20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(new EntersWithCounterTrigger(MagicCounterType.Fade,n));
            card.add(FadeVanishCounterTrigger.Fade);
        }
    },
    Vanishing(keyword("vanishing", NUMBER),-20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            if (n > 0) {
                card.add(new EntersWithCounterTrigger(MagicCounterType.Time,n));
            }
            card.add(FadeVanishCounterTrigger.Time);
        }
    },
    CumulativeUpkeep(keyword("cumulative upkeep", MANA),-30) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new CumulativeUpkeepTrigger(manaCost));
        }
    },
    LevelUp(keyword("level up", MANA, NUMBER), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost cost = MagicManaCost.create(ARG.manacost(arg));
            final int maxLevel = ARG.number(arg);
            card.add(new MagicLevelUpActivation(cost, maxLevel));
        }
    },
    Devour(keyword("devour", NUMBER),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(new DevourTrigger(n));
        }
    },
    Rampage(keyword("rampage", NUMBER),20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(new RampageTrigger(n));
        }
    },
    Champion(keyword("champion", CHAMPIONED),-10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(new ChampionTrigger(ARG.any(arg)));
            card.add(LeavesReturnExiledTrigger.create());
        }
    },
    Echo(keyword("echo", COST),-20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(new EchoTrigger(arg.cost(ARG.cost(arg))));
        }
    },
    Bloodthirst(keyword("bloodthirst", NUMBER),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(new BloodthirstTrigger(n));
        }
    },
    Storm(keyword("storm"), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(StormTrigger.create());
        }
    },
    Annihilator(keyword("annihilator", NUMBER), 80) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(new AnnihilatorTrigger(n));
        }
    },
    Miracle(keyword("miracle", MANA), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MiracleTrigger(manaCost));
        }
    },
    Kicker(keyword("kicker", COST), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(new MagicKickerCost(arg.cost(ARG.cost(arg))));
        }
    },
    Buyback(keyword("buyback", COST), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicKickerCost.Buyback(arg.cost(ARG.cost(arg))));
        }
    },
    Entwine(keyword("entwine", COST), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicKickerCost.Entwine(arg.cost(ARG.cost(arg))));
        }
    },
    Multikicker(keyword("multikicker", MANA), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost cost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MagicMultikickerCost(cost));
        }
    },
    Replicate(keyword("replicate", MANA), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost cost = MagicManaCost.create(ARG.manacost(arg));
            card.add(MagicMultikickerCost.Replicate(cost));
            card.add(ThisSpellIsCastTrigger.Replicate);
        }
    },
    Conspire(keyword("conspire"), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicKickerCost.Conspire(arg.cost(
                "Tap two untapped creatures you control that each share a color with it"
            )));
            card.add(ThisSpellIsCastTrigger.Conspire);
        }
    },
    Evoke(keyword("evoke", MANA), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MagicEvokeActivation(manaCost));
            card.add(EntersBattlefieldTrigger.Evoke);
        }
    },
    Transmute(keyword("transmute", MANA), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MagicTransmuteActivation(manaCost));
        }
    },
    Evolve(keyword("evolve"), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherEntersBattlefieldTrigger.Evolve);
        }
    },
    Extort(keyword("extort"), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ExtortTrigger.create());
        }
    },
    Cycling(keyword("cycling", COST), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(new MagicCyclingActivation(arg.cost(ARG.cost(arg))));
        }
    },
    TypeCycling(ARG.WORDRUN + "cycling( |—)" + ARG.COST, 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicMatchedCostEvent matchedCost = arg.cost(ARG.cost(arg));
            final String type = ARG.wordrun(arg);
            card.add(new MagicTypeCyclingActivation(matchedCost,type));
        }
    },
    Reinforce(keyword("reinforce", NUMBER, DASH_MANA), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MagicReinforceActivation(n, manaCost));
        }
    },
    Unleash(keyword("unleash"), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(UnleashTrigger.create());
            card.add(MagicStatic.Unleash);
        }
    },
    Ninjutsu(keyword("ninjutsu", MANA), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MagicNinjutsuActivation(manaCost));
        }
    },
    Dash(keyword("dash", MANA), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MagicDashActivation(manaCost));
        }
    },
    Surge(keyword("surge", MANA), 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MagicSurgeActivation(cardDef, manaCost));
        }
    },
    Cascade(keyword("cascade"), 50) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(CascadeTrigger.create());
        }
    },
    Graft(keyword("graft", NUMBER),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(new EntersWithCounterTrigger(MagicCounterType.PlusOne,n));
            card.add(OtherEntersBattlefieldTrigger.Graft);
        }
    },
    Retrace(keyword("retrace"),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            card.add(new MagicRetraceActivation(cardDef));
        }
    },
    Flashback(keyword("flashback", COST),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            final List<MagicMatchedCostEvent> matchedCostEvents = arg.costsToCast(ARG.cost(arg));
            card.add(new MagicFlashbackActivation(cardDef, matchedCostEvents));
        }
    },
    Embalm(keyword("embalm", MANA), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MagicEmbalmActivation(manaCost));
        }
    },
    Eternalize(keyword("eternalize", COST), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final List<MagicMatchedCostEvent> matchedCostEvents = arg.costs(ARG.cost(arg) + ", Exile SN from your graveyard");
            card.add(new MagicEternalizeActivation(matchedCostEvents));
        }
    },
    Scavenge(keyword("scavenge", MANA),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            card.add(new MagicScavengeActivation(cardDef, manaCost));
        }
    },
    Unearth(keyword("unearth", MANA),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MagicUnearthActivation(manaCost));
        }
    },
    EquipCond("Equip( |—)" + ARG.COST + " to a " + ARG.WORDRUN, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final List<MagicMatchedCostEvent> matchedCostEvents = arg.costs(ARG.cost(arg));
            card.add(new MagicEquipActivation(matchedCostEvents, arg.permanents(ARG.wordrun(arg) + " you control")));
        }
    },
    Equip(keyword("equip", COST), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final List<MagicMatchedCostEvent> matchedCostEvents = arg.costs(ARG.cost(arg));
            card.add(new MagicEquipActivation(matchedCostEvents));
        }
    },
    Megamorph(keyword("megamorph", SPACE_COST), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final List<MagicMatchedCostEvent> matchedCostEvents = arg.costs(ARG.cost(arg));
            card.add(new MagicMegamorphActivation(matchedCostEvents));
            card.add(MagicMorphCastActivation.Megamorph);
        }
    },
    Affinity(keyword("affinity", FOR_PERMANENTS), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            card.add(MagicHandCastActivation.affinity(cardDef, arg.permanents(ARG.wordrun(arg))));
        }
    },
    SelfLessToCastEach("(this spell|SN) costs \\{1\\} less to cast for each " + ARG.ANY + "\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            card.add(MagicHandCastActivation.reduction(cardDef, arg.amount(ARG.any(arg))));
        }
    },
    SelfLessToCastCond("(this spell|SN) costs \\{" + ARG.NUMBER + "\\} less to cast if " + ARG.COND + "\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            final MagicCondition cond = arg.condition(ARG.cond(arg));
            card.add(MagicHandCastActivation.reduction(cardDef, ARG.number(arg), cond));
        }
    },
    YourCardLessToCast(ARG.WORDRUN + " you cast cost " + ARG.MANACOST + " less to cast\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final String cards = ARG.wordrun(arg).replaceAll("[Ss]pells", "cards") + " from your hand";
            card.add(MagicStatic.YourCostReduction(arg.cards(cards), MagicManaCost.create(ARG.manacost(arg))));
        }
    },
    YourCardMoreToCast(ARG.WORDRUN + " you cast cost " + ARG.MANACOST + " more to cast\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final String cards = ARG.wordrun(arg).replaceAll("[Ss]pells", "cards") + " from your hand";
            card.add(MagicStatic.YourCostIncrease(arg.cards(cards), MagicManaCost.create(ARG.manacost(arg))));
        }
    },
    CardMoreToCast(ARG.WORDRUN + " cost " + ARG.MANACOST + " more to cast\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final String cards = ARG.wordrun(arg).replaceAll("[Ss]pells", "cards") + " from your hand";
            card.add(MagicStatic.CostIncrease(arg.cards(cards), MagicManaCost.create(ARG.manacost(arg))));
        }
    },
    Emerge(keyword("emerge", MANA), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(MagicHandCastActivation.emerge(cardDef, manaCost));
        }
    },
    Outlast(keyword("outlast", SPACE_COST),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final List<MagicMatchedCostEvent> matchedCostEvents = arg.costs(ARG.cost(arg) + ", {T}");
            card.add(new MagicOutlastActivation(matchedCostEvents));
        }
    },
    Prowess(keyword("prowess"),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ProwessTrigger.create());
        }
    },
    Exploit(keyword("exploit"), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(EntersBattlefieldTrigger.Exploit);
        }
    },
    Poisonous(keyword("poisonous", NUMBER), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(DamageIsDealtTrigger.Poisonous(n));
        }
    },
    Tribute(keyword("tribute", NUMBER, EFFECT), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(TributeTrigger.create(n, arg.createEffect(ARG.effect(arg))));
        }
    },
    Bestow(keyword("bestow", MANA), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MagicBestowActivation(manaCost));
        }
    },
    Dethrone(keyword("dethrone"),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(DethroneTrigger.create());
        }
    },
    Madness(keyword("madness", MANA),0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(new MadnessTrigger(MagicManaCost.create(ARG.manacost(arg))));
        }
    },
    Morph(keyword("morph", COST), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final List<MagicMatchedCostEvent> matchedCostEvents = arg.costs(ARG.cost(arg));
            card.add(new MagicMorphActivation(matchedCostEvents));
            card.add(MagicMorphCastActivation.Morph);
        }
    },
    Myriad(keyword("myriad"), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            //do nothing there is only one opponent
        }
    },
    Melee(keyword("melee"), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(
                AttacksTrigger.create(
                    MagicTargetFilterFactory.SN,
                    arg.createEffect("SN gets +1/+1 until end of turn.")
                )
            );
        }
    },
    Crew(keyword("crew", NUMBER), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(new MagicCrewActivation(ARG.number(arg)));
        }
    },
    Afflict(keyword("afflict", NUMBER), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BecomesBlockedTrigger.create(
                MagicTargetFilterFactory.SN,
                arg.createEffect("Defending player loses " + ARG.number(arg) + " life.")
            ));
        }
    },
    Ascend(keyword("ascend"),0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicStatic.Ascend);
        }
    },
    Chapter(ARG.CHAPTERS + " — " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int[] chapters = ARG.chapters(arg);
            final MagicSourceEvent sourceEvent = arg.createEffect(ARG.effect(arg));
            for (int chapter : chapters) {
                card.add(SagaChapterTrigger.create(chapter, sourceEvent));
            }
        }
    },
    Mentor(keyword("mentor"), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ThisAttacksTrigger.Mentor);
        }
    },
    JumpStart(keyword("jump-start"), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            card.add(new MagicJumpStartActivation(cardDef));
        }
    },
    Riot(keyword("riot"), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(EntersBattlefieldTrigger.Riot);
        }
    },
    Afterlife(keyword("afterlife", NUMBER), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(ThisDiesTrigger.Afterlife(n));
        }
    },
    Spectacle(keyword("spectacle", SPACE_OR_DASH_MANA), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MagicSpectacleActivation(cardDef, manaCost));
        }
    },

    // abilities that involve SN
    ShockLand("As SN enters the battlefield, you may " + ARG.COST + "\\. If you don't, SN enters the battlefield tapped\\.", -10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicETBEvent.tappedUnless(ARG.cost(arg), arg.cost(ARG.cost(arg))));
        }
    },
    BlocksOrBecomesBlockedByOneOrMoreEffect("Whenever SN blocks or becomes blocked by one or more " + ARG.WORDRUN + ", " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicSourceEvent sourceEvent = arg.createEffect(ARG.effect(arg));
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun(arg));
            card.add(ThisBlocksTrigger.create(filter, sourceEvent));
            card.add(ThisBecomesBlockedTrigger.create(filter, sourceEvent));
        }
    },
    BlocksOrBlockedByEffect("Whenever SN blocks or becomes blocked by " + ARG.WORDRUN + ", " + ARG.EFFECT, 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicSourceEvent sourceEvent = arg.createEffect(ARG.effect(arg));
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun(arg));
            card.add(ThisBlocksTrigger.create(filter, sourceEvent));
            card.add(ThisBecomesBlockedByTrigger.create(filter, sourceEvent));
        }
    },
    BecomesBlockedByEffect("Whenever SN becomes blocked by " + ARG.WORDRUN + ", " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ThisBecomesBlockedByTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    EntersKickedEffect("When SN enters the battlefield, if it was kicked, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(EntersBattlefieldTrigger.createKicked(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    EntersSurgeEffect("When SN enters the battlefield, if its surge cost was paid, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            EntersKickedEffect.addAbilityImpl(card, arg);
        }
    },
    EntersSpectacleEffect("When SN enters the battlefield, if its spectacle cost was paid, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            EntersKickedEffect.addAbilityImpl(card, arg);
        }
    },
    EntersEffect("When(ever)? SN enters the battlefield, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(EntersBattlefieldTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    EntersDiesEffect("When SN enters the battlefield or dies, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(EntersBattlefieldTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
            card.add(ThisDiesTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    EntersAttackEffect("Whenever SN enters the battlefield or attacks, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(EntersBattlefieldTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
            card.add(ThisAttacksTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    BattalionEffect("Whenever SN and at least two other creatures attack, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BattalionTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    LeavesReturnExile("When SN leaves the battlefield, (each player returns|return) (the exiled card(s)? |all cards exiled with it |all cards exiled with SN )?to the battlefield (under (its|their) owner('s|s') control|all cards he or she owns exiled with SN).", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(LeavesReturnExiledTrigger.create());
        }
    },
    OpponentDiscardOntoBattlefield("If a spell or ability an opponent controls causes you to discard SN, put it onto the battlefield instead of putting it into your graveyard\\.",10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ThisPutIntoGraveyardTrigger.OpponentDiscardOntoBattlefield);
        }
    },
    RecoverGraveyard("When SN is put into a graveyard from anywhere, its owner shuffles his or her graveyard into his or her library\\.",10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ThisPutIntoGraveyardTrigger.RecoverGraveyard);
        }
    },
    GraveyardToLibrary("When SN is put into a graveyard from anywhere, shuffle it into its owner's library\\.",10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(FromGraveyardIntoLibraryTrigger.create());
        }
    },
    LibraryInsteadOfGraveyard("If SN would be put into a graveyard from anywhere, reveal SN and shuffle it into its owner's library instead\\.",10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ThisPutIntoGraveyardTrigger.LibraryInsteadOfGraveyard);
        }
    },
    EntersChooseOpponent("As SN enters the battlefield, choose an opponent\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(EntersBattlefieldTrigger.ChooseOpponent);
        }
    },
    EntersChoosePlayer("As SN enters the battlefield, choose a player\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(EntersBattlefieldTrigger.ChoosePlayer);
        }
    },
    EntersTapped("SN enters the battlefield tapped\\.", -10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(EntersTappedTrigger.create());
        }
    },
    OtherEntersTapped(ARG.WORDRUN + " enter the battlefield tapped\\.", -10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun(arg));
            card.add(OtherEntersBattlefieldTrigger.Tapped(filter));
        }
    },
    EntersWithCounter("SN enters the battlefield with " + ARG.WORD1 + " " + ARG.WORD2 + " counter(s)? on it( for each " + ARG.WORDRUN + ")?\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final String amount = ARG.word1(arg);
            final MagicCounterType counterType = MagicCounterType.getCounterRaw(ARG.word2(arg));
            final String each = ARG.wordrun(arg);
            if ("a".equalsIgnoreCase(amount) && "time it was kicked".equalsIgnoreCase(each)) {
                card.add(EntersWithCounterTrigger.MultiKicker(counterType));
            } else if (amount.equalsIgnoreCase("X")) {
                card.add(EntersWithCounterTrigger.XCounters(counterType));
            } else {
                final int n = EnglishToInt.convert(amount);
                final MagicAmount count = arg.amount(each);
                card.add(new EntersWithCounterTrigger(counterType,n,count));
            }
        }
    },
    EntersWithCounterCond("SN enters the battlefield with " + ARG.WORD1 + " " + ARG.WORD2 + " counter(s)? on it if " + ARG.COND + "\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = EnglishToInt.convert(ARG.word1(arg));
            final MagicCounterType counterType = MagicCounterType.getCounterRaw(ARG.word2(arg));
            final MagicCondition condition = arg.condition(ARG.cond(arg));
            card.add(new EntersWithCounterTrigger(counterType, n, condition));
        }
    },
    EntersTappedUnless("SN enters the battlefield tapped unless "+ARG.COND+"\\.", -10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCondition condition = arg.condition(ARG.cond(arg));
            card.add(MagicETBEvent.tappedUnless(MagicConditionFactory.Unless(condition)));
        }
    },
    EntersAsCopy("You may have SN enter the battlefield as a copy of any " + ARG.WORDRUN + "\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicETBEvent.copyOf(ARG.wordrun(arg), arg::targets));
        }
    },
    WhenMonstrous("When SN becomes monstrous, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BecomesStateTrigger.createSelf(
                MagicPermanentState.Monstrous,
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenTransform("When(ever)? this creature transforms into SN, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(WhenTransformsTrigger.createSelf(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenRenowned("When SN becomes renowned, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BecomesStateTrigger.createSelf(
                MagicPermanentState.Renowned,
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    AlternateCost("alt cost " + ARG.ANY, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch matcher) {
            final String arg = matcher.group("any");
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            final String[] tokens = arg.split(" named ");
            card.add(MagicHandCastActivation.create(cardDef, matcher.costsToCast(tokens[0]), tokens[1]));
        }
    },
    AlternateCost2("You may " + ARG.ANY + " rather than pay (SN's|this spell's) mana cost\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch matcher) {
            final String arg = matcher.group("any").replace(" and ",", ");
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            card.add(MagicHandCastActivation.create(cardDef, matcher.costsToCast(arg), "Alt"));
        }
    },
    AlternateCostIf("If " + ARG.COND + ", you may " + ARG.ANY + " rather than pay (SN's|this spell's) mana cost\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch matcher) {
            final MagicCondition condition = matcher.condition(ARG.cond(matcher));
            final String arg = matcher.group("any").replace(" and ",", ");
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            card.add(MagicHandCastActivation.create(
                cardDef, new MagicCondition[]{condition, MagicCondition.CARD_CONDITION}, matcher.costsToCast(arg), "Alt"
            ));
        }
    },
    Awaken(keyword("awaken", NUMBER, DASH_COST), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            card.add(MagicHandCastActivation.awaken(cardDef, ARG.number(arg), arg.costsToCast(ARG.cost(arg))));
        }
    },
    CastRestriction("Cast (SN|this spell) " + ARG.ANY, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            for (final MagicMatchedCostEvent mce : arg.restrictions(ARG.any(arg))) {
                card.add(MagicAdditionalCost.create(mce));
            }
        }
    },
    AdditionalCost("As an additional cost to cast (SN|this spell), " + ARG.COST, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicAdditionalCost.create(arg.cost(ARG.cost(arg))));
        }
    },
    HeroicEffect("Whenever you cast a spell that targets SN, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(HeroicTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    CycleEffect("When you cycle SN, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ThisCycleTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    Kinship("At the beginning of your upkeep, you may look at the top card of your library. If it shares a creature type with SN, you may reveal it. If you do, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final String effect = ARG.effect(arg);
            card.add(AtYourUpkeepTrigger.kinship(effect, arg.createEffect(effect).getAction()));
        }
    },
    CDAPT("SN's power and toughness are each equal to( " + ARG.NUMBER + " plus)? " + ARG.ANY + "\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int base = (arg.group("number") != null) ? ARG.number(arg) : 0;
            card.add(MagicCDA.setPT(
                base,
                arg.amount(ARG.any(arg))
            ));
        }
    },
    CDAPower("SN's power is equal to( " + ARG.NUMBER + " plus)? " + ARG.ANY + "\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int base = (arg.group("number") != null) ? ARG.number(arg) : 0;
            card.add(MagicCDA.setPower(
                base,
                arg.amount(ARG.any(arg))
            ));
        }
    },
    CDAToughness("SN's toughness is equal to( " + ARG.NUMBER + " plus)? " + ARG.ANY + "\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int base = (arg.group("number") != null) ? ARG.number(arg) : 0;
            card.add(MagicCDA.setToughness(
                base,
                arg.amount(ARG.any(arg))
            ));
        }
    },
    WhenExploit("When SN exploits a creature, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BecomesStateTrigger.createSelf(
                MagicPermanentState.Exploit,
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    ChooseNotUntap("You may choose not to untap SN during your untap step\\.",0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.addAbility(DoesNotUntap);
            card.add(AtUntapTrigger.createYour(
                arg.createEffect("If SN is tapped, you may untap SN.")
            ));
        }
    },
    PairedPump("As long as SN is paired with another creature, each of those creatures gets " + ARG.PT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int[] pt = ARG.pt(arg);
            card.add(MagicStatic.genPTStatic(pt[0], pt[1]));
        }
    },
    PairedGain("As long as SN is paired with another creature, (both creatures have|each of those creatures has) " + ARG.ANY, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicStatic.linkedABStatic(
                arg.createAbilities(
                    ARG.any(arg)
                )
            ));
        }
    },

    // triggered abilities
    AnyAttacksEffect("When(ever)? " + ARG.WORDRUN + " attacks, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AttacksTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    AnyAttacksAloneEffect("When(ever)? " + ARG.WORDRUN + " attacks alone, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AttacksTrigger.createAlone(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    AnyAttacksYouEffect("When(ever)? " + ARG.WORDRUN + " attacks you( or a planeswalker you control)?, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AttacksTrigger.createYou(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    AnyAttacksNotBlockedEffect("When(ever)? " + ARG.WORDRUN + " attacks and isn't blocked, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AttacksUnblockedTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    BlocksOrBlockedEffect("Whenever " + ARG.WORDRUN + " blocks or becomes blocked, " + ARG.EFFECT, 20) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicSourceEvent sourceEvent = arg.createEffect(ARG.effect(arg));
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun(arg));
            card.add(BlocksTrigger.create(filter, sourceEvent));
            card.add(BecomesBlockedTrigger.create(filter, sourceEvent));
        }
    },
    BlocksCreatureEffect("When(ever)? SN blocks " + ARG.WORDRUN + ", " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ThisBlocksTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    CreatureAttacksOrBlocksEffect("When(ever)? " + ARG.WORDRUN + " attacks or blocks, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicSourceEvent sourceEvent = arg.createEffect(ARG.effect(arg));
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun(arg));
            card.add(AttacksTrigger.create(filter, sourceEvent));
            card.add(BlocksTrigger.create(filter, sourceEvent));
        }
    },
    ExertWhenAttack("You may exert SN as it attacks\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ThisAttacksTrigger.exert(null));
        }
    },
    ExertTrigger("You may exert SN as it attacks\\. When you do, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicSourceEvent sourceEvent = arg.createEffect(ARG.effect(arg));
            card.add(ThisAttacksTrigger.exert(sourceEvent));
        }
    },
    WhenTrigger("Whenever you exert a creature, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BecomesStateTrigger.create(
                MagicTargetFilterFactory.CREATURE_YOU_CONTROL,
                MagicPermanentState.Exerted,
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    ExploreTrigger("Whenever " + ARG.WORDRUN + " explores, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BecomesStateTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                MagicPermanentState.Explores,
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    CreatureBlocksEffect("When(ever)? " + ARG.WORDRUN + " blocks, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicSourceEvent sourceEvent = arg.createEffect(ARG.effect(arg));
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun(arg));
            card.add(BlocksTrigger.create(filter, sourceEvent));
        }
    },
    BecomesBlockedEffect("When(ever)? " + ARG.WORDRUN + " becomes blocked, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BecomesBlockedTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    UntappedEffect("When(ever)? " + ARG.WORDRUN + " becomes untapped, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BecomesUntappedTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    AnyTappedEffect("When(ever)? " + ARG.WORDRUN + " becomes tapped, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BecomesTappedTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    Haunt(keyword("haunt"), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            //Does nothing but allows text to be part of ability property
            //HauntAbility contains actual effects
            //Not currently compatible with Instants or Sorceries
        }
    },
    HauntAbility("When SN enters the battlefield or the creature it haunts dies, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(MagicAbilityStore card, RuleMatch arg) {
            MagicSourceEvent hauntEffect = arg.createEffect(ARG.effect(arg));
            card.add(EntersBattlefieldTrigger.create(hauntEffect));
            card.add(ThisDiesTrigger.createHaunt(hauntEffect));
        }
    },
    HauntSpell("When the creature SN haunts dies, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(MagicAbilityStore card, RuleMatch arg) {
            //Does nothing Haunt for spells is determined from MagicSpellEventAction
        }
    },
    SelfOrAnotherYouControlEntersEffect("Whenever SN or another " + ARG.WORDRUN + " enters the battlefield under your control, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherEntersBattlefieldTrigger.createSelfOrAnother(
                arg.permanents(ARG.wordrun(arg) + " you control"),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    OtherYouControlEntersEffect("When(ever)? " + ARG.WORDRUN + " enters the battlefield under your control, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherEntersBattlefieldTrigger.create(
                arg.permanents(ARG.wordrun(arg) + " you control"),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    OtherOppControlEntersEffect("Whenever " + ARG.WORDRUN + " enters the battlefield under an opponent's control, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherEntersBattlefieldTrigger.create(
                arg.permanents(ARG.wordrun(arg) + " an opponent controls"),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    SelfOrAnotherEntersEffect("Whenever SN or another " + ARG.WORDRUN + " enters the battlefield, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherEntersBattlefieldTrigger.createSelfOrAnother(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    OtherEntersEffect("When(ever)? " + ARG.WORDRUN + " enters the battlefield, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherEntersBattlefieldTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    SelfOrAnotherLeavesEffect("Whenever SN or another " + ARG.WORDRUN + " leaves the battlefield, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(LeavesBattlefieldTrigger.createSelfOrAnother(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    LeavesEffect("When(ever)? " + ARG.WORDRUN + " leaves the battlefield, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(LeavesBattlefieldTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    YouSacrificeEffect("When(ever)? you sacrifice " + ARG.WORDRUN + ", " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(SacrificeTrigger.create(
                arg.permanents(ARG.wordrun(arg) + " you control"),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    PlayerSacrificeEffect("When(ever)? a player sacrifices " + ARG.WORDRUN + ", " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(SacrificeTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    DamageToYou("When(ever)? " + ARG.WORDRUN + " deals(?<combat> combat)? damage to you, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(DamageIsDealtTrigger.DamageToYou(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg)),
                arg.group("combat") != null ? MagicDamage.Combat : MagicDamage.Any
            ));
        }
    },
    DamageToTarget("When(ever)? " + ARG.WORDRUN + " deals(?<combat> combat)? damage to " + ARG.WORDRUN2 + ", " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(DamageIsDealtTrigger.DamageToTarget(
                arg.permanents(ARG.wordrun(arg)),
                arg.targets(ARG.wordrun2(arg)),
                MagicEventFactory.create(ARG.effect(arg), arg::createEffect),
                arg.group("combat") != null ? MagicDamage.Combat : MagicDamage.Any
            ));
        }
    },
    DamageToAny("When(ever)? " + ARG.WORDRUN + " deals(?<combat> combat)? damage, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(DamageIsDealtTrigger.DamageToAny(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg)),
                arg.group("combat") != null ? MagicDamage.Combat : MagicDamage.Any
            ));
        }
    },
    DealtDamage("When(ever)? " + ARG.WORDRUN + " is dealt damage, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(DamageIsDealtTrigger.DealtDamage(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg)),
                MagicDamage.Any
            ));
        }
    },
    SelfOrAnotherDiesEffect("Whenever SN or another " + ARG.WORDRUN + " (dies|is put into a graveyard from the battlefield), " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherDiesTrigger.createSelfOrAnother(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    OtherDiesEffect("When(ever)? " + ARG.WORDRUN + " (dies|is put into a graveyard from the battlefield), " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherDiesTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    EachUpkeepEffect("At the beginning of each (player's )?upkeep, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AtUpkeepTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    YourUpkeepEffect("At the beginning of your upkeep, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AtYourUpkeepTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    OppUpkeepEffect("At the beginning of each opponent's upkeep, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AtUpkeepTrigger.createOpp(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    EachDrawStepEffect("At the beginning of each player's draw step, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AtDrawTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    YourDrawStepEffect("At the beginning of your draw step, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AtDrawTrigger.createYour(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    OppDrawStepEffect("At the beginning of each (other player|opponent)'s draw step, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AtDrawTrigger.createOpp(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    BeginCombatEffect("At the beginning of combat on your turn, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AtBeginOfCombatTrigger.createYour(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    EndCombatEffect("At end of combat, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AtEndOfCombatTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    EndStepEffect("At the beginning of (the|each|each player's) end step, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AtEndOfTurnTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    YourEndStepEffect("At the beginning of your end step, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(AtEndOfTurnTrigger.createYour(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    PlayerCastSpellEffect("Whenever a player casts a(n)? (?<wordrun>[^\\.]*spell[^,]*), " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherSpellIsCastTrigger.create(
                arg.itemsOnStack(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    YouCastSN("When you cast SN, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ThisSpellIsCastTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    YouCastSpellEffect("When(ever)? you cast a(n)? (?<wordrun>[^\\.]*spell[^,]*), " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherSpellIsCastTrigger.createYou(
                arg.itemsOnStack(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    OpponentCastSpellEffect("When(ever)? an opponent casts a(n)? (?<wordrun>[^\\.]*spell[^,]*), " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherSpellIsCastTrigger.createOpponent(
                arg.itemsOnStack(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenSNTargeted("When(ever)? SN becomes the target of (?<wordrun>[^\\,]*), " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BecomesTargetTrigger.createThis(
                arg.itemsOnStack(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenYouTargeted("When(ever)? you become the target of (?<wordrun>[^\\,]*), " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BecomesTargetTrigger.createYou(
                arg.itemsOnStack(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenTargeted("When(ever)? " + ARG.WORDRUN2 + " becomes the target of (?<wordrun>[^\\,]*), " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(BecomesTargetTrigger.create(
                arg.permanents(ARG.wordrun2(arg)),
                arg.itemsOnStack(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenGainLife("Whenever you gain life, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(LifeIsGainedTrigger.createYou(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenDrawCard("Whenever you draw a card, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherDrawnTrigger.createYou(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenOppDrawCard("Whenever an opponent draws a card, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherDrawnTrigger.createOpp(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenPlayerDrawCard("Whenever a player draws a card, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherDrawnTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenOtherFaceUpEffect("When(ever)? " + ARG.WORDRUN + " is turned face up, " + ARG.EFFECT,0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(TurnedFaceUpTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    CycleOtherEffect("Whenever a player cycles a card, " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OtherCycleTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenYouScry("Whenever you scry, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(YouScryTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenYouSurveil("Whenever you surveil, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(YouSurveilTrigger.create(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WheneverYouCycleOrDiscard("Whenever you cycle or discard a(nother)? card, " + ARG.EFFECT, 0) {
      @Override
      protected  void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
          card.add(CardIsDiscardedTrigger.you(
              arg.createEffect(ARG.effect(arg))
          ));
      }
    },
    WheneverPlayerDiscard("Whenever a player discards a card, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(CardIsDiscardedTrigger.player(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WheneverOpponentDiscard("Whenever an opponent discards a card, " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(CardIsDiscardedTrigger.opponent(
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenACounterIsPutOnPermanent("Whenever a " + ARG.WORD1 + " counter is put on " + ARG.WORDRUN + ", " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(ACounterIsPutTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                MagicCounterType.getCounterRaw(ARG.word1(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenOneOrMoreCountersArePutOnPermanent("Whenever one or more " + ARG.WORD1 + " counters are put on " + ARG.WORDRUN + ", " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OneOrMoreCountersArePutTrigger.create(
                arg.permanents(ARG.wordrun(arg)),
                MagicCounterType.getCounterRaw(ARG.word1(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenYouPutOneOrMoreCountersOnPermanent("Whenever you put one or more " + ARG.WORD1 + " counters on " + ARG.WORDRUN + ", " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(OneOrMoreCountersArePutTrigger.createYou(
                arg.permanents(ARG.wordrun(arg)),
                MagicCounterType.getCounterRaw(ARG.word1(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    WhenConditionEffect("When(ever)? " + ARG.COND + ", " + ARG.EFFECT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicStatic.StateTrigger(
                arg.condition(ARG.cond(arg)),
                arg.createEffect(ARG.effect(arg))
            ));
        }
    },
    ControlEnchanted("You control enchanted " + ARG.ANY + "\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicStatic.ControlEnchanted);
        }
    },
    Enchant(keyword("enchant", ENCHANTED), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            //Cannot implement target pickers
            //Does nothing but it allows text to be part of ability property
        }
    },

    // activated card abilities
    CardAbility(".*Discard SN:.*", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicCardAbilityActivation.create(arg.parser(), arg.group(), MagicLocationType.OwnersHand));
        }
    },
    RecoverSelf(".*: Return SN from your graveyard .*", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicCardAbilityActivation.create(arg.parser(), arg.group(), MagicLocationType.Graveyard));
        }
    },
    ExileCardSelf(".*Exile SN from your graveyard:.*", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicCardAbilityActivation.create(arg.parser(), arg.group(), MagicLocationType.Graveyard));
        }
    },

    // mana abilities
    SacAddMana("Sacrifice SN: Add " + ARG.MANA + "\\.",10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final List<MagicManaType> manatype = MagicManaType.getList(ARG.mana(arg));
            card.add(new MagicSacrificeManaActivation(manatype));
        }
    },
    TapSacAddMana("\\{T\\}, Sacrifice SN: Add " + ARG.MANA + "\\.",10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final List<MagicManaType> manatype = MagicManaType.getList(ARG.mana(arg));
            card.add(new MagicSacrificeTapManaActivation(manatype));
        }
    },
    ManaActivation("(?<cost>[^\"]+): Add " + ARG.MANA + "\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final List<MagicManaType> manatype = MagicManaType.getList(ARG.mana(arg));
            card.add(MagicManaActivation.create(arg.parser(), ARG.cost(arg), manatype));
        }
    },
    ManaActivationEffect("(?<cost>[^\"]+): Add " + ARG.MANA + "\\. " + ARG.EFFECT, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final List<MagicManaType> manatype = MagicManaType.getList(ARG.mana(arg));
            card.add(MagicManaActivation.create(arg.parser(), ARG.cost(arg) + ", " + ARG.effect(arg), manatype));
        }
    },

    // planeswalker loyalty ability
    PlaneswalkerAbility("[+−]?[0-9]+: " + ARG.ANY, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicPlaneswalkerActivation.create(arg.group(), arg::createEffect));
        }
    },

    // activated permanent abilities
    ActivatedAbility("[^\"‘]+:(?! Add)" + ARG.ANY, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(MagicPermanentActivation.create(arg.parser(), arg.group()));
        }
    },

    // static ability
    PreventDamageDealtTo("prevent all damage that would be dealt to " + ARG.WORDRUN + "\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(PreventDamageTrigger.PreventDamageDealtTo(
                arg.targets(ARG.wordrun(arg))
            ));
        }
    },
    PreventCombatDamageDealtTo("prevent all combat damage that would be dealt to " + ARG.WORDRUN + "\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(PreventDamageTrigger.PreventCombatDamageDealtTo(
                arg.targets(ARG.wordrun(arg))
            ));
        }
    },
    PreventNonCombatDamageDealtTo("prevent all noncombat damage that would be dealt to " + ARG.WORDRUN + "\\.", 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(PreventDamageTrigger.PreventNonCombatDamageDealtTo(
                arg.targets(ARG.wordrun(arg))
            ));
        }
    },
    ConditionPumpGainGroup("As long as " + ARG.WORDRUN + ", " + ARG.WORDRUN2 + " get " + ARG.PT + " and " + ARG.ANY + "\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int[] pt = ARG.pt(arg);
            final MagicCondition condition = arg.condition(ARG.wordrun(arg));
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun2(arg));
            final MagicAbilityList abList = arg.createAbilities(ARG.any(arg));
            card.add(MagicStatic.genPTStatic(condition, filter, pt[0], pt[1]));
            card.add(MagicStatic.genABStatic(condition, filter, abList));
        }
    },
    ConditionPumpGroup("As long as " + ARG.WORDRUN + ", " + ARG.WORDRUN2 + " get " + ARG.PT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCondition condition = arg.condition(ARG.wordrun(arg));
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun2(arg));
            final int[] pt = ARG.pt(arg);
            card.add(MagicStatic.genPTStatic(condition, filter, pt[0], pt[1]));
        }
    },
    ConditionPumpGroupAlt(ARG.WORDRUN2 + " get(s)? " + ARG.PT + " as long as " + ARG.WORDRUN, 0){
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            ConditionPumpGroup.addAbilityImpl(card, arg);
        }
    },
    ConditionPumpGain(ARG.WORDRUN2 + " (?=(get|has|can))(gets " + ARG.PT + " )?(and )?(" + ARG.ANY + " )?as long as " + ARG.WORDRUN + "\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun2(arg));
            final MagicCondition condition = arg.condition(ARG.wordrun(arg));
            if (arg.group("pt") != null) {
                final int[] pt = ARG.pt(arg);
                card.add(MagicStatic.genPTStatic(condition, filter, pt[0], pt[1]));
            }
            if (arg.group("any") != null) {
                card.add(MagicStatic.genABStatic(
                    condition,
                    filter,
                    arg.createAbilities(
                        ARG.any(arg)
                    )
                ));
            }
        }
    },
    ConditionPumpGainAlt("As long as (?<wordrun>[^\\,]*), " + ARG.WORDRUN2 + " (?=(get|has|can))(gets " + ARG.PT + "(.| ))?(and )?(" + ARG.ANY + ")?", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            ConditionPumpGain.addAbilityImpl(card, arg);
        }
    },
    ConditionPumpGainUnless(ARG.WORDRUN + " (?=(get|has|can|attack|doesn't|don't))(gets " + ARG.PT + " )?(and )?(" + ARG.ANY + " )?unless " + ARG.WORDRUN2 + "\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun(arg));
            final MagicCondition condition = MagicConditionFactory.Unless(arg.condition(ARG.wordrun2(arg)));
            if (arg.group("pt") != null) {
                final int [] pt = ARG.pt(arg);
                card.add(MagicStatic.genPTStatic(condition, filter, pt[0], pt[1]));
            }
            final String abText = ARG.any(arg);
            if (abText != null) {
                card.add(MagicStatic.genABStatic(
                    condition,
                    filter,
                    arg.createAbilities(abText)
                ));
            }
        }
    },
    ConditionGainGroup("As long as " + ARG.WORDRUN + ", " + ARG.WORDRUN2 + " (has|have) " + ARG.ANY, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCondition condition = arg.condition(ARG.wordrun(arg));
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun2(arg));
            final MagicAbilityList abList = arg.createAbilities(ARG.any(arg));
            card.add(MagicStatic.genABStatic(condition, filter, abList));
        }
    },
    ConditionGainGroupAlt(ARG.WORDRUN2 + " (?<any>(has|have|can).+) as long as " + ARG.WORDRUN, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            ConditionGainGroup.addAbilityImpl(card, arg);
        }
    },
    CantBlockPermanent("(SN )?can't block " + ARG.WORDRUN, 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            card.add(CantBlockTrigger.create(
                arg.permanents(ARG.wordrun(arg))
            ));
        }
    },
    /** "any" is what else changes, which is an ability by itself */
    LordIs("(?!.* where X is )" + ARG.WORDRUN + "(?<! that)( (?<any>(gets?|has|have|can|can't|is|are|doesn't|don't|attacks?) [^\"]+?)(,| and|, and))?" + PermanentSpecParser.IS +
        "( and (has|have) (?<also>.+))?", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final String affected = ARG.wordrun(arg);
            final MagicTargetFilter<MagicPermanent> filter = affected.matches("(?i)(equipped|enchanted) [a-z]+") ?
                MagicTargetFilterFactory.ATTACHED : arg.permanents(affected);
            if (arg.group("any") != null) {
                arg.parser().addAbility(affected + " " + arg.group("any"), card);
            }
            PermanentSpecParser.ofStatic(arg).addStatics(card, filter);
            if (arg.group("also") != null) {
                card.add(MagicStatic.genABStatic(filter, arg.createAbilities(arg.group("also"))));
            }
        }
    },
    LordPumpGain(ARG.WORDRUN + " get(s)? " + ARG.PT + "(,)? (and|has|and have) " + ARG.ANY, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int[] pt = ARG.pt(arg);
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun(arg));
            final MagicAbilityList abList = arg.createAbilities(ARG.any(arg));
            card.add(MagicStatic.genPTStatic(filter, pt[0], pt[1]));
            card.add(MagicStatic.genABStatic(filter, abList));
        }
    },
    LordPump(ARG.WORDRUN + " get(s)? " + ARG.PT, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int[] pt = ARG.pt(arg);
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun(arg));
            card.add(MagicStatic.genPTStatic(filter, pt[0], pt[1]));
        }
    },
    LordPumpEach(ARG.WORDRUN + " get(s)? " + ARG.PT + " for each " + ARG.WORDRUN2 + "\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicPowerToughness pt = ARG.mpt(arg);
            final MagicTargetFilter<MagicPermanent> affected = arg.permanents(ARG.wordrun(arg));
            final MagicAmount count = arg.amount(ARG.wordrun2(arg));
            card.add(MagicStatic.genPTStatic(affected, count, pt));
        }
    },
    LordPumpX(ARG.WORDRUN + " get(s)? " + ARG.XPT + ", where X is " + ARG.WORDRUN2 + "\\.", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final String[] ptStr = ARG.ptStr(arg);
            final MagicPowerToughness pt = new MagicPowerToughness(
                MagicAmountParser.getXSign(ptStr[0], 1),
                MagicAmountParser.getXSign(ptStr[1], 1)
            );
            final MagicTargetFilter<MagicPermanent> affected = arg.permanents(ARG.wordrun(arg));
            final MagicAmount count = arg.amount(ARG.wordrun2(arg));
            card.add(MagicStatic.genPTStatic(affected, count, pt));
        }
    },
    // not for "can attack as though it didn't have defender"
    LordGain(ARG.WORDRUN + " (?<!didn't )(have|has) " + ARG.ANY, 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun(arg));
            final MagicAbilityList abList = arg.createAbilities(ARG.any(arg));
            card.add(MagicStatic.genABStatic(filter, abList));
        }
    },
    LordGainCan(ARG.WORDRUN + " (?<any>(can|can't|doesn't|don't untap|attack(s)?) .+)", 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicTargetFilter<MagicPermanent> filter = arg.permanents(ARG.wordrun(arg));
            final MagicAbilityList abList = arg.createAbilities(ARG.any(arg));
            card.add(MagicStatic.genABGameStatic(filter, abList));
        }
    },
    Renown(keyword("renown", NUMBER),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(DamageIsDealtTrigger.Renown(n));
        }
    },
    Fabricate(keyword("fabricate", NUMBER),10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            card.add(EntersBattlefieldTrigger.Fabricate(n));
        }
    },
    Partner(keyword("partner"), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            //Does nothing as commander rules are not implemented
        }
    },
    Undaunted(keyword("undaunted"), 10) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final MagicCardDefinition cardDef = (MagicCardDefinition)card;
            card.add(MagicHandCastActivation.reduction(cardDef, MagicAmountFactory.One));
        }
    },
    Suspend(keyword("suspend", NUMBER, SPACE_OR_DASH_MANA), 0) {
        @Override
        protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
            final int n = ARG.number(arg);
            final MagicManaCost manaCost = MagicManaCost.create(ARG.manacost(arg));
            card.add(new MagicSuspendActivation(n, manaCost));
        }
    },
    ;

    public static final Set<MagicAbility> PROTECTION_FLAGS = EnumSet.range(ProtectionFromBlack, ProtectionFromEverything);

    public static final Set<MagicAbility> LANDWALK_FLAGS = EnumSet.range(Plainswalk, NonbasicLandwalk);


    private final MagicKeyword keyword;
    private final Pattern pattern;
    private final String name;
    private final int score;

    private MagicAbility(final MagicKeyword aKeyword, final int aScore) {
        this(aKeyword.toRegex(), aKeyword, aScore);
    }

    private MagicAbility(final String regex, final int aScore) {
        this(regex, null, aScore);
    }

    private MagicAbility(final String regex, final MagicKeyword aKeyword, final int aScore) {
        keyword = aKeyword;
        pattern = Pattern.compile(regex + "(\\.)?", Pattern.CASE_INSENSITIVE);
        name  = regex.replace("\\", "");
        score = aScore;
    }

    public String getName() {
        return name;
    }

    /** null if it is not a keyword, or one with arguments of its own */
    public MagicKeyword getKeyword() {
        return keyword;
    }

    protected void addAbilityImpl(final MagicAbilityStore card, final RuleMatch arg) {
    }

    public void addAbility(final MagicAbilityStore card, final String ability) {
        addAbility(card, RuleMatch.of(matched(ability)));
    }

    public void addAbility(final MagicAbilityStore card, final RuleMatch match) {
        card.addAbility(this);
        addAbilityImpl(card, match);
    }

    public void addAbility(final MagicAbilityStore card) {
        card.addAbility(this);
        addAbilityImpl(card, null);
    }

    @Override
    public String toString() {
        return name;
    }

    private int getScore() {
        return score;
    }

    public static int getScore(final Set<MagicAbility> flags) {
        int score=0;
        for (final MagicAbility ability : flags) {
            score+=ability.getScore();
        }
        return score;
    }

    public boolean matches(final String rule) {
        return pattern.matcher(rule).matches();
    }

    public Matcher matched(final String rule) {
        final Matcher matcher = pattern.matcher(rule);
        final boolean matches = matcher.matches();
        if (!matches) {
            throw new RuntimeException("unknown ability: \"" + rule + "\"");
        }
        return matcher;
    }

    public static String renameThis(final String text) {
        return text.replaceAll("\\b(T|t)his (creature|land|artifact|enchantment|permanent)( |\\.|'s|\\b)", "SN$3");
    }

    public static MagicAbility getAbility(final String name) {
        for (final MagicAbility ability : values()) {
            if (ability.matches(name)) {
                return ability;
            }
        }
        throw new ScriptParseException("unknown ability \"" + name + "\"");
    }

    public static MagicAbilityList getAbilityList(final String[] names) {
        final MagicAbilityList abilityList = new MagicAbilityList();
        for (final String name : names) {
            RulesText.parser().addGranted(name, abilityList);
        }
        return abilityList;
    }

    public static MagicAbilityList getAbilityList(final Set<MagicAbility> abilities) {
        final MagicAbilityList abilityList = new MagicAbilityList();
        for (final MagicAbility ability : abilities) {
            ability.addAbility(abilityList);
        }
        return abilityList;
    }

    public static MagicAbilityList getAbilityList(final String names) {
        return RulesText.parser().abilities(names).requireNoStatics(names);
    }

    public static Set<MagicAbility> of(final MagicAbility first, MagicAbility... rest) {
        return EnumSet.of(first, rest);
    }

    public static Set<MagicAbility> noneOf() {
        return EnumSet.noneOf(MagicAbility.class);
    }

    public static MagicAbility CannotBeTheTarget(final MagicPlayer player) {
        return player.getIndex() == 0 ?
            CannotBeTheTarget0 :
            CannotBeTheTarget1;
    }
}
