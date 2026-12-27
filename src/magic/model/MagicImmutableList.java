package magic.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * A list that never changes, so that a card and all its permanents, in all games and threads, can share it.
 *
 * It is not a java.util.Collection on purpose: that has methods to modify it which could only fail when they are
 * called. Here there are none, what would add to the list returns another list.
 */
public final class MagicImmutableList<E> implements Iterable<E> {

    private static final MagicImmutableList<?> EMPTY = new MagicImmutableList<>(new Object[0]);

    // must not be modified or be visible outside of this class
    private final Object[] elements;

    private MagicImmutableList(final Object[] aElements) {
        elements = aElements;
    }

    @SuppressWarnings("unchecked")
    public static <E> MagicImmutableList<E> empty() {
        return (MagicImmutableList<E>)EMPTY;
    }

    /** @return a list of the elements of this and then the element */
    public MagicImmutableList<E> with(final E element) {
        final Object[] result = Arrays.copyOf(elements, elements.length + 1);
        result[elements.length] = element;
        return new MagicImmutableList<>(result);
    }

    /** @return a list of the element and then the elements of this */
    public MagicImmutableList<E> withFirst(final E element) {
        final Object[] result = new Object[elements.length + 1];
        result[0] = element;
        System.arraycopy(elements, 0, result, 1, elements.length);
        return new MagicImmutableList<>(result);
    }

    /** @return a list of the elements of this and then those of the other */
    public MagicImmutableList<E> withAll(final MagicImmutableList<E> other) {
        if (other.isEmpty()) {
            return this;
        }
        if (isEmpty()) {
            return other;
        }
        final Object[] result = Arrays.copyOf(elements, elements.length + other.elements.length);
        System.arraycopy(other.elements, 0, result, elements.length, other.elements.length);
        return new MagicImmutableList<>(result);
    }

    public int size() {
        return elements.length;
    }

    public boolean isEmpty() {
        return elements.length == 0;
    }

    /** @return a copy, changing it does not change this */
    @SuppressWarnings("unchecked")
    public List<E> toList() {
        return new ArrayList<>((List<E>)Arrays.asList(elements));
    }

    @Override
    public Iterator<E> iterator() {
        return new Iterator<E>() {
            private int next = 0;

            @Override
            public boolean hasNext() {
                return next < elements.length;
            }

            @Override
            @SuppressWarnings("unchecked")
            public E next() {
                if (next >= elements.length) {
                    throw new NoSuchElementException();
                }
                return (E)elements[next++];
            }
        };
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof MagicImmutableList<?> list && Arrays.equals(elements, list.elements);
    }

    /** the same as that of a java.util.List with these elements */
    @Override
    public int hashCode() {
        return Arrays.hashCode(elements);
    }

    @Override
    public String toString() {
        return Arrays.toString(elements);
    }
}
