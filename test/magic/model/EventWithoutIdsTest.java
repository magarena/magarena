package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiFunction;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.AttachAction;
import magic.model.action.ChangeStateAction;
import magic.model.action.PlayCardFromStackAction;
import magic.model.choice.MagicTargetChoice;
import magic.model.event.MagicActivation;
import magic.model.event.MagicEvent;
import magic.model.event.MagicPermanentActivation;
import magic.model.event.MagicSoulbondEvent;
import magic.model.stack.MagicCardOnStack;
import magic.model.stack.SpellForm;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetHint;
import magic.model.trigger.ChampionTrigger;
import magic.model.trigger.MagicTrigger;
import magic.test.TestGameBuilder;

/**
 * The id of a permanent is not always the same in the same state, so an event that is about another permanent can not
 * keep the id of the one that it is not about.
 */
public class EventWithoutIdsTest {

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    // different for each permanent, also in the same board
    private static long id = 1000;

    /** Does not check the state, which removes an aura that is not attached yet. */
    private static MagicPermanent put(final MagicPlayer player, final String name) {
        final MagicGame game = player.getGame();
        final MagicCard card = new MagicCard(CardDefinitions.getCard(name), player, id++);
        final MagicPermanent permanent = new MagicPermanent(id++, card, player);
        game.doAction(new PlayCardFromStackAction(new MagicCardOnStack(card, player, MagicPayedCost.NOT_SPELL)) {
            @Override
            protected MagicPermanent createPermanent(final MagicGame aGame) {
                return permanent;
            }
        });
        game.getEvents().clear();
        game.update();
        return permanent;
    }

    /**
     * Makes the same board twice, where the permanents have other ids the second time.
     *
     * @param event of the source and a creature that is not a legal choice for it
     */
    private static void check(final String name, final boolean attached, final BiFunction<MagicPermanent, MagicPermanent, MagicEvent> event) {
        final long[] games = new long[2];
        final long[] events = new long[2];
        final long[] ids = new long[2];
        for (int i = 0; i < 2; i++) {
            final MagicGame game = TestGameBuilder.createDuel().nextGame();
            final MagicPlayer player = game.getPlayer(0);
            final MagicPermanent creature = put(player, "Grizzly Bears");
            final MagicPermanent other = put(player, "Gray Ogre");
            final MagicPermanent source = put(player, name);
            if (attached) {
                game.doAction(new AttachAction(source, creature));
            }
            game.update();
            assertEquals(name, attached, source.getEquippedCreature() == creature || source.getEnchantedPermanent() == creature);
            final MagicPermanent excluded = attached ? creature : source;
            final MagicEvent made = event.apply(source, excluded);
            games[i] = game.getStateId();
            events[i] = made.getStateId();
            ids[i] = excluded.getId();

            final MagicTargetChoice choice = made.getTargetChoice();
            final List<MagicTarget> targets = game.getLegalTargets(player, source, choice, MagicTargetHint.None);
            assertTrue(name, targets.contains(other));
            assertFalse(name, targets.contains(excluded));
            assertTrue(name, game.isLegalTarget(player, source, choice, other));
            assertFalse(name, game.isLegalTarget(player, source, choice, excluded));
        }
        assertNotEquals(ids[0], ids[1]);
        assertEquals(name, games[0], games[1]);
        assertEquals(name, events[0], events[1]);
    }

    private static MagicPermanentActivation activation(final MagicPermanent source) {
        for (final MagicActivation<MagicPermanent> activation : source.getActivations()) {
            if (activation instanceof MagicPermanentActivation found) {
                return found;
            }
        }
        throw new IllegalStateException("no activation of " + source);
    }

    private static MagicEvent effect(final MagicPermanent source, final MagicPermanent excluded) {
        return activation(source).getPermanentEvent(source, MagicPayedCost.NO_COST);
    }

    private static MagicEvent cost(final MagicPermanent source, final MagicPermanent excluded) {
        for (final MagicEvent event : activation(source).getCostEvent(source)) {
            if (event.getTargetChoice() != MagicTargetChoice.NONE) {
                return event;
            }
        }
        throw new IllegalStateException("no cost with a target");
    }

    @Test
    public void equip() {
        check("Golem-Skin Gauntlets", true, EventWithoutIdsTest::effect);
    }

    @Test
    public void attach() {
        check("Kjeldoran Pride", true, EventWithoutIdsTest::effect);
    }

    @Test
    public void sacrificeAnother() {
        check("Blood Bairn", false, EventWithoutIdsTest::cost);
    }

