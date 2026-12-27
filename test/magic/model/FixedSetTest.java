package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

import org.junit.Test;

public class FixedSetTest {

    private static final FixedSet<MagicSubType> NONE = FixedSet.noneOf(MagicSubType.class);

    /** Does the same as an EnumSet, which would be modified. */
    @Test
    public void sameAsEnumSet() {
        final Random random = new Random(1);
        final MagicSubType[] all = MagicSubType.values();
        FixedSet<MagicSubType> set = NONE;
        final EnumSet<MagicSubType> expected = EnumSet.noneOf(MagicSubType.class);
        for (int i = 0; i < 5000; i++) {
            final MagicSubType one = all[random.nextInt(all.length)];
            final Collection<MagicSubType> some = EnumSet.of(one, all[random.nextInt(all.length)], all[all.length - 1]);
            final FixedSet<MagicSubType> before = set;
            final EnumSet<MagicSubType> copy = expected.clone();
            switch (random.nextInt(4)) {
                case 0: set = set.with(one); expected.add(one); break;
                case 1: set = set.without(one); expected.remove(one); break;
                case 2: set = set.withAll(some); expected.addAll(some); break;
                default: set = set.withoutAll(some); expected.removeAll(some); break;
            }
            assertEquals("the earlier one has changed", copy, before.toSet());
            assertEquals(expected, set.toSet());
            assertEquals(expected.size(), set.size());
            assertEquals(expected.isEmpty(), set.isEmpty());
            assertEquals(expected.contains(one), set.contains(one));
            assertEquals(expected.toString(), set.toString());
            assertEquals(set, NONE.withAll(expected));
            assertEquals(set.hashCode(), NONE.withAll(expected).hashCode());
            final List<MagicSubType> order = new ArrayList<>();
            set.forEach(order::add);
            assertEquals(new ArrayList<>(expected), order);
        }
    }

    @Test
    public void compareWithOther() {
        final FixedSet<MagicSubType> elf = NONE.with(MagicSubType.Elf);
        final FixedSet<MagicSubType> both = elf.with(MagicSubType.Zubera);
        assertTrue(both.containsAll(elf));
        assertFalse(elf.containsAll(both));
        assertFalse(both.isDisjoint(elf));
        assertTrue(elf.isDisjoint(NONE.with(MagicSubType.Zubera)));
        assertFalse(elf.contains(null));
        assertFalse(NONE.equals(FixedSet.noneOf(MagicAbility.class)));
    }

    @Test
    public void sameIfNothingChanges() {
        final FixedSet<MagicSubType> elf = NONE.with(MagicSubType.Elf);
        assertSame(elf, elf.with(MagicSubType.Elf));
        assertSame(elf, elf.without(MagicSubType.Forest));
        assertSame(elf, elf.withAll(Collections.emptySet()));
    }

    /** It would have the methods to modify it. */
    @Test
    public void isNotACollection() {
        assertFalse(Collection.class.isAssignableFrom(FixedSet.class));
    }
}
