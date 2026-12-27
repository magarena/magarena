package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;

import org.junit.Test;

public class MagicImmutableListTest {

    private final MagicImmutableList<String> ab = MagicImmutableList.<String>empty().with("a").with("b");

    @Test
    public void addingReturnsAnother() {
        assertEquals(Arrays.asList("a", "b", "c"), ab.with("c").toList());
        assertEquals(Arrays.asList("c", "a", "b"), ab.withFirst("c").toList());
        assertEquals(Arrays.asList("a", "b", "a", "b"), ab.withAll(ab).toList());
        assertEquals(Arrays.asList("a", "b"), ab.toList());
        assertTrue(MagicImmutableList.empty().isEmpty());
    }

    @Test
    public void nothingToAddIsNotCopied() {
        assertSame(ab, ab.withAll(MagicImmutableList.empty()));
        assertSame(ab, MagicImmutableList.<String>empty().withAll(ab));
    }

    @Test
    public void copyIsSeparate() {
        final List<String> copy = ab.toList();
        copy.set(0, "z");
        copy.add("c");
        assertEquals(Arrays.asList("a", "b"), ab.toList());
    }

    @Test(expected = UnsupportedOperationException.class)
    public void iteratorCanNotRemove() {
        final Iterator<String> iterator = ab.iterator();
        iterator.next();
        iterator.remove();
    }

    /** The state ids use it. */
    @Test
    public void sameHashAsList() {
        assertEquals(ab.toList().hashCode(), ab.hashCode());
        assertEquals(ab, MagicImmutableList.<String>empty().with("b").withFirst("a"));
    }

    /** It would have the methods to modify it. */
    @Test
    public void isNotACollection() {
        assertFalse(Collection.class.isAssignableFrom(MagicImmutableList.class));
    }
}
