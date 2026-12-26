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
import magic.model.MurmurHash3;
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

    /** The same for equal changes, as statics are made each time and the AI looks up states by id. */
    private long stateId(final MagicLayer layer, final long value, final long value2) {
        return MurmurHash3.hash(new long[] {
            layer.ordinal(),
            duration ? -1L : 1L,
            additionTo ? -1L : 1L,
            value,
            value2,
        });
    }

    @Override
    public void doAction(final MagicGame game) {
        if (pt != null) {
            final MagicStatic PT = new MagicStatic(MagicLayer.SetPT, duration) {
                @Override
                public long getStateId() {
                    return stateId(MagicLayer.SetPT, pt[0], pt[1]);
                }
                @Override
                public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness bPt) {
                    bPt.set(pt[0], pt[1]);
                }
            };
            game.doAction(new AddStaticAction(permanent, PT));
        }
        if (color != null) {
            int _mask = 0;
            for (final MagicColor element : color) {
                _mask |= element.getMask();
            }
            final int mask = _mask;
            final MagicStatic C = new MagicStatic(MagicLayer.Color, duration) {
                @Override
                public long getStateId() {
                    return stateId(MagicLayer.Color, mask, 0);
                }
                @Override
                public int getColorFlags(final MagicPermanent permanent,final int flags) {
                    // if color change is in addition to original colors, return all
                    if (additionTo) {
                        return flags | mask;
                    // if color change replaces original color, return changes
                    } else {
                        return mask;
                    }
                }
            };
            game.doAction(new AddStaticAction(permanent, C));
        }
        if (basicLand != null) {
            game.doAction(new AddStaticAction(permanent, basicLand));
        }
        if (!type.isEmpty()) {
            int _mask = 0;
            for (final MagicType element : type) {
                _mask |= element.getMask();
            }
            final int mask = _mask;
            final MagicStatic T = new MagicStatic(MagicLayer.Type, duration) {
                @Override
                public long getStateId() {
                    return stateId(MagicLayer.Type, mask, type.hashCode());
                }
                @Override
                public int getTypeFlags(final MagicPermanent permanent,final int flags) {
                    // turning into an artifact creature retains previous types
                    if (additionTo || (type.contains(MagicType.Creature) && type.contains(MagicType.Artifact))) {
                        return flags | mask;
                    } else {
                        return mask;
                    }
                }
            };
            game.doAction(new AddStaticAction(permanent, T));
        }
        if (!subType.isEmpty()) {
            final MagicStatic ST = new MagicStatic(MagicLayer.Type, duration) {
                @Override
                public long getStateId() {
                    return stateId(MagicLayer.Type, subType.hashCode(), type.hashCode());
                }
                @Override
                public void modSubTypeFlags(final MagicPermanent permanent, final Set<MagicSubType> flags) {
                    // turning into an artifact creature retains previous subtypes
                    if (additionTo || (type.contains(MagicType.Creature) && type.contains(MagicType.Artifact))) {
                        flags.addAll(subType);
                    } else {
                        flags.clear();
                        flags.addAll(subType);
                    }
                }
            };
            game.doAction(new AddStaticAction(permanent, ST));
        }
        if (ability != null) {
            game.doAction(new GainAbilityAction(permanent, ability, duration));
        }
    }

    @Override
    public void undoAction(final MagicGame game) {}
}
