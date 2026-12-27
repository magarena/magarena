package magic.model;

import magic.model.choice.MagicPayManaCostResult;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetNone;

public class MagicPayedCost implements MagicCopyable {

    public static final MagicPayedCost NO_COST = new MagicPayedCost();
    public static final MagicPayedCost NOT_SPELL = new MagicPayedCost(false);

    private final boolean cast;
    private MagicTarget target;
    private int x;
    private int kicker;

    public MagicPayedCost() {
        this(true);
    }

    private MagicPayedCost(final boolean cast) {
        this.cast = cast;
        target = MagicTargetNone.getInstance();
        x = 0;
        kicker = 0;
    }

    public MagicPayedCost(final MagicPayedCost payedCost) {
        cast = payedCost.cast;
        target = payedCost.target;
        x = payedCost.x;
        kicker = payedCost.kicker;
    }

    public MagicPayedCost(final MagicCopyMap copyMap,final MagicPayedCost payedCost) {
        cast = payedCost.cast;
        target = copyMap.copy(payedCost.target);
        x = payedCost.x;
        kicker = payedCost.kicker;
    }

    @Override
    public MagicCopyable copy(final MagicCopyMap copyMap) {
        return new MagicPayedCost(copyMap, this);
    }

    /** False for a card that is put onto the battlefield. */
    public boolean isCast() {
        return cast;
    }

    private void setTarget(final MagicTarget aTarget) {
        target = aTarget;
    }

    public MagicTarget getTarget() {
        return target;
    }

    private void setX(final int newX) {
        if (newX != 0) {
            x = newX;
        }
    }

    public int getX() {
        return x;
    }

    void set(final Object choiceResult) {
        if (choiceResult instanceof MagicTarget chosenTarget) {
            setTarget(chosenTarget);
        } else if (choiceResult instanceof MagicPayManaCostResult payment) {
            setX(payment.getX());
        }
    }

    public void setKicker(final int aKicker) {
        kicker = aKicker;
    }

    public int getKicker() {
        return kicker;
    }

    public boolean isKicked() {
        return kicker > 0;
    }

    public long getStateId() {
        return MurmurHash3.hash(new long[] {
            MagicObjectImpl.getStateId(target),
            x,
            kicker,
            cast ? 1L : 0L
        });
    }
}
