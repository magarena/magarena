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
import magic.model.action.CastCardAction;
import magic.model.action.StackResolveAction;
import magic.model.event.MagicActivation;
import magic.model.event.MagicEvent;
import magic.model.event.MagicSourceActivation;
import magic.model.phase.MagicDeclareAttackersPhase;
import magic.model.phase.MagicDeclareBlockersPhase;
import magic.model.phase.MagicMainPhase;
import magic.test.TestGameBuilder;

/** What restricts casting a card does so no matter which of its costs is paid. */
public class AlternativeCostTest {

    /** cards with overload that the AI casts only if there is something that they affect */
    private static final String[] OVERLOAD = {
        "Blustersquall", "Chemister's Trick", "Cyclonic Rift", "Downsize", "Dynacharge", "Electrickery", "Mizzium Mortars",
        "Mizzium Skin", "Street Spasm", "Teleportal", "Vandalblast", "Weapon Surge"
    };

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

    /** There is no mana, so that only the alternative cost can be paid. */
    private boolean canCast(final String name) {
        assertFalse("without mana", canCast(name, true));
        return canCast(name, false);
    }

    private boolean canCast(final String name, final boolean forManaCost) {
        final MagicCardDefinition definition = CardDefinitions.getCard(name);
        definition.loadAbilities();
        final MagicCard card = new MagicCard(definition, player, 100000);
        player.addCardToHand(card);
        game.update();
        final List<MagicActivation<MagicCard>> activations = new ArrayList<>(definition.getHandActivations());
        assertEquals("ways to cast " + name, 2, activations.size());
        final boolean canPlay = activations.get(forManaCost ? 0 : 1).canPlay(game, player, card, false);
        player.removeCardFromHand(card);
        return canPlay;
    }

    @Test
    public void angelicFavorOnlyDuringCombat() {
        TestGameBuilder.createPermanent(player, "Plains", true, 1);
        TestGameBuilder.createPermanent(player, "Grizzly Bears");
        assertFalse("main phase", canCast("Angelic Favor"));
        game.setPhase(MagicDeclareAttackersPhase.getInstance());
        assertTrue("declare attackers", canCast("Angelic Favor"));
        game.setPhase(MagicDeclareBlockersPhase.getInstance());
        assertTrue("declare blockers", canCast("Angelic Favor"));
        game.setPhase(MagicMainPhase.getSecondInstance());
        assertFalse("second main phase", canCast("Angelic Favor"));
    }

    @Test
    public void angelicFavorStillNeedsItsCost() {
        game.setPhase(MagicDeclareAttackersPhase.getInstance());
        TestGameBuilder.createPermanent(player, "Plains", true, 1);
        assertFalse("no creature", canCast("Angelic Favor"));
        TestGameBuilder.createPermanent(player, "Grizzly Bears", true, 1);
        assertFalse("tapped creature", canCast("Angelic Favor"));
    }

    @Test
    public void angelicFavorStillNeedsPlains() {
        game.setPhase(MagicDeclareAttackersPhase.getInstance());
        TestGameBuilder.createPermanent(player, "Grizzly Bears");
        assertFalse(canCast("Angelic Favor"));
    }

    @Test
    public void sunscourByAIOnlyIfOpponentHasCreature() {
        CardDefinitions.getCard("Peace of Mind").loadAbilities();
        TestGameBuilder.addToHand(player, "Peace of Mind", 2);
        game.setArtificial(true);
        assertFalse("empty battlefield", canCast("Sunscour"));
        TestGameBuilder.createPermanent(player, "Grizzly Bears");
        assertFalse("only its own creature", canCast("Sunscour"));
        TestGameBuilder.createPermanent(opponent, "Grizzly Bears");
        assertTrue("creature of opponent", canCast("Sunscour"));
    }

    /** What restricts only the AI is not a rule. */
    @Test
    public void sunscourByHumanAtAnyTime() {
        CardDefinitions.getCard("Peace of Mind").loadAbilities();
        TestGameBuilder.addToHand(player, "Peace of Mind", 2);
        game.setArtificial(false);
        assertTrue(canCast("Sunscour"));
    }

