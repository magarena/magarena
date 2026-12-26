package magic.model.mstatic;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import groovy.lang.GroovyObject;
import magic.model.MagicAbility;
import magic.model.MagicAbilityList;
import magic.model.MagicAmount;
import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicChangeCardDefinition;
import magic.model.MagicColor;
import magic.model.MagicCounterType;
import magic.model.MagicGame;
import magic.model.MagicManaCost;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicPlayerState;
import magic.model.MagicPowerToughness;
import magic.model.MagicSubType;
import magic.model.MagicType;
import magic.model.MurmurHash3;
import magic.model.ScriptState;
import magic.model.action.ChangePlayerStateAction;
import magic.model.action.PutStateTriggerOnStackAction;
import magic.model.action.RemoveStaticAction;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicEvent;
import magic.model.event.MagicSourceEvent;
import magic.model.target.MagicPermanentTargetFilter;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;

public abstract class MagicStatic extends MagicDummyModifier implements MagicChangeCardDefinition {

    public static final boolean UntilEOT = true;
    public static final boolean Forever = !UntilEOT;

    //permanents affected by the static effect
    private MagicTargetFilter<MagicPermanent> filter;

    //layer where this effect operate
    private final MagicLayer layer;

    private final boolean isUntilEOT;

    private long scriptStateId;

    protected MagicStatic(final MagicLayer aLayer, final MagicTargetFilter<MagicPermanent> aFilter, final boolean aIsUntilEOT) {
        filter = aFilter;
        layer = aLayer;
        isUntilEOT = aIsUntilEOT;
    }

    protected MagicStatic(final MagicLayer aLayer, final MagicTargetFilter<MagicPermanent> aFilter) {
        this(aLayer, aFilter, Forever);
    }

    protected MagicStatic(final MagicLayer aLayer, final boolean aIsUntilEOT) {
        this(aLayer, MagicTargetFilterFactory.NONE, aIsUntilEOT);
    }

    protected MagicStatic(final MagicLayer aLayer) {
        this(aLayer, MagicTargetFilterFactory.NONE, Forever);
    }

    @Override
    public void change(final MagicCardDefinition cdef) {
        cdef.addStatic(this);
    }

    public final MagicLayer getLayer() {
        return layer;
    }

    /** Whether the affected permanents lose all abilities, before the other changes of this static. */
    public boolean losesAbilities() {
        return false;
    }

    public final boolean isUntilEOT() {
        return isUntilEOT;
    }

    /** Is made from what it keeps for a static of a card script, one in Java that is made during the game has its own. */
    public long getStateId() {
        if (this instanceof GroovyObject) {
            if (scriptStateId == 0) {
                scriptStateId = stateId(ScriptState.getId((GroovyObject)this));
            }
            return scriptStateId;
        }
        return hashCode();
    }

    /**
     * For getStateId of a static that is made during the game, so that it is the same each time, as the AI looks up
     * states by id.
     *
     * @param captured everything that the static depends on, or different states have the same id
     */
    protected final long stateId(final long... captured) {
        return MurmurHash3.hash(new long[] {
            getClass().hashCode(),
            isUntilEOT ? -1L : 1L,
            MurmurHash3.hash(captured),
        });
    }

    public boolean accept(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
        if (filter == MagicTargetFilterFactory.NONE) {
            return source == target && condition(game, source, target);
        } else {
            return filter.accept(source, source.getController(), target) && condition(game, source, target);
        }
    }

