package magic.model.choice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPermanentState;
import magic.model.MagicPlayer;
import magic.model.event.MagicEvent;
import magic.model.event.MagicPriorityEvent;
import magic.model.event.MagicSourceActivation;
import magic.model.phase.MagicMainPhase;
import magic.test.TestGameBuilder;

/** The phase ends once both players pass in succession, without doing anything in between, even if it does not use the stack. */
public class PassInSuccessionTest {

    private MagicGame game;
    private MagicPlayer active;
    private MagicPlayer other;

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void newGame() {
        game = TestGameBuilder.createDuel().nextGame();
        game.setPhase(MagicMainPhase.getFirstInstance());
        active = game.getTurnPlayer();
        other = active.getOpponent();
    }

    private MagicPermanent putFaceDown(final MagicPlayer player) {
        TestGameBuilder.createPermanent(player, "Forest");
        final MagicPermanent permanent = TestGameBuilder.createPermanent(player, "Branchsnap Lorian");
        permanent.setState(MagicPermanentState.FaceDown);
        game.update();
        return permanent;
    }

    /** Goes on until a player gets priority. */
    private void checkPriority(final MagicPlayer player) {
        while (!game.hasNextEvent() || !(game.getNextEvent() instanceof MagicPriorityEvent)) {
            if (game.hasNextEvent()) {
                final MagicEvent event = game.getNextEvent();
                game.executeNextEvent(event.hasChoice() ? event.getArtificialChoiceResults(game).get(0) : MagicEvent.NO_CHOICE_RESULTS);
            } else {
                game.executePhase();
            }
        }
        assertEquals(player, game.getNextEvent().getPlayer());
        assertTrue("phase has ended", game.getPhase() == MagicMainPhase.getFirstInstance());
    }

    private void pass() {
        game.executeNextEvent(new Object[]{MagicPlayChoiceResult.PASS});
    }

    private void turnFaceUp(final MagicPermanent permanent) {
        game.executeNextEvent(new Object[]{new MagicPlayChoiceResult(
            MagicSourceActivation.create(permanent, permanent.getRealCardDefinition().getMorphActivations().iterator().next())
        )});
    }

    private void checkPhaseEnds() {
        game.executePhase();
        assertFalse("phase has not ended", game.getPhase() == MagicMainPhase.getFirstInstance());
    }

    @Test
    public void bothPass() {
        checkPriority(active);
        pass();
        checkPriority(other);
        pass();
        checkPhaseEnds();
    }

    @Test
    public void turnedFaceUpAfterPass() {
        final MagicPermanent permanent = putFaceDown(other);
        checkPriority(active);
        pass();
        checkPriority(other);
        turnFaceUp(permanent);
        checkPriority(other);
        assertFalse(permanent.isFaceDown());
        pass();
        checkPriority(active);
        pass();
        checkPhaseEnds();
    }

    @Test
    public void turnedFaceUpAfterPassOfOther() {
        final MagicPermanent first = putFaceDown(other);
        final MagicPermanent second = putFaceDown(active);
        checkPriority(active);
        pass();
        checkPriority(other);
        turnFaceUp(first);
        checkPriority(other);
        pass();
        checkPriority(active);
        turnFaceUp(second);
        checkPriority(active);
        pass();
        checkPriority(other);
        pass();
        checkPhaseEnds();
    }
}
