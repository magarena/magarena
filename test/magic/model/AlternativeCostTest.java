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
import magic.model.event.MagicActivation;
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
}
