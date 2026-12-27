package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

public class MagicManaCostTest {
    @Test
    public void testCostModification() {
        MagicManaCost rg = MagicManaCost.create("{R}{G}");
        MagicManaCost wwbb1 = MagicManaCost.create("{1}{W}{W}{B}{B}");
        MagicManaCost rx = MagicManaCost.create("{X}{R}");
        MagicManaCost uxx = MagicManaCost.create("{X}{X}{U}");
        assertEquals("{2}{R}{G}", rg.increasedBy(MagicManaCost.create("{2}")).toString());
        assertEquals("{R}{R}{G}{G}", rg.increasedBy(MagicManaCost.create("{R}{G}")).toString());
        assertEquals("{R}{G}", rg.reducedBy(MagicManaCost.create("{2}")).toString());
        assertEquals("{0}", rg.reducedBy(MagicManaCost.create("{R}{G}")).toString());
        assertEquals("{W}{W}{B}{B}", wwbb1.reducedBy(MagicManaCost.create("{2}")).toString());
        assertEquals("{1}{W}{W}{B}{B}", wwbb1.reducedBy(MagicManaCost.create("{R}{G}")).toString());
        assertEquals("{1}{W}{B}{B}", wwbb1.reducedBy(MagicManaCost.create("{W}{U}")).toString());
        assertEquals("{W}{B}{B}", wwbb1.reducedBy(MagicManaCost.create("{W}{U}{3}")).toString());

        assertEquals("{X}{2}{R}", rx.increasedBy(MagicManaCost.create("{2}")).toString());
        assertEquals("{X}{X}{2}{U}", uxx.increasedBy(MagicManaCost.create("{2}")).toString());

        // Following two are not 100% correct, but as close to the wanted result as possible
        // (as the X should be replaced by something like "X-2", or rather the discount should be fully resolved at cast time)
        // Note that -2 is stored internally in the amount, but not used for discount when casting.
        assertEquals("{X}{R}", rx.reducedBy(MagicManaCost.create("{2}")).toString());
        assertEquals("{X}{X}{U}", uxx.reducedBy(MagicManaCost.create("{2}")).toString());

        assertEquals("{X}{R}", rx.increasedBy(MagicManaCost.create("{2}")).reducedBy(
            MagicManaCost.create("{2}")).toString());
    }

    @Test
    public void testSplitCostModification() {
        MagicManaCost rw3 = MagicManaCost.create("{R/W}{R/W}{R/W}");
        assertEquals("{R/W}{R/W}", rw3.reducedBy(MagicManaCost.create("{R}{G}")).toString());
        assertEquals("{R/W}", rw3.reducedBy(MagicManaCost.create("{R}{G}{R/W}")).toString());
        MagicManaCost rw2gw = MagicManaCost.create("{R/W}{R/W}{G/W}");

        assertEquals("{0}", rw2gw.reducedBy(MagicManaCost.create("{R}{G}{R/W}")).toString());
        assertEquals("{0}", rw2gw.reducedBy(MagicManaCost.create("{R}{G}{W}")).toString());

        MagicManaCost hybrid = MagicManaCost.create("{2/R}{2/G}{2/W}");
        assertEquals("{2/W}", hybrid.reducedBy(MagicManaCost.create("{R}{G}{U}")).toString());

        MagicManaCost phyR = MagicManaCost.create("{R}{R/P}{G/P}{W/P}");
        assertEquals("{W/P}", phyR.reducedBy(MagicManaCost.create("{R}{R}{G}{U}")).toString());

        MagicManaCost phy = MagicManaCost.create("{R/P}{G/P}{W/P}");
        assertEquals("{W/P}", phy.reducedBy(MagicManaCost.create("{R}{G}{U}")).toString());
    }

    @Test
    public void testTimes() {
        assertEquals("{6}", MagicManaCost.create("{2}").times(3).getText());
        assertEquals("{3}", MagicManaCost.create("{X}").times(3).getText());
        assertEquals("{0}", MagicManaCost.create("{1}").times(0).getText());
        MagicManaCost.create("{2}").checkCountable();
        MagicManaCost.create("{X}").checkCountable();
    }

    @Test(expected = RuntimeException.class)
    public void testColoredManaIsNotCountable() {
        MagicManaCost.create("{R}").checkCountable();
    }

    /** It is part of the state id of an event that pays it. */
    @Test
    public void testHashCodeIsTheSameEachTimeItIsReduced() {
        final MagicManaCost two = MagicManaCost.create("{2}");
        for (final String text : new String[]{"{8}", "{2}{G}{G}", "{1}{W}", "{X}{R}", "{X}{X}{U}"}) {
            final MagicManaCost cost = MagicManaCost.create(text);
            assertEquals(text, cost.reducedBy(two).hashCode(), cost.reducedBy(two).hashCode());
            assertEquals(text, cost.reduce(2).hashCode(), cost.reduce(2).hashCode());
            assertEquals(text, cost.increase(2).hashCode(), cost.increase(2).hashCode());
        }
        assertEquals(MagicManaCost.create("{6}").hashCode(), MagicManaCost.create("{8}").reducedBy(two).hashCode());
        assertNotEquals(MagicManaCost.create("{X}{R}").hashCode(), MagicManaCost.create("{X}{X}{R}").hashCode());
        assertNotEquals(MagicManaCost.create("{X}{R}").hashCode(), MagicManaCost.create("{X}{R}").reducedBy(two).hashCode());
    }
}
