package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.test.TestGameBuilder;

/** Its power and toughness are only for what its other effect has made a creature, see MagicStatic.isRecorded. */
public class MarchOfTheMachinesTest {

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

    private void check(final int marches) {
        final MagicPermanent artifact = TestGameBuilder.createPermanent(player, "Icy Manipulator");
        final MagicPermanent opponents = TestGameBuilder.createPermanent(game.getPlayer(1), "Bonesplitter");
        final MagicPermanent artifactCreature = TestGameBuilder.createPermanent(player, "Ornithopter");
        final MagicPermanent creature = TestGameBuilder.createPermanent(player, "Air Elemental");
        final MagicPermanent land = TestGameBuilder.createPermanent(player, "Forest");
        game.update();
        assertFalse(artifact.isCreature());
        for (int i = 0; i < marches; i++) {
            TestGameBuilder.createPermanent(player, "March of the Machines");
        }
        // the same each time
        for (int i = 0; i < 3; i++) {
            game.update();
            assertTrue(artifact.isCreature());
            assertEquals("4/4", artifact.getPowerToughness().toString());
            assertTrue(opponents.isCreature());
            assertEquals("1/1", opponents.getPowerToughness().toString());
            assertEquals("0/2", artifactCreature.getPowerToughness().toString());
            assertEquals("4/4", creature.getPowerToughness().toString());
            assertFalse(land.isCreature());
        }
    }

    @Test
    public void onlyNoncreatureArtifacts() {
        check(1);
    }

    @Test
    public void severalOfThem() {
        check(2);
    }
}