    @Test
    public void overloadByAIOnlyIfItDoesSomething() {
        TestGameBuilder.createPermanent(player, "Steam Vents", 8);
        for (final String name : OVERLOAD) {
            game.setArtificial(true);
            assertFalse(name + " by AI", canCast(name, false));
            game.setArtificial(false);
            assertTrue(name + " by human", canCast(name, false));
        }
        // an artifact creature without flying is affected by all of them
        TestGameBuilder.createPermanent(player, "Memnite");
        TestGameBuilder.createPermanent(opponent, "Memnite");
        game.setArtificial(true);
        for (final String name : OVERLOAD) {
            assertTrue(name + " by AI", canCast(name, false));
        }
    }

    @Test
    public void overloadNeedsItsCost() {
        TestGameBuilder.createPermanent(opponent, "Memnite");
        TestGameBuilder.createPermanent(player, "Steam Vents", 6);
        assertFalse("6 mana", canCast("Cyclonic Rift", false));
        TestGameBuilder.createPermanent(player, "Steam Vents");
        assertTrue("7 mana", canCast("Cyclonic Rift", false));
    }

    private MagicCard inGraveyard(final String name) {
        final MagicCardDefinition definition = CardDefinitions.getCard(name);
        definition.loadAbilities();
        final MagicCard card = new MagicCard(definition, player, 100000);
        player.getGraveyard().addToTop(card);
        game.update();
        return card;
    }

    private static MagicActivation<MagicCard> flashback(final MagicCard card) {
        assertEquals(1, card.getCardDefinition().getGraveyardActivations().size());
        return card.getCardDefinition().getGraveyardActivations().iterator().next();
    }

    private boolean canFlashback(final MagicCard card) {
        return flashback(card).canPlay(game, player, card, false);
    }

    /** Pays the costs and puts it on the stack, as MagicPriorityEvent does. */
    private void playFlashback(final MagicCard card) {
        final MagicSourceActivation<MagicCard> activation = MagicSourceActivation.create(card, flashback(card));
        game.resetPayedCost();
        for (final MagicEvent cost : activation.getCostEvent()) {
            if (!cost.hasChoice()) {
                game.executeEvent(cost, MagicEvent.NO_CHOICE_RESULTS);
            }
        }
        for (final MagicEvent cost : activation.getCostEvent()) {
            if (cost.hasChoice()) {
                game.addCostEvent(cost);
            }
        }
        game.addEvent(activation.getEvent());
        executeEvents();
    }

    private void executeEvents() {
        while (game.hasNextEvent()) {
            final MagicEvent event = game.getNextEvent();
            game.executeNextEvent(event.hasChoice() ? event.getArtificialChoiceResults(game).get(0) : MagicEvent.NO_CHOICE_RESULTS);
        }
    }

    private int tapped(final String name) {
        int count = 0;
        for (final MagicPermanent permanent : player.getPermanents()) {
            if (permanent.isTapped() && permanent.getCardDefinition().getName().equals(name)) {
                count++;
            }
        }
        return count;
    }

    @Test
    public void flashbackNeedsAdditionalCost() {
        final MagicCard card = inGraveyard("Gaze of Justice");
        TestGameBuilder.createPermanent(opponent, "Grizzly Bears");
        TestGameBuilder.createPermanent(player, "Plains", 6);
        TestGameBuilder.createPermanent(player, "Savannah Lions", 2);
        assertFalse("two white creatures", canFlashback(card));
        TestGameBuilder.createPermanent(player, "Savannah Lions", 2);
        assertTrue("four white creatures", canFlashback(card));
        playFlashback(card);
        assertEquals("on the stack", 1, game.getStack().size());
        assertEquals("mana", 6, tapped("Plains"));
        assertEquals("paid once", 3, tapped("Savannah Lions"));
        game.doAction(new StackResolveAction());
        executeEvents();
        assertEquals("exiled", 1, player.getExile().size());
        assertEquals("graveyard", 0, player.getGraveyard().size());
    }

