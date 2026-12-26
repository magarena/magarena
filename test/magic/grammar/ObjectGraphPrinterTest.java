package magic.grammar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.model.MagicCardDefinition;

public class ObjectGraphPrinterTest {

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Test
    public void printsWhatTextIsMadeInto() {
        final String printed = print("Creature spells you cast with converted mana cost 6 or greater cost {2} less to cast.");
        for (final String part : new String[] {"MagicType.Creature", "captured 2: 6\n", "val$cost: cost {2}\n", "MagicLayer.CostReduction"}) {
            assertTrue(part + " is not in\n" + printed, printed.contains(part));
        }
    }

    @Test
    public void sameTextIsPrintedTheSame() {
        final String text = "Sacrifice a Saproling: Each creature you control that's a Fungus or a Saproling gets +1/+1 until end of turn.";
        assertEquals(print(text), print(text));
        assertNotEquals(print(text), print(text.replace("a Fungus or ", "")));
        assertNotEquals(print(text), print(text.replace("+1/+1", "+1/+2")));
        assertNotEquals(print(text), print(text.replace("Sacrifice a Saproling", "Sacrifice a Fungus")));
    }

    private static String print(final String ability) {
        final MagicCardDefinition card = new MagicCardDefinition();
        card.setName("Card");
        card.setDistinctName("Card");
        card.setAbilityProperty(ability);
        card.loadAbilities();
        // the text itself is also printed
        return ObjectGraphPrinter.print(card).replace(ability, "");
    }
}
