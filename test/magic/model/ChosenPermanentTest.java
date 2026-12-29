package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import java.util.function.Supplier;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.AddStaticAction;
import magic.model.action.CleanupTurnStaticsAction;
import magic.model.action.CleanupTurnTriggersAction;
import magic.model.action.RemoveFromPlayAction;
import magic.model.action.UntapAction;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicEvent;
import magic.model.event.MagicPermanentActivation;
import magic.model.mstatic.MagicLayer;
import magic.model.mstatic.MagicStatic;
import magic.model.stack.MagicCardOnStack;
import magic.model.trigger.MagicTriggerType;
import magic.test.TestGameBuilder;

/** Effects that stay and are about one permanent that was chosen, see MagicPermanentStatic and MagicPermanentTrigger. */
public class ChosenPermanentTest {

    private MagicGame game;
    private MagicPlayer player;
    private MagicPlayer opponent;
    private MagicPermanent source;
    private MagicPermanent chosen;
    private MagicPermanent other;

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
    }

    /** The ids are not used again, so the permanents of each game have other ones. */
    private MagicPermanent put(final MagicPlayer controller, final String name) {
        final MagicPermanent permanent = TestGameBuilder.createPermanent(controller, name);
        game.update();
        return permanent;
    }

    private void putAll(final String name) {
        source = put(player, name);
        chosen = put(opponent, "Hill Giant");
        other = put(opponent, "Air Elemental");
    }

    private void execute(final MagicEvent event, final Object... choiceResults) {
        game.addEvent(event);
        game.executeNextEvent(choiceResults);
        game.update();
    }

    private void activate(final Object... choiceResults) {
        final MagicPermanentActivation activation =
            (MagicPermanentActivation)source.getCardDefinition().getActivations().iterator().next();
        execute(activation.getPermanentEvent(source, MagicPayedCost.NO_COST), choiceResults);
    }

    private void addTapped(final MagicStatic mstatic) {
        putAll("Mox Ruby");
        source.setState(MagicPermanentState.Tapped);
        game.doAction(new AddStaticAction(source, chosen, mstatic));
        game.update();
    }

    private void addWeaponry() {
        putAll("Tawnos's Weaponry");
        source.setState(MagicPermanentState.Tapped);
        activate(chosen);
    }

    private void addCantBlock() {
        putAll("Duct Crawler");
        activate(chosen);
    }

    private void addCantBlockGroup() {
        putAll("Sabertooth Alley Cat");
        activate();
    }

    private void addOthersCantAttack() {
        putAll("Mox Ruby");
        final MagicCard card = new MagicCard(CardDefinitions.getCard("Intimidation Bolt"), player, 1);
        final MagicCardOnStack spell = new MagicCardOnStack(card, player, MagicPayedCost.NO_COST);
        chosen = put(opponent, "Air Elemental");
        execute(spell.getEvent(), chosen);
        while (game.hasNextEvent()) {
            game.executeNextEvent(MagicEvent.NO_CHOICE_RESULTS);
        }
        game.update();
    }

    /** Is the same with other ids and in a copy. */
    private void check(final Runnable maker) {
        makeGame();
        maker.run();
        final long id = game.getStateId();
        final CanonicalGame first = new CanonicalGame(game);
        final MagicGame copy = new MagicGame(game, player);
        copy.update();
        assertEquals("copy", id, copy.getStateId());
        assertEquals("", first.getDifference(new CanonicalGame(copy)));

        final long firstId = chosen.getId();
        makeGame();
        maker.run();
        assertNotEquals(firstId, chosen.getId());
        assertEquals("", first.getDifference(new CanonicalGame(game)));
        assertEquals("other ids", id, game.getStateId());
    }

    /** The effect is gone if the permanent leaves, and is there again after the undo. */
    private void checkLeaves(final Supplier<MagicPermanent> leaving) {
        final long id = game.getStateId();
        game.snapshot();
        game.doAction(new RemoveFromPlayAction(leaving.get(), MagicLocationType.Graveyard));
        game.update();
        assertEquals("statics and triggers", "0 0", getChosenCounts());
        game.restore();
        game.update();
        assertEquals("undo", id, game.getStateId());
    }

    private String getChosenCounts() {
        int statics = 0;
        for (final MagicLayer layer : MagicLayer.values()) {
            statics += (int)game.getStatics(layer).stream().filter(it -> it.getChosen() != MagicPermanent.NONE).count();
        }
        int triggers = 0;
        for (final MagicTriggerType type : MagicTriggerType.values()) {
            triggers += (int)game.getTriggers(type).stream().filter(it -> it.getChosen() != MagicPermanent.NONE).count();
        }
        return statics + " " + triggers;
    }

    @Test
    public void sameStateId() {
        check(this::addWeaponry);
        check(() -> addTapped(MagicStatic.AsLongAsCond(MagicAbility.DoesNotUntap, MagicCondition.TAPPED_CONDITION)));
        check(() -> addTapped(MagicStatic.ControlAsLongAsSourceIsOnBattlefield(player)));
        check(() -> addTapped(MagicStatic.ControlAsLongAsYouControlSource(player)));
        check(() -> addTapped(MagicStatic.ControlAsLongAsYouControlSourceAndSourceIsTapped(player)));
        check(() -> addTapped(MagicStatic.ControlAsLongAsSourceIsTapped(player)));
        check(this::addCantBlock);
        check(this::addCantBlockGroup);
        check(this::addOthersCantAttack);
    }

    /** Which one is chosen is part of the id. */
    @Test
    public void otherStateIdForOtherChosen() {
        for (final String name : new String[] {"Tawnos's Weaponry", "Duct Crawler"}) {
            final long[] ids = new long[2];
            for (int i = 0; i < 2; i++) {
                makeGame();
                putAll(name);
                source.setState(MagicPermanentState.Tapped);
                final MagicPermanent equal = put(opponent, "Hill Giant");
                activate(i == 0 ? chosen : equal);
                ids[i] = game.getStateId();
            }
            assertNotEquals(name, ids[0], ids[1]);
        }
    }

    @Test
    public void onlyTheChosen() {
        addWeaponry();
        assertEquals(4, chosen.getPower());
        assertEquals(4, other.getPower());
        final MagicPermanent later = put(opponent, "Hill Giant");
        assertEquals(3, later.getPower());

        // both stay, each for its own
        activate(later);
        assertEquals(4, chosen.getPower());
        assertEquals(4, later.getPower());
    }

    @Test
    public void conditionEndsWithUndo() {
        addWeaponry();
        final long id = game.getStateId();
        game.snapshot();
        game.doAction(new UntapAction(source));
        game.update();
        assertEquals(3, chosen.getPower());
        assertEquals("0 0", getChosenCounts());
        game.restore();
        game.update();
        assertEquals(4, chosen.getPower());
        assertEquals(4, other.getPower());
        assertEquals(id, game.getStateId());
    }

    @Test
    public void leaves() {
        addWeaponry();
        checkLeaves(() -> chosen);
        checkLeaves(() -> source);
        makeGame();
        addCantBlock();
        checkLeaves(() -> chosen);
        checkLeaves(() -> source);
        makeGame();
        addCantBlockGroup();
        checkLeaves(() -> source);
    }

    /** The others still can't attack. */
    @Test
    public void othersStay() {
        addOthersCantAttack();
        assertEquals(false, chosen.hasAbility(MagicAbility.CannotAttack));
        assertEquals(true, other.hasAbility(MagicAbility.CannotAttack));
        game.doAction(new RemoveFromPlayAction(chosen, MagicLocationType.Graveyard));
        game.update();
        assertEquals(true, other.hasAbility(MagicAbility.CannotAttack));
        assertEquals(true, put(opponent, "Hill Giant").hasAbility(MagicAbility.CannotAttack));
        game.doAction(new CleanupTurnStaticsAction());
        game.update();
        assertEquals(false, other.hasAbility(MagicAbility.CannotAttack));
    }

    /** Leaves in response to its own ability, nothing would remove the effect before the end of the turn. */
    @Test
    public void sourceIsAlreadyGone() {
        putAll("Duct Crawler");
        final MagicPermanentActivation activation =
            (MagicPermanentActivation)source.getCardDefinition().getActivations().iterator().next();
        final MagicEvent event = activation.getPermanentEvent(source, MagicPayedCost.NO_COST);
        game.doAction(new RemoveFromPlayAction(source, MagicLocationType.Graveyard));
        game.update();
        execute(event, chosen);
        assertEquals("0 0", getChosenCounts());
    }

    @Test
    public void untilEndOfTurn() {
        addCantBlock();
        assertEquals(false, chosen.canBlock(source));
        assertEquals("0 1", getChosenCounts());
        game.doAction(new CleanupTurnTriggersAction());
        game.update();
        assertEquals(true, chosen.canBlock(source));
        assertEquals("0 0", getChosenCounts());
    }
}
