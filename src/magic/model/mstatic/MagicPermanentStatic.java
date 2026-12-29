package magic.model.mstatic;


import magic.model.MagicCopyMap;
import magic.model.MagicCounterType;
import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPowerToughness;
import magic.model.MagicSubType;
import magic.model.event.MagicTapManaActivation;
import magic.model.target.MagicTargetFilterFactory;

public class MagicPermanentStatic implements Comparable<MagicPermanentStatic> {
    public static final MagicPermanentStatic CountersEffect = new MagicPermanentStatic(
        0,
        MagicPermanent.NONE,
        new MagicStatic(MagicLayer.CountersPT, MagicTargetFilterFactory.CREATURE) {
            @Override
            public void modPowerToughness(final MagicPermanent source, final MagicPermanent permanent, final MagicPowerToughness pt) {
                final int amtP = permanent.getCounters(MagicCounterType.PlusOnePlusZero)
                                + permanent.getCounters(MagicCounterType.PlusOne)
                                + permanent.getCounters(MagicCounterType.PlusOnePlusTwo)
                                + (2 * permanent.getCounters(MagicCounterType.PlusTwoPlusZero))
                                + (2 * permanent.getCounters(MagicCounterType.PlusTwo))
                                - permanent.getCounters(MagicCounterType.MinusOneMinusZero)
                                - permanent.getCounters(MagicCounterType.MinusOne)
                                - (2 * permanent.getCounters(MagicCounterType.MinusTwoMinusOne))
                                - (2 * permanent.getCounters(MagicCounterType.MinusTwo));
                final int amtT = permanent.getCounters(MagicCounterType.PlusZeroPlusOne)
                                + (2 * permanent.getCounters(MagicCounterType.PlusZeroPlusTwo))
                                + permanent.getCounters(MagicCounterType.PlusOne)
                                + (2 * permanent.getCounters(MagicCounterType.PlusOnePlusTwo))
                                + (2 * permanent.getCounters(MagicCounterType.PlusTwo))
                                - permanent.getCounters(MagicCounterType.MinusZeroMinusOne)
                                - (2 * permanent.getCounters(MagicCounterType.MinusZeroMinusTwo))
                                - permanent.getCounters(MagicCounterType.MinusOne)
                                - permanent.getCounters(MagicCounterType.MinusTwoMinusOne)
                                - (2 * permanent.getCounters(MagicCounterType.MinusTwo));
                pt.add(amtP,amtT);
            }
        }
    );

    public static final MagicPermanentStatic BasicLandEffect = new MagicPermanentStatic(
        0,
        MagicPermanent.NONE,
        new MagicStatic(MagicLayer.Ability, MagicTargetFilterFactory.LAND) {
            @Override
            public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent) {
                if (permanent.hasSubType(MagicSubType.Plains)) {
                    permanent.addAbility(MagicTapManaActivation.White);
                }
                if (permanent.hasSubType(MagicSubType.Island)) {
                    permanent.addAbility(MagicTapManaActivation.Blue);
                }
                if (permanent.hasSubType(MagicSubType.Swamp)) {
                    permanent.addAbility(MagicTapManaActivation.Black);
                }
                if (permanent.hasSubType(MagicSubType.Mountain)) {
                    permanent.addAbility(MagicTapManaActivation.Red);
                }
                if (permanent.hasSubType(MagicSubType.Forest)) {
                    permanent.addAbility(MagicTapManaActivation.Green);
                }
            }
        }
    );

    private final long id;
    private final MagicPermanent permanent;
    private final MagicStatic mstatic;
    /** The only one that it is for, or NONE if the static has what it is for. Not kept by the static, as all copies of the game share it. */
    private final MagicPermanent chosen;

    public MagicPermanentStatic(final long id,final MagicPermanent permanent,final MagicStatic mstatic,final MagicPermanent chosen) {
        this.id=id;
        this.permanent=permanent;
        this.mstatic=mstatic;
        this.chosen=chosen;
    }

    public MagicPermanentStatic(final long id,final MagicPermanent permanent,final MagicStatic mstatic) {
        this(id, permanent, mstatic, MagicPermanent.NONE);
    }

    public MagicPermanentStatic(final MagicCopyMap copyMap,final MagicPermanentStatic source) {
        this(source.id, copyMap.copy(source.permanent), source.mstatic, copyMap.copy(source.chosen));
    }

    public long getId() {
        return id;
    }

    public MagicPermanent getPermanent() {
        return permanent;
    }

    public MagicStatic getStatic() {
        return mstatic;
    }

    public MagicPermanent getChosen() {
        return chosen;
    }

    public boolean accept(final MagicGame game, final MagicPermanent target) {
        return chosen == MagicPermanent.NONE ?
            mstatic.accept(game, permanent, target) :
            target == chosen && mstatic.condition(game, permanent, target);
    }

    /** Whether it has no use once this permanent has left. */
    boolean endsWith(final MagicPermanent left) {
        return permanent == left || chosen == left && mstatic.endsWithChosen();
    }

    public MagicLayer getLayer() {
        return mstatic.getLayer();
    }

    @Override
    public int compareTo(final MagicPermanentStatic permanentStatic) {
        //sort by layer, break ties by id
        final int layerDiff = mstatic.getLayer().compareTo(permanentStatic.mstatic.getLayer());
        return (layerDiff != 0) ?
            layerDiff :
            Long.signum(id-permanentStatic.id);
    }
}
