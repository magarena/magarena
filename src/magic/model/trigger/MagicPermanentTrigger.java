package magic.model.trigger;

import magic.model.MagicCopyMap;
import magic.model.MagicPermanent;

public class MagicPermanentTrigger implements Comparable<MagicPermanentTrigger> {

    private final long id;
    private final MagicPermanent permanent;
    private final MagicTrigger<?> trigger;
    private final boolean isUntilEOT;
    /**
     * The only one that it is about, or NONE. Not kept by the trigger, as all copies of the game share it.
     * Only for CantBlock, see MagicPermanent.canBlock.
     */
    private final MagicPermanent chosen;

    public MagicPermanentTrigger(
        final long aId,
        final MagicPermanent aPermanent,
        final MagicTrigger<?> aTrigger,
        final boolean aIsUntilEOT,
        final MagicPermanent aChosen
    ) {
        id = aId;
        permanent = aPermanent;
        trigger = aTrigger;
        isUntilEOT = aIsUntilEOT;
        chosen = aChosen;
    }

    public MagicPermanentTrigger(final long aId,final MagicPermanent aPermanent,final MagicTrigger<?> aTrigger, final boolean aIsUntilEOT) {
        this(aId, aPermanent, aTrigger, aIsUntilEOT, MagicPermanent.NONE);
    }

    public MagicPermanentTrigger(final long aId,final MagicPermanent aPermanent,final MagicTrigger<?> aTrigger) {
        this(aId, aPermanent, aTrigger, false);
    }

    public MagicPermanentTrigger(final MagicCopyMap copyMap,final MagicPermanentTrigger source) {
        this(source.id, copyMap.copy(source.permanent), source.trigger, source.isUntilEOT, copyMap.copy(source.chosen));
    }

    public long getId() {
        return id;
    }

    public boolean isUntilEOT() {
        return isUntilEOT;
    }

    public MagicPermanent getPermanent() {
        return permanent;
    }

    public MagicPermanent getChosen() {
        return chosen;
    }

    public MagicTrigger<?> getTrigger() {
        return trigger;
    }

    @Override
    public int compareTo(final MagicPermanentTrigger permanentTrigger) {
        //sort by priority, break ties by id
        final int priorityDiff = trigger.getPriority() - permanentTrigger.trigger.getPriority();
        return (priorityDiff != 0) ?
            priorityDiff :
            Long.signum(id-permanentTrigger.id);
    }
}
