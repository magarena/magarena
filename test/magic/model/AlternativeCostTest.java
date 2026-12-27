package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.event.MagicActivation;
import magic.model.phase.MagicDeclareAttackersPhase;
import magic.model.phase.MagicDeclareBlockersPhase;
import magic.model.phase.MagicMainPhase;
import magic.test.TestGameBuilder;

/** What restricts casting a card does so no matter which of its costs is paid. */
public class AlternativeCostTest {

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
        final MagicCardDefinition definition = CardDefinitions.getCard(name);
        definition.loadAbilities();
        final MagicCard card = new MagicCard(definition, player, 100000);
        player.addCardToHand(card);
        game.update();
        assertEquals("ways to cast", 2, definition.getHandActivations().size());
        boolean canCast = false;
        for (final MagicActivation<MagicCard> activation : definition.getHandActivations()) {
            final boolean canPlay = activation.canPlay(game, player, card, false);
            if (activation == definition.getHandActivations().iterator().next()) {
                assertFalse("without mana", canPlay);
            } else {
                canCast = canPlay;
            }
        }
        player.removeCardFromHand(card);
        return canCast;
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
}