    @Test
    public void soulbond() {
        check("Wolfir Silverheart", false, (source, excluded) -> new MagicSoulbondEvent(source, true));
    }

    @Test
    public void champion() {
        check("Hill Giant", false, (source, excluded) ->
            new ChampionTrigger("creature").executeTrigger(source.getGame(), source, MagicPayedCost.NO_COST));
    }

    /** The user interface shows the card of an id in a text, which is not part of the state id. */
    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void question() throws Exception {
        final long[] events = new long[2];
        final long[] ids = new long[2];
        for (int i = 0; i < 2; i++) {
            final MagicGame game = TestGameBuilder.createDuel().nextGame();
            final MagicPermanent source = put(game.getPlayer(0), "Blood Seeker");
            final MagicPermanent entered = put(game.getPlayer(1), "Grizzly Bears");
            final MagicEvent made = ((MagicTrigger)source.getTriggers().iterator().next()).executeTrigger(game, source, entered);
            events[i] = made.getStateId();
            ids[i] = entered.getCard().getId();

            final List<Object> asked = new ArrayList<>();
            final IUIGameController controller = (IUIGameController)Proxy.newProxyInstance(
                IUIGameController.class.getClassLoader(), new Class<?>[] {IUIGameController.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("getMayChoice")) {
                        asked.add(args[1]);
                        return false;
                    }
                    return null;
                }
            );
            made.getChoice().getPlayerChoiceResults(controller, game, made);
            assertEquals(Arrays.asList("Have <Grizzly Bears~" + ids[i] + ">'s controller lose 1 life?"), asked);
        }
        assertNotEquals(ids[0], ids[1]);
        assertEquals(events[0], events[1]);
    }

    /** The name of a permanent that is face down has a part of its id, but only in the real game. */
    @Test
    public void faceDownPermanent() {
        final long[] events = new long[2];
        final String[] names = new String[2];
        for (int i = 0; i < 2; i++) {
            final MagicGame game = TestGameBuilder.createDuel().nextGame();
            final MagicPermanent source = put(game.getPlayer(0), "Hill Giant");
            put(game.getPlayer(0), "Grizzly Bears");
            game.doAction(ChangeStateAction.Set(source, MagicPermanentState.FaceDown));
            game.update();
            names[i] = source.getName();
            events[i] = new MagicSoulbondEvent(source, true).getStateId();

            final MagicPermanent copied = source.map(new MagicGame(game, game.getPlayer(0)));
            assertEquals("", copied.getName());
            assertEquals(events[i], new MagicSoulbondEvent(copied, true).getStateId());
        }
        assertNotEquals(names[0], names[1]);
        assertEquals(events[0], events[1]);
    }

    @Test
    public void faceDownSpell() {
        final MagicPlayer player = TestGameBuilder.createDuel().nextGame().getPlayer(0);
        final MagicCard card = new MagicCard(CardDefinitions.getCard("Hill Giant"), player, id++);
        final String[] names = new String[2];
        for (int i = 0; i < 2; i++) {
            names[i] = new MagicCardOnStack(card, card.getCardDefinition().getCardEvent(), MagicPayedCost.NOT_SPELL, SpellForm.FACE_DOWN).getName();
        }
        assertNotEquals(names[0], names[1]);
        assertEquals(MagicMessage.getHashCode("Counter " + names[0] + "."), MagicMessage.getHashCode("Counter " + names[1] + "."));
    }

    /** MCTS compares the options by their text, in games where the spell can have another id. */
    @Test
    public void faceDownSpellInCopy() {
        final String[] names = new String[2];
        for (int i = 0; i < 2; i++) {
            final MagicGame game = TestGameBuilder.createDuel().nextGame();
            // uses ids, as more updates do
            for (int j = 0; j < i; j++) {
                game.getUniqueId();
            }
            final MagicCard card = new MagicCard(CardDefinitions.getCard("Hill Giant"), game.getPlayer(0), id++);
            final MagicCardOnStack spell =
                new MagicCardOnStack(card, card.getCardDefinition().getCardEvent(), MagicPayedCost.NOT_SPELL, SpellForm.FACE_DOWN);
            game.getStack().add(spell);
            final MagicGame copy = new MagicGame(game, game.getPlayer(0));
            names[i] = copy.getStack().getFirst().toString();
            assertEquals(MagicMessage.getHashCode("Counter " + spell.getName() + "."), MagicMessage.getHashCode("Counter " + names[i] + "."));
        }
        assertEquals("Face-down creature spell", names[0]);
        assertEquals(names[0], names[1]);
    }
}
