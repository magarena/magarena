package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.DestroyAction;
import magic.model.action.StackResolveAction;
import magic.model.event.MagicActivation;
import magic.model.event.MagicEvent;
import magic.model.event.MagicSourceActivation;
import magic.model.phase.MagicMainPhase;
import magic.test.TestGameBuilder;

/** Plays cards whose script did something else than their text. */
public class CardScriptsTest {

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
        game.setTurnPlayer(player);
        game.setPhase(MagicMainPhase.getFirstInstance());
    }

    private void executeEvents() {
        while (game.hasNextEvent()) {
            final MagicEvent event = game.getNextEvent();
            game.executeNextEvent(event.hasChoice() ? event.getArtificialChoiceResults(game).get(0) : MagicEvent.NO_CHOICE_RESULTS);
        }
        game.update();
        game.checkStatePutTriggers();
        if (game.hasNextEvent()) {
            executeEvents();
        }
    }

    /** Pays the costs and puts it on the stack, as MagicPriorityEvent does. */
    private <T extends MagicSource & MagicMappable<T> & Comparable<T>> void play(final T source, final MagicActivation<T> activation) {
        assertTrue("can play " + source, activation.canPlay(game, player, source, false));
        final MagicSourceActivation<T> sourceActivation = MagicSourceActivation.create(source, activation);
        game.resetPayedCost();
        for (final MagicEvent cost : sourceActivation.getCostEvent()) {
            if (cost.hasChoice()) {
                game.addCostEvent(cost);
            } else {
                game.executeEvent(cost, MagicEvent.NO_CHOICE_RESULTS);
            }
        }
        game.addEvent(sourceActivation.getEvent());
        executeEvents();
    }

    private void cast(final String name) {
        final MagicCardDefinition definition = CardDefinitions.getCard(name);
        definition.loadAbilities();
        TestGameBuilder.addToHand(player, name);
        game.update();
        for (final MagicCard card : new MagicCardList(player.getHand())) {
            if (card.getCardDefinition() == definition) {
                play(card, definition.getHandActivations().iterator().next());
                return;
            }
        }
    }

    private void resolveStack() {
        while (!game.getStack().isEmpty()) {
            game.doAction(new StackResolveAction());
            executeEvents();
        }
    }

    private void destroy(final MagicPermanent permanent) {
        game.doAction(new DestroyAction(permanent));
        executeEvents();
        resolveStack();
    }

    private static int plusOne(final MagicPermanent permanent) {
        return permanent.getCounters(MagicCounterType.PlusOne);
    }

    @Test
    public void rashmiTriggersOnFirstSpellOnly() {
        TestGameBuilder.createPermanent(player, "Rashmi, Eternities Crafter");
        cast("Ornithopter");
        assertEquals("first spell and trigger", 2, game.getStack().size());
        resolveStack();
        cast("Ornithopter");
        assertEquals("second spell", 1, game.getStack().size());
    }

    @Test
    public void patronOfTheVeinExilesOnlyCreatures() {
        final MagicPermanent patron = TestGameBuilder.createPermanent(player, "Patron of the Vein");
        final MagicPermanent mox = TestGameBuilder.createPermanent(opponent, "Mox Emerald");
        final MagicPermanent bears = TestGameBuilder.createPermanent(opponent, "Grizzly Bears");
        game.update();
        destroy(mox);
        assertEquals("Mox in graveyard", 1, opponent.getGraveyard().size());
        assertEquals("no counter", 0, plusOne(patron));
        destroy(bears);
        assertEquals("Bears in exile", 1, opponent.getExile().size());
        assertEquals("counter", 1, plusOne(patron));
    }

    private MagicPermanent stormEntity() {
        for (final MagicPermanent permanent : player.getPermanents()) {
            if (permanent.getCardDefinition().getName().equals("Storm Entity")) {
                return permanent;
            }
        }
        throw new AssertionError("no Storm Entity");
    }

    @Test
    public void stormEntityDoesNotCountItself() {
        TestGameBuilder.createPermanent(player, "Mountain", 2);
        cast("Storm Entity");
        resolveStack();
        assertEquals(0, plusOne(stormEntity()));
    }

    @Test
    public void stormEntityCountsOtherSpells() {
        TestGameBuilder.createPermanent(player, "Mountain", 2);
        cast("Ornithopter");
        resolveStack();
        cast("Storm Entity");
        resolveStack();
        assertEquals(1, plusOne(stormEntity()));
    }

    /** All spells are other spells then. */
    @Test
    public void stormEntityThatWasNotCast() {
        cast("Ornithopter");
        resolveStack();
        assertEquals(1, plusOne(TestGameBuilder.createPermanent(player, "Storm Entity")));
    }

    @Test
    public void verdantRebirthReturnsCreature() {
        final MagicPermanent bears = TestGameBuilder.createPermanent(player, "Grizzly Bears");
        TestGameBuilder.createPermanent(player, "Forest", 2);
        TestGameBuilder.addToLibrary(player, "Forest", 1);
        final int handSize = player.getHandSize();
        cast("Verdant Rebirth");
        resolveStack();
        assertEquals("drawn", handSize + 1, player.getHandSize());
        destroy(bears);
        assertEquals("returned", handSize + 2, player.getHandSize());
        assertEquals("only Verdant Rebirth in graveyard", 1, player.getGraveyard().size());
    }

    private List<MagicActivation<MagicPermanent>> playable(final MagicPermanent permanent) {
        final List<MagicActivation<MagicPermanent>> playable = new ArrayList<>();
        for (final MagicActivation<MagicPermanent> activation : permanent.getActivations()) {
            if (activation.canPlay(game, player, permanent, false)) {
                playable.add(activation);
            }
        }
        return playable;
    }

    @Test
    public void conjurersBaubleWithoutTarget() {
        final MagicPermanent bauble = TestGameBuilder.createPermanent(player, "Conjurer's Bauble");
        TestGameBuilder.addToLibrary(player, "Forest", 1);
        game.update();
        final int handSize = player.getHandSize();
        final List<MagicActivation<MagicPermanent>> playable = playable(bauble);
        assertEquals("empty graveyard", 1, playable.size());
        play(bauble, playable.get(0));
        resolveStack();
        assertEquals("drawn", handSize + 1, player.getHandSize());
        assertFalse("sacrificed", player.getPermanents().contains(bauble));
    }

    @Test
    public void conjurersBaubleWithTarget() {
        final MagicPermanent bauble = TestGameBuilder.createPermanent(player, "Conjurer's Bauble");
        TestGameBuilder.addToLibrary(player, "Forest", 2);
        TestGameBuilder.addToGraveyard(player, "Grizzly Bears");
        game.update();
        final int handSize = player.getHandSize();
        final List<MagicActivation<MagicPermanent>> playable = playable(bauble);
        assertEquals("with or without target", 2, playable.size());
        play(bauble, playable.get(0));
        resolveStack();
        assertEquals("drawn", handSize + 1, player.getHandSize());
        assertEquals("only the Bauble in graveyard", 1, player.getGraveyard().size());
    }
}
