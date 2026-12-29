package magic.model.trigger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import magic.exception.GameException;
import magic.model.MagicCopyMap;
import magic.model.MagicPermanent;
import magic.model.MurmurHash3;

public class MagicPermanentTriggerMap {

    // in the order in which they happen, sets are created on demand as this map is rebuilt on every game update
    private final Map<MagicTriggerType,TreeSet<MagicPermanentTrigger>> effects =
            new EnumMap<>(MagicTriggerType.class);

    public MagicPermanentTriggerMap() {}

    public MagicPermanentTriggerMap(final MagicPermanentTriggerMap other) {
        if (other.effects.isEmpty()) {
            return;
        }
        for (final Map.Entry<MagicTriggerType, TreeSet<MagicPermanentTrigger>> type : other.effects.entrySet()) {
            for (final MagicPermanentTrigger mptrigger : type.getValue()) {
                add(mptrigger);
            }
        }
    }

    public MagicPermanentTriggerMap(final MagicCopyMap copyMap, final MagicPermanentTriggerMap other) {
        for (final Map.Entry<MagicTriggerType, TreeSet<MagicPermanentTrigger>> type : other.effects.entrySet()) {
            for (final MagicPermanentTrigger mptrigger : type.getValue()) {
                add(new MagicPermanentTrigger(copyMap, mptrigger));
            }
        }
    }

    public Collection<MagicPermanentTrigger> get(final MagicTriggerType type) {
        final Collection<MagicPermanentTrigger> triggers = effects.get(type);
        return triggers == null ? Collections.emptyList() : triggers;
    }

    public void add(final MagicPermanentTrigger mptrigger) {
        effects.computeIfAbsent(mptrigger.getTrigger().getType(), k -> new TreeSet<>()).add(mptrigger);
    }

    public List<MagicPermanentTrigger> removeTurn() {
        final List<MagicPermanentTrigger> removedTriggers = new ArrayList<>();
        for (final Map.Entry<MagicTriggerType, TreeSet<MagicPermanentTrigger>> type : effects.entrySet()) {
            final Collection<MagicPermanentTrigger> triggers = type.getValue();
            for (final Iterator<MagicPermanentTrigger> iterator = triggers.iterator();iterator.hasNext();) {
                final MagicPermanentTrigger permanentTrigger = iterator.next();
                if (permanentTrigger.isUntilEOT()) {
                    iterator.remove();
                    removedTriggers.add(permanentTrigger);
                }
            }
        }
        return removedTriggers;
    }

    /** Also those of others that are only about this permanent. */
    public Collection<MagicPermanentTrigger> remove(final MagicPermanent permanent) {
        final Collection<MagicPermanentTrigger> removedTriggers = new ArrayList<>();
        for (final Map.Entry<MagicTriggerType, TreeSet<MagicPermanentTrigger>> type : effects.entrySet()) {
            final Collection<MagicPermanentTrigger> triggers = type.getValue();
            for (final Iterator<MagicPermanentTrigger> iterator = triggers.iterator();iterator.hasNext();) {
                final MagicPermanentTrigger permanentTrigger = iterator.next();
                if (permanentTrigger.getPermanent() == permanent || permanentTrigger.getChosen() == permanent) {
                    iterator.remove();
                    removedTriggers.add(permanentTrigger);
                }
            }
        }
        return removedTriggers;
    }

    public MagicPermanentTrigger remove(final MagicPermanent permanent, final MagicTrigger<?> trigger) {
        for (final Map.Entry<MagicTriggerType, TreeSet<MagicPermanentTrigger>> type : effects.entrySet()) {
            final Collection<MagicPermanentTrigger> triggers = type.getValue();
            for (final Iterator<MagicPermanentTrigger> iterator = triggers.iterator();iterator.hasNext();) {
                final MagicPermanentTrigger permanentTrigger = iterator.next();
                if (permanentTrigger.getPermanent() == permanent &&
                    permanentTrigger.getTrigger() == trigger) {
                    iterator.remove();
                    return permanentTrigger;
                }
            }
        }
        throw new GameException("Could not remove " + permanent + "'s trigger " + trigger, permanent.getGame());
    }

    public void remove(final MagicPermanentTrigger mptrigger) {
        get(mptrigger.getTrigger().getType()).remove(mptrigger);
    }

    public long getStateId() {
        int size = 0;
        for (final Collection<MagicPermanentTrigger> triggers : effects.values()) {
            size += 3 * triggers.size();
        }
        final long[] keys = new long[size];
        int idx = 0;
        for (final Map.Entry<MagicTriggerType, TreeSet<MagicPermanentTrigger>> type : effects.entrySet()) {
            for (final MagicPermanentTrigger mptrigger : type.getValue()) {
                keys[idx] = mptrigger.getPermanent().getStateId(); idx++;
                keys[idx] = mptrigger.getTrigger().hashCode(); idx++;
                keys[idx] = mptrigger.getChosen().getStateId(); idx++;
            }
        }
        return MurmurHash3.hash(keys);
    }
}
