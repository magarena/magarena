package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.AbstractMillAction;
import magic.model.action.MillLibraryAction;
import magic.model.action.MillLibraryUntilAction;
import magic.model.event.MagicEvent;
import magic.model.event.MagicPermanentActivation;
import magic.model.stack.MagicCardOnStack;
import magic.test.TestGameBuilder;

/** What counts the milled cards counts the ones that were milled, and not the ones that are now on top of the library. */
public class MilledCardsTest {

    private MagicGame game;
    private MagicPlayer player;
    private MagicPlayer opponent;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void makeGame() {
        game = TestGameBuilder.createDuel().nextGame();
        player = game.getPlayer(0);
        opponent = game.getPlayer(1);
        for (final MagicPlayer each : game.getPlayers()) {
            each.getLibrary().clear();
            TestGameBuilder.addToLibrary(each, "Forest", 10);
        }
    }

    private static MagicCardDefinition getCard(final String name) {
        final MagicCardDefinition definition = CardDefinitions.getCard(name);
        definition.loadAbilities();
        return definition;
    }

    private void run(final MagicEvent event, final Object... choiceResults) {
        game.update();
        game.addEvent(event);
        game.executeNextEvent(choiceResults);
    }

    private void checkMilled(final AbstractMillAction action, final int count) {
        assertTrue("before", action.getMilledCards().isEmpty());
        final List<MagicCard> top = opponent.getLibrary().getCardsFromTop(count);
        game.doAction(action);
        assertEquals("milled", top, action.getMilledCards());
        assertEquals("graveyard", count, opponent.getGraveyard().size());
        assertTrue(opponent.getGraveyard().containsAll(top));
    }

    @Test
    public void fixedAmount() {
        TestGameBuilder.addToLibrary(opponent, "Grizzly Bears", 2);
        checkMilled(new MillLibraryAction(opponent, 3), 3);
    }

    @Test
    public void untilType() {
        TestGameBuilder.addToLibrary(opponent, "Grizzly Bears");
        TestGameBuilder.addToLibrary(opponent, "Forest", 2);
        checkMilled(new MillLibraryUntilAction(opponent, MagicType.Creature, 1), 3);
    }

    @Test
    public void coercedConfession() {
        TestGameBuilder.addToLibrary(opponent, "Grizzly Bears", 3);
        TestGameBuilder.addToLibrary(opponent, "Forest");
        final MagicCard card = new MagicCard(getCard("Coerced Confession"), player, 100000);
        final MagicCardOnStack spell = new MagicCardOnStack(card, player, MagicPayedCost.NO_COST);
        final int inHand = player.getHandSize();
        run(spell.getEvent(), opponent);
        assertEquals("drawn", 3, player.getHandSize() - inHand);
    }

    @Test
    public void mindshrieker() {
        TestGameBuilder.addToLibrary(opponent, "Grizzly Bears");
        getCard("Mindshrieker");
        final MagicPermanent permanent = TestGameBuilder.createPermanent(player, "Mindshrieker");
        game.update();
        final int power = permanent.getPower();
        final MagicPermanentActivation activation =
            (MagicPermanentActivation)permanent.getCardDefinition().getActivations().iterator().next();
        run(activation.getPermanentEvent(permanent, MagicPayedCost.NO_COST), opponent);
        game.update();
        assertEquals("power", 2, permanent.getPower() - power);
    }

    @Test
    public void combustibleGearhulk() {
        TestGameBuilder.addToLibrary(player, "Grizzly Bears", 2);
        final MagicCardDefinition definition = getCard("Combustible Gearhulk");
        final MagicPermanent permanent = TestGameBuilder.createPermanent(player, "Combustible Gearhulk");
        // the choice for its trigger, which is no longer on the stack
        game.getEvents().clear();
        final int life = opponent.getLife();
        run(definition.getETBTriggers().iterator().next().executeTrigger(game, permanent, MagicPayedCost.NO_COST), opponent);
        // the opponent does not have the player draw
        game.executeNextEvent(new Object[]{"no"});
        assertEquals("damage", 4, life - opponent.getLife());
    }
}
