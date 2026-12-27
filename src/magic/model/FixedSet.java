package magic.model;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * A set of enum constants that never changes, so that a card and all its permanents, in all games and threads, can
 * share it. Like FixedList it has no methods to modify it, what would do so returns another set.
 */
public final class FixedSet<E extends Enum<E>> implements Iterable<E> {

    private static final ClassValue<FixedSet<?>> EMPTY = new ClassValue<FixedSet<?>>() {
        @Override
        @SuppressWarnings({"unchecked", "rawtypes"})
        protected FixedSet<?> computeValue(final Class<?> type) {
            final Enum[] constants = (Enum[])type.getEnumConstants();
            return new FixedSet(constants, new long[(constants.length + 63) / 64]);
        }
    };

    // all constants of the enum, the same array for all sets of it
    private final E[] universe;

    // has a bit for each constant, must not be modified or be visible outside of this class
    private final long[] words;

    private FixedSet(final E[] aUniverse, final long[] aWords) {
        universe = aUniverse;
        words = aWords;
    }

    @SuppressWarnings("unchecked")
    public static <E extends Enum<E>> FixedSet<E> noneOf(final Class<E> type) {
        return (FixedSet<E>)EMPTY.get(type);
    }

    public boolean contains(final E element) {
        if (element == null) {
            return false;
        }
        final int idx = element.ordinal();
        return (words[idx >> 6] & (1L << idx)) != 0;
    }

    public boolean containsAll(final FixedSet<E> other) {
        for (int i = 0; i < words.length; i++) {
            if ((other.words[i] & ~words[i]) != 0) {
                return false;
            }
        }
        return true;
    }

    public boolean isDisjoint(final FixedSet<E> other) {
        for (int i = 0; i < words.length; i++) {
            if ((other.words[i] & words[i]) != 0) {
                return false;
            }
        }
        return true;
    }

    public FixedSet<E> with(final E element) {
        if (contains(element)) {
            return this;
        }
        final long[] result = words.clone();
        final int idx = element.ordinal();
        result[idx >> 6] |= 1L << idx;
        return new FixedSet<>(universe, result);
    }

    public FixedSet<E> without(final E element) {
        if (!contains(element)) {
            return this;
        }
        final long[] result = words.clone();
        final int idx = element.ordinal();
        result[idx >> 6] &= ~(1L << idx);
        return new FixedSet<>(universe, result);
    }

    public FixedSet<E> withAll(final Collection<E> elements) {
        if (elements.isEmpty()) {
            return this;
        }
        final long[] result = words.clone();
        for (final E element : elements) {
            final int idx = element.ordinal();
            result[idx >> 6] |= 1L << idx;
        }
        return new FixedSet<>(universe, result);
    }

    public FixedSet<E> withoutAll(final Collection<E> elements) {
        if (elements.isEmpty()) {
            return this;
        }
        final long[] result = words.clone();
        for (final E element : elements) {
            final int idx = element.ordinal();
            result[idx >> 6] &= ~(1L << idx);
        }
        return new FixedSet<>(universe, result);
    }

    public boolean isEmpty() {
        for (final long word : words) {
            if (word != 0) {
                return false;
            }
        }
        return true;
    }

    public int size() {
        int size = 0;
        for (final long word : words) {
            size += Long.bitCount(word);
        }
        return size;
    }

    /** @return a copy, changing it does not change this */
    public EnumSet<E> toSet() {
        final EnumSet<E> result = EnumSet.noneOf(universe[0].getDeclaringClass());
        for (final E element : this) {
            result.add(element);
        }
        return result;
    }

    /** In the order of the constants. */
    @Override
    public Iterator<E> iterator() {
        return new Iterator<E>() {
            private int idx = 0;
            private long rest = words[0];

            @Override
            public boolean hasNext() {
                while (rest == 0 && idx < words.length - 1) {
                    idx++;
                    rest = words[idx];
                }
                return rest != 0;
            }

            @Override
            public E next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                final int bit = Long.numberOfTrailingZeros(rest);
                rest &= rest - 1;
                return universe[(idx << 6) + bit];
            }
        };
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof FixedSet<?> set && universe == set.universe && Arrays.equals(words, set.words);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(words);
    }

    /** the same as that of a java.util.Set with these elements */
    @Override
    public String toString() {
        return toSet().toString();
    }
}
