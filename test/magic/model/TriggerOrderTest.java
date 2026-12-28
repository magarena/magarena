package magic.model;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.model.event.MagicEvent;
import magic.model.trigger.AtUpkeepTrigger;
import magic.model.trigger.MagicPermanentTrigger;
import magic.model.trigger.MagicTriggerType;
import magic.test.TestGameBuilder;

public class TriggerOrderTest {

    private final List<String> happened = new ArrayList<>();
    private MagicGame game;
    private MagicPermanent bears;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void makeGame() {
        game = TestGameBuilder.createDuel().nextGame();
        bears = TestGameBuilder.createPermanent(game.getPlayer(0), "Grizzly Bears");
    }

    private MagicPermanentTrigger add(final String name, final int priority) {
        return game.addTrigger(bears, new AtUpkeepTrigger(priority) {
            @Override
            public MagicEvent executeTrigger(final MagicGame aGame, final MagicPermanent permanent, final MagicPlayer player) {
                happened.add(name);
                return MagicEvent.NONE;
            }
        });
    }

    private void check(final String... names) {
        game.update();
        game.executeTrigger(MagicTriggerType.AtUpkeep, game.getPlayer(0));
        assertEquals(Arrays.asList(names), happened);
    }

    @Test
    public void byPriority() {
        add("d", 4);
        add("b", 2);
        add("e", 5);
        add("a", 1);
        add("c", 3);
        check("a", "b", "c", "d", "e");
    }

    @Test
    public void asAddedIfSamePriority() {
        final MagicPermanentTrigger gone = add("gone", 1);
        for (final String name : new String[] {"a", "b", "c", "d", "e"}) {
            add(name, 1);
        }
        game.removeTrigger(gone);
        check("a", "b", "c", "d", "e");
    }
}
