package magic.model;

import java.util.TreeSet;

@SuppressWarnings("serial")
public class MagicPermanentSet extends TreeSet<MagicPermanent> {

    MagicPermanentSet() {}

    MagicPermanentSet(final MagicCopyMap copyMap,final MagicPermanentSet source) {
        for (final MagicPermanent permanent : source) {
            add(copyMap.copy(permanent));
        }
    }

    MagicPermanent getPermanent(final long id) {
        for (final MagicPermanent permanent : this) {
            if (permanent.getId() == id) {
                return permanent;
            }
        }
        return MagicPermanent.NONE;
    }

    /** From 1, or 0 if it is not one of these. */
    int getPlace(final MagicPermanent permanent) {
        int place = 0;
        for (final MagicPermanent each : this) {
            place++;
            if (each == permanent) {
                return place;
            }
        }
        return 0;
    }

    /** What is at each place. */
    long getStateId() {
        final long[] keys = new long[size()];
        int idx = 0;
        for (final MagicPermanent permanent : this) {
            keys[idx] = permanent.getContentId();
            idx++;
        }
        return MurmurHash3.hash(keys);
    }
}
