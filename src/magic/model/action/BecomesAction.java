package magic.model.action;

import java.util.Collections;
import java.util.Set;

import magic.model.MagicAbilityList;
import magic.model.MagicColor;
import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPowerToughness;
import magic.model.MagicSubType;
import magic.model.MagicType;
import magic.model.mstatic.MagicLayer;
import magic.model.mstatic.MagicStatic;

public class BecomesAction extends MagicAction {

    private final MagicPermanent permanent;
    private final int[] pt;
    // null if there is no change, empty for colorless
    private final Set<MagicColor> color;
    private final Set<MagicSubType> subType;
    private final Set<MagicType> type;
    private final MagicAbilityList ability;
    private final boolean duration;
    private final boolean additionTo;
    // null if it does not become a basic land
    private final MagicStatic basicLand;

    public BecomesAction(
        final MagicPermanent aPermanent,
        final int[] aPt,
        final Set<MagicColor> aColor,
        final Set<MagicSubType> aSubType,
        final Set<MagicType> aType,
        final MagicAbilityList aAbility,
        final boolean aDuration,
        final boolean aAdditionTo
    ) {
        permanent = aPermanent;
        pt=aPt;
        color=aColor;
        subType=aSubType;
        type=aType;
        ability=aAbility;
        duration=aDuration;
        additionTo=aAdditionTo;
        basicLand=null;
    }

    /** Becomes a basic land with the given static, which replaces the land types and abilities. */
    public BecomesAction(final MagicPermanent aPermanent, final Set<MagicColor> aColor, final MagicStatic aBasicLand, final boolean aDuration) {
        permanent = aPermanent;
        pt=null;
        color=aColor;
        subType=Collections.emptySet();
        type=Collections.emptySet();
        ability=null;
        duration=aDuration;
        additionTo=false;
        basicLand=aBasicLand;
    }

    public BecomesAction(final MagicPermanent aPermanent, final Set<MagicColor> aColor, final boolean aDuration, final boolean aAdditionTo) {
        this(aPermanent, null, aColor, Collections.<MagicSubType>emptySet(), Collections.<MagicType>emptySet(), null, aDuration, aAdditionTo);
    }

    public BecomesAction(final MagicPermanent aPermanent, final Set<MagicType> aType, final boolean aDuration) {
        this(aPermanent, null, null, Collections.<MagicSubType>emptySet(), aType, null, aDuration, false);
    }

    public BecomesAction(final MagicPermanent aPermanent, final int[] aPt, final Set<MagicSubType> aSubType, final Set<MagicType> aType) {
        this(aPermanent, aPt, null, aSubType, aType, null, MagicStatic.UntilEOT, false);
    }

    public BecomesAction(final MagicPermanent aPermanent, final int[] aPt, final Set<MagicSubType> aSubType, final Set<MagicType> aType, final boolean aDuration) {
        this(aPermanent, aPt, null, aSubType, aType, null, aDuration, false);
    }

    // The statics are made in static methods to keep only what they depend on, which is what their ids are made of.

    private static MagicStatic setPT(final int power, final int toughness, final boolean duration) {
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

    private static MagicStatic setColors(final int mask, final boolean isAddition, final boolean duration) {
        return new MagicStatic(MagicLayer.Color, duration) {
            @Override
            public long getStateId() {
                return stateId(mask, isAddition ? 1 : 0);
            }
            @Override
            public int getColorFlags(final MagicPermanent permanent, final int flags) {
                return isAddition ? flags | mask : mask;
            }
        };
    }

    private static MagicStatic setTypes(final int mask, final boolean isAddition, final boolean duration) {
        return new MagicStatic(MagicLayer.Type, duration) {
            @Override
            public long getStateId() {
                return stateId(mask, isAddition ? 1 : 0);
            }
            @Override
            public int getTypeFlags(final MagicPermanent permanent, final int flags) {
                return isAddition ? flags | mask : mask;
            }
        };
    }

    private static MagicStatic setSubTypes(final Set<MagicSubType> subTypes, final boolean isAddition, final boolean duration) {
        return new MagicStatic(MagicLayer.Type, duration) {
            @Override
            public long getStateId() {
                return stateId(subTypes.hashCode(), isAddition ? 1 : 0);
            }
            @Override
            public void modSubTypeFlags(final MagicPermanent permanent, final Set<MagicSubType> flags) {
                if (!isAddition) {
                    flags.clear();
                }
                flags.addAll(subTypes);
            }
        };
    }

    @Override
    public void doAction(final MagicGame game) {
        // turning into an artifact creature retains previous types and subtypes
        final boolean keepsTypes = additionTo || (type.contains(MagicType.Creature) && type.contains(MagicType.Artifact));
        if (pt != null) {
            game.doAction(new AddStaticAction(permanent, setPT(pt[0], pt[1], duration)));
        }
        if (color != null) {
            int mask = 0;
            for (final MagicColor element : color) {
                mask |= element.getMask();
            }
            game.doAction(new AddStaticAction(permanent, setColors(mask, additionTo, duration)));
        }
        if (basicLand != null) {
            game.doAction(new AddStaticAction(permanent, basicLand));
        }
        if (!type.isEmpty()) {
            int mask = 0;
            for (final MagicType element : type) {
                mask |= element.getMask();
            }
            game.doAction(new AddStaticAction(permanent, setTypes(mask, keepsTypes, duration)));
        }
        if (!subType.isEmpty()) {
            game.doAction(new AddStaticAction(permanent, setSubTypes(subType, keepsTypes, duration)));
        }
        if (ability != null) {
            game.doAction(new GainAbilityAction(permanent, ability, duration));
        }
    }

    @Override
    public void undoAction(final MagicGame game) {}
}
