package magic.model;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.model.event.MagicEvent;
import magic.model.target.MagicEquipTargetPicker;
import magic.test.TestGameBuilder;

/** The AI looks at what an equipment gives to choose what to equip. */
public class EquipTargetPickerTest {

    private MagicGame game;
    private MagicPlayer player;

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void newGame() {
        game = TestGameBuilder.createDuel().nextGame();
        player = game.getPlayer(0);
    }

    /** Both have the same power and toughness, only one already has the ability. */
    private void prefersWithout(final String equipment, final String with, final String without) {
        final MagicPermanent source = TestGameBuilder.createPermanent(player, equipment);
        final MagicPermanent has = TestGameBuilder.createPermanent(player, with);
        final MagicPermanent hasNot = TestGameBuilder.createPermanent(player, without);
        game.update();
        assertEquals(has.getPowerToughness().toString(), hasNot.getPowerToughness().toString());
        assertEquals(
            Collections.singletonList(hasNot),
            new ArrayList<>(new MagicEquipTargetPicker(source).pickTargets(game, MagicEvent.NONE, Arrays.asList(has, hasNot)))
        );
    }

    @Test
    public void flying() {
        prefersWithout("Neurok Hoversail", "Wind Drake", "Gray Ogre");
    }
}