    @Test
    public void flashbackByAIOnlyIfOpponentHasCreature() {
        final MagicCard card = inGraveyard("Chainer's Edict");
        TestGameBuilder.createPermanent(player, "Swamp", 7);
        game.setArtificial(true);
        assertFalse("no creature", canFlashback(card));
        TestGameBuilder.createPermanent(opponent, "Grizzly Bears");
        assertTrue("creature of opponent", canFlashback(card));
    }

    @Test
    public void flashbackPaysCostIncreaseOnce() {
        final MagicCard card = inGraveyard("Chainer's Edict");
        TestGameBuilder.createPermanent(opponent, "Thalia, Guardian of Thraben");
        TestGameBuilder.createPermanent(player, "Swamp", 7);
        game.update();
        assertFalse("7 mana", canFlashback(card));
        TestGameBuilder.createPermanent(player, "Swamp", 3);
        assertTrue("10 mana", canFlashback(card));
        playFlashback(card);
        assertEquals("on the stack", 1, game.getStack().size());
        assertEquals("mana", 8, tapped("Swamp"));
    }

    @Test
    public void massacreForFreeByAIOnlyIfOpponentHasCreature() {
        TestGameBuilder.createPermanent(player, "Swamp");
        TestGameBuilder.createPermanent(opponent, "Plains");
        game.setArtificial(true);
        assertFalse("no creature", canCast("Massacre"));
        TestGameBuilder.createPermanent(opponent, "Grizzly Bears");
        assertTrue("creature of opponent", canCast("Massacre"));
    }

    @Test
    public void routWithFlashByAIOnlyIfOpponentHasCreature() {
        TestGameBuilder.createPermanent(player, "Plains", 7);
        game.setArtificial(true);
        assertFalse("no creature", canCast("Rout", false));
        TestGameBuilder.createPermanent(opponent, "Grizzly Bears");
        assertTrue("creature of opponent", canCast("Rout", false));
    }

    private int castWithoutManaCost(final String name) {
        final MagicCardDefinition definition = CardDefinitions.getCard(name);
        definition.loadAbilities();
        final MagicCard card = new MagicCard(definition, player, 100000 + player.getHandSize());
        player.addCardToHand(card);
        game.doAction(CastCardAction.WithoutManaCost(player, card, MagicLocationType.OwnersHand, MagicLocationType.Graveyard));
        executeEvents();
        return game.getStack().size();
    }

    @Test
    public void evenTheOddsForFreeOnlyWithFewerCreatures() {
        assertEquals("same number", 0, castWithoutManaCost("Even the Odds"));
        TestGameBuilder.createPermanent(opponent, "Grizzly Bears");
        assertEquals("fewer", 1, castWithoutManaCost("Even the Odds"));
    }

    @Test
    public void evenTheOddsForManaOnlyWithFewerCreatures() {
        final MagicCardDefinition definition = CardDefinitions.getCard("Even the Odds");
        definition.loadAbilities();
        final MagicCard card = new MagicCard(definition, player, 100000);
        player.addCardToHand(card);
        TestGameBuilder.createPermanent(player, "Plains", 3);
        final MagicActivation<MagicCard> activation = definition.getHandActivations().iterator().next();
        assertFalse("same number", activation.canPlay(game, player, card, false));
        TestGameBuilder.createPermanent(opponent, "Grizzly Bears");
        assertTrue("fewer", activation.canPlay(game, player, card, false));
    }

    /** It is an ability, not a way to cast the card. */
    @Test
    public void cyclingIsNotRestricted() {
        final MagicCardDefinition definition = CardDefinitions.getCard("Slice and Dice");
        definition.loadAbilities();
        final MagicCard card = new MagicCard(definition, player, 100000);
        player.addCardToHand(card);
        TestGameBuilder.createPermanent(player, "Steam Vents", 4);
        TestGameBuilder.createPermanent(player, "Overgrown Tomb", 4);
        TestGameBuilder.createPermanent(player, "Plains", 4);
        game.setArtificial(true);
        final List<MagicActivation<MagicCard>> activations = new ArrayList<>(definition.getHandActivations());
        assertFalse("cast", activations.get(0).canPlay(game, player, card, false));
        assertTrue("cycling", activations.get(1).canPlay(game, player, card, false));
    }
}