    public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
        return true;
    }

    public static boolean acceptLinked(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
        if (source.isEquipment()) {
            return source.getEquippedCreature() == target;
        } else if (source.isEnchantment()) {
            return source.getEnchantedPermanent() == target;
        } else {
            return source.getPairedCreature() == target ||
                (source == target && source.isPaired());
        }
    }

    public static MagicStatic genPTStatic(final MagicTargetFilter<MagicPermanent> affected, final MagicAmount count, final MagicPowerToughness given) {
        return new MagicStatic(MagicLayer.ModPT, affected) {
            @Override
            public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness pt) {
                final int amt = count.getPositiveAmount(source, source.getController());
                pt.add(given.power() * amt, given.toughness() * amt);
            }
        };
    }

    public static MagicStatic genPTStatic(final MagicTargetFilter<MagicPermanent> affected, final int givenPower, final int givenToughness) {
        return new MagicStatic(MagicLayer.ModPT, affected) {
            @Override
            public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness pt) {
                pt.add(givenPower, givenToughness);
            }
        };
    }

    public static MagicStatic genPTStatic(final MagicCondition condition, final int givenPower, final int givenToughness) {
        return new MagicStatic(MagicLayer.ModPT) {
            @Override
            public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness pt) {
                pt.add(givenPower, givenToughness);
            }
            @Override
            public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                return condition.accept(source);
            }
        };
    }

    public static MagicStatic genPTStatic(final MagicCondition condition, final MagicTargetFilter<MagicPermanent> filter, final int givenPower, final int givenToughness) {
        return new MagicStatic(MagicLayer.ModPT, filter) {
            @Override
            public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness pt) {
                pt.add(givenPower, givenToughness);
            }
            @Override
            public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                return condition.accept(source);
            }
        };
    }

    public static MagicStatic genPTStatic(final int givenPower, final int givenToughness) {
        return new MagicStatic(MagicLayer.ModPT) {
            @Override
            public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness pt) {
                pt.add(givenPower, givenToughness);
            }
            @Override
            public boolean accept(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                return MagicStatic.acceptLinked(game, source, target);
            }
        };
    }

    /** only for what has the effect */
    public static MagicStatic genPTSetStatic(final int givenPower, final int givenToughness) {
        return genPTSetStatic(MagicTargetFilterFactory.NONE, givenPower, givenToughness);
    }

    public static MagicStatic genPTSetStatic(final MagicTargetFilter<MagicPermanent> affected, final int givenPower, final int givenToughness) {
        return new MagicStatic(MagicLayer.SetPT, affected) {
            @Override
            public long getStateId() {
                return stateId(affected.hashCode(), givenPower, givenToughness);
            }
            @Override
            public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness pt) {
                pt.set(givenPower, givenToughness);
            }
        };
    }

    /** Other abilities than those in the list, which can be null, are lost. */
    public static MagicStatic genLoseAbilitiesStatic(final MagicTargetFilter<MagicPermanent> affected, final MagicAbilityList abilityList) {
        return new MagicStatic(MagicLayer.Ability, affected) {
            @Override
            public boolean losesAbilities() {
                return true;
            }
            @Override
            public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent, final Set<MagicAbility> flags) {
                if (abilityList != null) {
                    abilityList.giveAbility(permanent, flags);
                }
            }
        };
    }

    public static MagicStatic genABStatic(final MagicTargetFilter<MagicPermanent> filter, final MagicAbilityList abilityList) {
        return new MagicStatic(MagicLayer.Ability, filter) {
            @Override
            public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent, final Set<MagicAbility> flags) {
                abilityList.giveAbility(permanent, flags);
            }
        };
    }

    public static MagicStatic genABStatic(final MagicCondition condition, final MagicTargetFilter<MagicPermanent> filter, final MagicAbilityList abilityList) {
        return new MagicStatic(MagicLayer.AbilityCond, filter) {
            @Override
            public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent, final Set<MagicAbility> flags) {
                abilityList.giveAbility(permanent, flags);
            }
            @Override
            public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                return condition.accept(source);
            }
        };
    }

    public static MagicStatic genABStatic(final MagicCondition condition, final MagicAbilityList abilityList) {
        return new MagicStatic(MagicLayer.AbilityCond) {
            @Override
            public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent, final Set<MagicAbility> flags) {
                abilityList.giveAbility(permanent, flags);
            }
            @Override
            public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                return condition.accept(source);
            }
        };
    }

    public static MagicStatic linkedABStatic(final MagicCondition condition, final MagicAbilityList abilityList) {
        return new MagicStatic(MagicLayer.Ability) {
            @Override
            public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent, final Set<MagicAbility> flags) {
                abilityList.giveAbility(permanent, flags);
            }
            @Override
            public boolean accept(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                return MagicStatic.acceptLinked(game, source, target) && condition.accept(source);
            }
        };
    }

    public static MagicStatic linkedABStatic(final MagicAbilityList abilityList) {
        return new MagicStatic(MagicLayer.Ability) {
            @Override
            public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent, final Set<MagicAbility> flags) {
                abilityList.giveAbility(permanent, flags);
            }
            @Override
            public boolean accept(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                return MagicStatic.acceptLinked(game, source, target);
            }
        };
    }

    public static MagicStatic genABGameStatic(final MagicTargetFilter<MagicPermanent> filter, final MagicAbilityList abilityList) {
        return new MagicStatic(MagicLayer.Game) {
            @Override
            public void modGame(final MagicPermanent source, final MagicGame game) {
                for (final MagicPermanent it : filter.filter(source)) {
                    it.addAbility(abilityList);
                }
            }
        };
    }

    public static MagicStatic genTypeStatic(final MagicTargetFilter<MagicPermanent> affected, final int givenTypeFlags) {
        return new MagicStatic(MagicLayer.Type, affected) {
            @Override
            public int getTypeFlags(final MagicPermanent permanent,final int flags) {
                return flags | givenTypeFlags;
            }
        };
    }

    public static MagicStatic genSTStatic(final MagicTargetFilter<MagicPermanent> affected, final Set<MagicSubType> givenSubTypeFlags) {
        return new MagicStatic(MagicLayer.Type, affected) {
            @Override
            public void modSubTypeFlags(final MagicPermanent permanent, final Set<MagicSubType> flags) {
                flags.addAll(givenSubTypeFlags);
            }
        };
    }

    /** Other card types, if there are any new ones, and other creature types are lost. */
    public static MagicStatic genReplaceTypesStatic(
        final MagicTargetFilter<MagicPermanent> affected,
        final Set<MagicType> types,
        final Set<MagicSubType> subTypes
    ) {
        return new MagicStatic(MagicLayer.Type, affected) {
            @Override
            public int getTypeFlags(final MagicPermanent permanent, final int flags) {
                return types.isEmpty() ? flags : replaceCardTypes(flags, types);
            }
            @Override
            public void modSubTypeFlags(final MagicPermanent permanent, final Set<MagicSubType> flags) {
                flags.removeAll(types.isEmpty() ? MagicSubType.ALL_CREATURES : EnumSet.allOf(MagicSubType.class));
                flags.addAll(subTypes);
            }
        };
    }

    /** Supertypes such as legendary are not card types, so they stay. */
    private static int replaceCardTypes(final int flags, final Set<MagicType> types) {
        int supertypes = 0;
        for (final MagicType supertype : MagicType.SUPERTYPES) {
            supertypes |= supertype.getMask();
        }
        int result = flags & supertypes;
        for (final MagicType type : types) {
            result |= type.getMask();
        }
        return result;
    }

    /**
     * Lands become other basic lands: they lose their land types and abilities. The mana abilities are from
     * the new types, see {@link MagicPermanentStatic#BasicLandEffect}.
     * If isOnlyLand they also lose their other card types, but not supertypes such as legendary.
     */
    public static MagicStatic genBasicLandStatic(
        final MagicTargetFilter<MagicPermanent> affected,
        final Set<MagicSubType> basicLandTypes,
        final boolean isOnlyLand,
        final boolean duration
    ) {
        return new MagicStatic(MagicLayer.Type, affected, duration) {
            @Override
            public long getStateId() {
                return stateId(affected.hashCode(), basicLandTypes.hashCode(), isOnlyLand ? 1 : 0);
            }
            @Override
            public boolean losesAbilities() {
                return true;
            }
            @Override
            public int getTypeFlags(final MagicPermanent permanent, final int flags) {
                return isOnlyLand ? replaceCardTypes(flags, Collections.singleton(MagicType.Land)) : flags;
            }
            @Override
            public void modSubTypeFlags(final MagicPermanent permanent, final Set<MagicSubType> flags) {
                if (isOnlyLand) {
                    flags.clear();
                }
                flags.removeAll(MagicSubType.ALL_LANDS);
                flags.addAll(basicLandTypes);
            }
        };
    }

    public static MagicStatic BecomesBasicLand(final MagicSubType basicLandType, final boolean duration) {
        return genBasicLandStatic(MagicTargetFilterFactory.NONE, Collections.singleton(basicLandType), false, duration);
    }

    public static MagicStatic genColorStatic(final MagicTargetFilter<MagicPermanent> affected, final int givenColorFlags, final boolean isAddition) {
        return new MagicStatic(MagicLayer.Color, affected) {
            @Override
            public int getColorFlags(final MagicPermanent permanent, final int flags) {
                return isAddition ? flags | givenColorFlags : givenColorFlags;
            }
        };
    }

    public static MagicStatic SetPT(final int power, final int toughness, final boolean duration) {
        return new MagicStatic(MagicLayer.SetPT, duration) {
            @Override
            public long getStateId() {
                return stateId(power, toughness);
            }
            @Override
            public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness pt) {
                pt.set(power, toughness);
            }
        };
    }

    public static MagicStatic SetToughness(final int toughness, final boolean duration) {
        return new MagicStatic(MagicLayer.SetPT, duration) {
            @Override
            public long getStateId() {
                return stateId(toughness);
            }
            @Override
            public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness pt) {
                pt.setToughness(toughness);
            }
        };
    }

    /** Lands that the player may play this turn in addition. */
    public static MagicStatic AdditionalLands(final int playerIndex, final int amount) {
        return new MagicStatic(MagicLayer.Game, UntilEOT) {
            @Override
            public long getStateId() {
                return stateId(playerIndex, amount);
            }
            @Override
            public void modGame(final MagicPermanent source, final MagicGame game) {
                for (int i = 0; i < amount; i++) {
                    game.incMaxLands();
                }
            }
            @Override
            public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                return game.getTurnPlayer().getIndex() == playerIndex;
            }
        };
    }

    public static MagicStatic BecomesColor(final MagicColor color, final boolean duration) {
        return new MagicStatic(MagicLayer.Color, duration) {
            @Override
            public long getStateId() {
                return stateId(color.getMask());
            }
            @Override
            public int getColorFlags(final MagicPermanent permanent,final int flags) {
                return color.getMask();
            }
        };
    }

    public static MagicStatic ControlEnchanted = new MagicStatic(MagicLayer.Control) {
        @Override
        public MagicPlayer getController(final MagicPermanent source, final MagicPermanent target, final MagicPlayer player) {
            return source.getController();
        }
        @Override
        public boolean accept(final MagicGame game, final MagicPermanent source, final MagicPermanent target) {
            return source.getEnchantedPermanent() == target;
        }
    };

    public static MagicStatic ControlAsLongAsSourceIsOnBattlefield(final MagicPlayer you, final MagicPermanent target) {
        final MagicTargetFilter<MagicPermanent> filter = new MagicPermanentTargetFilter(target);
        final long targetId = target.getId();
        return new MagicStatic(MagicLayer.Control,filter) {
            @Override
            public long getStateId() {
                return stateId(targetId);
            }
            @Override
            public MagicPlayer getController(final MagicPermanent source, final MagicPermanent permanent, final MagicPlayer player) {
                return source.getController();
            }
        };
    }

    public static MagicStatic ControlAsLongAsYouControlSource(final MagicPlayer you, final MagicPermanent target) {
        final MagicTargetFilter<MagicPermanent> filter = new MagicPermanentTargetFilter(target);
        final long targetId = target.getId();
        final int yourIndex = you.getIndex();
        return new MagicStatic(MagicLayer.Control,filter) {
            @Override
            public long getStateId() {
                return stateId(yourIndex, targetId);
            }
            @Override
            public MagicPlayer getController(final MagicPermanent source, final MagicPermanent permanent, final MagicPlayer player) {
                return source.getController();
            }
            @Override
            public boolean condition(final MagicGame game, final MagicPermanent source, final MagicPermanent target) {
                if (yourIndex != source.getController().getIndex()) {
                    //remove this static after the update
                    game.addDelayedAction(new RemoveStaticAction(source, this));
                    return false;
                } else {
                    return true;
                }
            }
        };
    }

    public static MagicStatic ControlAsLongAsYouControlSourceAndSourceIsTapped(final MagicPlayer you, final MagicPermanent target) {
        final MagicTargetFilter<MagicPermanent> filter = new MagicPermanentTargetFilter(target);
        final long targetId = target.getId();
        final int yourIndex = you.getIndex();
        return new MagicStatic(MagicLayer.Control,filter) {
            @Override
            public long getStateId() {
                return stateId(yourIndex, targetId);
            }
            @Override
            public MagicPlayer getController(final MagicPermanent source, final MagicPermanent permanent, final MagicPlayer player) {
                return source.getController();
            }
            @Override
            public boolean condition(final MagicGame game, final MagicPermanent source, final MagicPermanent target) {
                if (yourIndex != source.getController().getIndex() || source.isUntapped()) {
                    //remove this static after the update
                    game.addDelayedAction(new RemoveStaticAction(source, this));
                    return false;
                } else {
                    return true;
                }
            }
        };
    }

    public static MagicStatic ControlAsLongAsSourceIsTapped(final MagicPlayer you, final MagicPermanent target) {
        final MagicTargetFilter<MagicPermanent> filter = new MagicPermanentTargetFilter(target);
        final long targetId = target.getId();
        return new MagicStatic(MagicLayer.Control,filter) {
            @Override
            public long getStateId() {
                return stateId(targetId);
            }
            @Override
            public MagicPlayer getController(final MagicPermanent source, final MagicPermanent permanent, final MagicPlayer player) {
                return source.getController();
            }
            @Override
            public boolean condition(final MagicGame game, final MagicPermanent source, final MagicPermanent target) {
                if (source.isUntapped()) {
                    //remove this static after the update
                    game.addDelayedAction(new RemoveStaticAction(source, this));
                    return false;
                } else {
                    return true;
                }
            }
        };
    }

    public static MagicStatic Unleash = new MagicStatic(MagicLayer.Ability) {
        @Override
        public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent, final Set<MagicAbility> flags) {
            flags.add(MagicAbility.CannotBlock);
        }
        @Override
        public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
            return source.hasCounters(MagicCounterType.PlusOne);
        }
    };

    public static MagicStatic SwitchPT = new MagicStatic(MagicLayer.SwitchPT, MagicStatic.UntilEOT) {
        @Override
        public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness pt) {
            pt.set(pt.toughness(),pt.power());
        }
    };

    public static MagicStatic Vampire = new MagicStatic(MagicLayer.Type) {
        @Override
        public void modSubTypeFlags(final MagicPermanent permanent,final Set<MagicSubType> flags) {
            flags.add(MagicSubType.Vampire);
        }
    };

    public static MagicStatic IsBlack = new MagicStatic(MagicLayer.Color) {
        @Override
        public int getColorFlags(final MagicPermanent permanent,final int flags) {
            return MagicColor.Black.getMask();
        }
    };

    public static MagicStatic IsWhite = new MagicStatic(MagicLayer.Color) {
        @Override
        public int getColorFlags(final MagicPermanent permanent, final int flags) {
            return MagicColor.White.getMask();
        }
    };

    public static MagicStatic Artifact = new MagicStatic(MagicLayer.Type) {
        @Override
        public int getTypeFlags(final MagicPermanent permanent,final int flags) {
            return flags | MagicType.Artifact.getMask();
        }
    };

    public static MagicStatic AllCreatureTypesUntilEOT = new MagicStatic(MagicLayer.Type, UntilEOT) {
        @Override
        public void modSubTypeFlags(final MagicPermanent permanent, final Set<MagicSubType> flags) {
            flags.addAll(MagicSubType.ALL_CREATURES);
        }
    };

    public static MagicStatic Bestowed = new MagicStatic(MagicLayer.Type) {
        @Override
        public int getTypeFlags(final MagicPermanent permanent,final int flags) {
            return flags & ~MagicType.Creature.getMask();
        }
        @Override
        public void modSubTypeFlags(final MagicPermanent permanent,final Set<MagicSubType> flags) {
            flags.removeAll(MagicSubType.ALL_CREATURES);
            flags.add(MagicSubType.Aura);
        }
        @Override
        public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
            return source.getEnchantedPermanent().isValid();
        }
    };

    public static MagicStatic LoseAbilities = new MagicStatic(MagicLayer.Ability, MagicStatic.UntilEOT) {
        @Override
        public boolean losesAbilities() {
            return true;
        }
    };

    public static MagicStatic AsLongAsCond(final MagicPermanent chosen, final int P, final int T, final MagicCondition cond) {
        final long id = chosen.getId();
        return new MagicStatic(MagicLayer.ModPT) {
            @Override
            public long getStateId() {
                return stateId(id, P, T, cond.hashCode());
            }
            @Override
            public boolean accept(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                return target.getId() == id && condition(game, source, target);
            }
            @Override
            public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness pt) {
                pt.add(P,T);
            }
            @Override
            public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                if (cond.accept(source)) {
                    return true;
                } else {
                    //remove this static after the update
                    game.addDelayedAction(new RemoveStaticAction(source, this));
                    return false;
                }
            }
        };
    }

    public static MagicStatic AsLongAsCond(final MagicPermanent chosen, final MagicAbility ability, final MagicCondition cond) {
        final long id = chosen.getId();
        return new MagicStatic(MagicLayer.Ability) {
            @Override
            public long getStateId() {
                return stateId(id, ability.ordinal(), cond.hashCode());
            }
            @Override
            public boolean accept(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                return target.getId() == id && condition(game, source, target);
            }
            @Override
            public void modAbilityFlags(final MagicPermanent source,final MagicPermanent permanent,final Set<MagicAbility> flags) {
                permanent.addAbility(ability, flags);
            }
            @Override
            public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                if (cond.accept(source)) {
                    return true;
                } else {
                    //remove this static after the update
                    game.addDelayedAction(new RemoveStaticAction(source, this));
                    return false;
                }
            }
        };
    }

    public static MagicStatic StateTrigger(final MagicCondition cond, final MagicSourceEvent effect) {
        return new MagicStatic(MagicLayer.Game) {
            @Override
            public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
                return cond.accept(source);
            }
            @Override
            public void modGame(final MagicPermanent source, final MagicGame game) {
                final MagicEvent event = effect.getTriggerEvent(source);
                if (event.isValid()) {
                    game.doAction(new PutStateTriggerOnStackAction(event));
                }
            }
        };
    }

    public static MagicStatic YourCostReduction(final MagicTargetFilter<MagicCard> filter, final MagicManaCost cost) {
        return new MagicStatic(MagicLayer.CostReduction) {
            @Override
            public MagicManaCost reduceCost(final MagicPermanent source, final MagicCard card, final MagicManaCost originalCost) {
                if (filter.accept(source, source.getController(), card) && source.isFriend(card)) {
                    return originalCost.reducedBy(cost);
                } else {
                    return originalCost;
                }
            }
        };
    }

    public static MagicStatic YourCostIncrease(final MagicTargetFilter<MagicCard> filter, final MagicManaCost cost) {
        return new MagicStatic(MagicLayer.CostIncrease) {
            @Override
            public MagicManaCost increaseCost(final MagicPermanent source, final MagicCard card, final MagicManaCost originalCost) {
                if (filter.accept(source, source.getController(), card) && source.isFriend(card)) {
                    return originalCost.increasedBy(cost);
                } else {
                    return originalCost;
                }
            }
        };
    }

    public static MagicStatic CostIncrease(final MagicTargetFilter<MagicCard> filter, final MagicManaCost cost) {
        return new MagicStatic(MagicLayer.CostIncrease) {
            @Override
            public MagicManaCost increaseCost(final MagicPermanent source, final MagicCard card, final MagicManaCost originalCost) {
                if (filter.accept(source, source.getController(), card)) {
                    return originalCost.increasedBy(cost);
                } else {
                    return originalCost;
                }
            }
        };
    }

    public static MagicStatic Ascend = new MagicStatic(MagicLayer.Game) {
        @Override
        public boolean condition(final MagicGame game,final MagicPermanent source,final MagicPermanent target) {
            final MagicPlayer controller = source.getController();
            return !controller.hasState(MagicPlayerState.CitysBlessing) && controller.getNrOfPermanents() >= 10;
        }
        @Override
        public void modGame(final MagicPermanent source, final MagicGame game) {
            game.doAction(new ChangePlayerStateAction(source.getController(), MagicPlayerState.CitysBlessing));
        }
    };
}
