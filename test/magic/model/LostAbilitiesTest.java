package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.AddStaticAction;
import magic.model.action.AttachAction;
import magic.model.action.CleanupTurnStaticsAction;
import magic.model.action.PlayCardFromStackAction;
import magic.model.action.RemoveFromPlayAction;
import magic.model.event.PermanentSpecParser;
import magic.model.mstatic.MagicStatic;
import magic.model.stack.MagicCardOnStack;
import magic.model.target.MagicTargetFilterFactory;
import magic.test.TestGameBuilder;

/** What a permanent does to others ends when it loses its abilities, no matter which came first. */
public class LostAbilitiesTest {

    private MagicGame game;
    private MagicPlayer player;
    private long id = 1000;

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

    private MagicPermanent put(final String name) {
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

    private MagicPermanent enchant(final String aura, final MagicPermanent permanent) {
        final MagicPermanent enchantment = put(aura);
        game.doAction(new AttachAction(enchantment, permanent));
        game.update();
        assertEquals(permanent, enchantment.getEnchantedPermanent());
        return enchantment;
    }

    private void addStatic(final MagicPermanent permanent, final MagicStatic mstatic) {
        game.doAction(new AddStaticAction(permanent, mstatic));
        game.update();
    }

    private static void assertPT(final String expected, final MagicPermanent permanent) {
        assertEquals(expected, permanent.getPowerToughness().toString());
    }

    @Test
    public void auraEndsWhatEnchantedPermanentDoes() {
        for (final String aura : new String[]{"Lignify", "Darksteel Mutation", "Song of the Dryads"}) {
            newGame();
            final MagicPermanent piker = put("Goblin Piker");
            final MagicPermanent king = put("Goblin King");
            assertPT("3/2", piker);
            assertTrue(piker.hasAbility(MagicAbility.Mountainwalk));
            enchant(aura, king);
            assertPT("2/1", piker);
            assertFalse(aura, piker.hasAbility(MagicAbility.Mountainwalk));
        }
    }

    @Test
    public void untilEndOfTurn() {
        final MagicPermanent piker = put("Goblin Piker");
        final MagicPermanent king = put("Goblin King");
        addStatic(king, MagicStatic.LoseAbilities);
        assertPT("2/1", piker);
        game.doAction(new CleanupTurnStaticsAction());
        game.update();
        assertPT("3/2", piker);
    }

    @Test
    public void abilitiesComeBack() {
        final MagicPermanent piker = put("Goblin Piker");
        final MagicPermanent lignify = enchant("Lignify", put("Goblin King"));
        assertPT("2/1", piker);
        game.doAction(new RemoveFromPlayAction(lignify, MagicLocationType.Graveyard));
        game.update();
        assertPT("3/2", piker);
    }

    @Test
    public void whatItDoesToItself() {
        put("Forest");
        final MagicPermanent ape = put("Kird Ape");
        assertPT("2/3", ape);
        enchant("Lignify", ape);
        assertPT("0/4", ape);
    }

    @Test
    public void costs() {
        final MagicCard bolt = new MagicCard(CardDefinitions.getCard("Lightning Bolt"), player, id++);
        final MagicManaCost cost = bolt.getCardDefinition().getCost();
        final MagicPermanent thalia = put("Thalia, Guardian of Thraben");
        assertEquals("{1}{R}", game.modCost(bolt, cost).toString());
        enchant("Lignify", thalia);
        assertEquals("{R}", game.modCost(bolt, cost).toString());
    }

    @Test
    public void timestampsWithinTheLayer() {
        final MagicPermanent piker = put("Goblin Piker");
        enchant("Flight", piker);
        assertTrue(piker.hasAbility(MagicAbility.Flying));
        put("Humility");
        assertFalse(piker.hasAbility(MagicAbility.Flying));
        enchant("Flight", piker);
        assertTrue(piker.hasAbility(MagicAbility.Flying));
        assertPT("1/1", piker);
    }

    @Test
    public void humilityWithLord() {
        final MagicPermanent piker = put("Goblin Piker");
        put("Goblin King");
        put("Humility");
        assertPT("1/1", piker);
    }

    @Test
    public void effectContinuesWhenItRemovesItsOwnAbility() {
        final MagicPermanent piker = put("Goblin Piker");
        final MagicPermanent humility = put("Humility");
        final MagicPermanent second = put("Humility");
        for (final MagicPermanent it : new MagicPermanent[]{humility, second}) {
            addStatic(it, MagicStatic.genTypeStatic(MagicTargetFilterFactory.NONE, MagicType.Creature.getMask()));
        }
        assertPT("1/1", piker);
        assertPT("1/1", humility);
        assertPT("1/1", second);
    }

    @Test
    public void basicLandTypesReplaceAbilitiesInTheTypeLayer() {
        final MagicPermanent forest = put("Forest");
        final MagicPermanent urborg = put("Urborg, Tomb of Yawgmoth");
        assertTrue(forest.hasSubType(MagicSubType.Swamp));
        put("Blood Moon");
        assertFalse(forest.hasSubType(MagicSubType.Swamp));
        assertTrue(urborg.hasSubType(MagicSubType.Mountain));
        assertEquals(1, urborg.getManaActivations().size());
    }

    @Test
    public void effectOnTypesContinuesAfterLossInAbilityLayer() {
        final MagicPermanent taiga = put("Taiga");
        enchant("Lignify", put("Magus of the Moon"));
        assertTrue(taiga.hasSubType(MagicSubType.Mountain));
        assertFalse(taiga.hasSubType(MagicSubType.Forest));
        assertEquals(1, taiga.getManaActivations().size());
    }

    @Test
    public void landBecomesBasicLandUntilEndOfTurn() {
        final MagicPermanent village = put("Treetop Village");
        assertEquals(1, village.getActivations().size());
        addStatic(village, MagicStatic.BecomesBasicLand(MagicSubType.Island, MagicStatic.UntilEOT));
        assertTrue(village.hasSubType(MagicSubType.Island));
        assertEquals(0, village.getActivations().size());
        assertEquals(1, village.getManaActivations().size());
    }

    @Test
    public void becomesBasicLand() {
        final MagicPermanent village = put("Treetop Village");
        final MagicPermanent arbor = put("Dryad Arbor");
        for (final MagicPermanent it : new MagicPermanent[]{village, arbor}) {
            game.doAction(new PermanentSpecParser("Swamp", false).getAction(it));
            game.update();
            assertTrue(it.hasSubType(MagicSubType.Swamp));
            assertFalse(it.hasSubType(MagicSubType.Forest));
            assertEquals(0, it.getActivations().size());
            assertEquals(1, it.getManaActivations().size());
        }
        assertTrue(arbor.hasSubType(MagicSubType.Dryad));
    }

    @Test
    public void becomesBasicLandInAddition() {
        final MagicPermanent village = put("Treetop Village");
        game.doAction(new PermanentSpecParser("Swamp", true).getAction(village));
        game.update();
        assertTrue(village.hasSubType(MagicSubType.Swamp));
        assertEquals(1, village.getActivations().size());
        assertEquals(2, village.getManaActivations().size());
    }

    @Test
    public void copyOfGame() {
        final MagicPermanent piker = put("Goblin Piker");
        enchant("Lignify", put("Goblin King"));
        final MagicGame copy = new MagicGame(game, player);
        assertPT("2/1", piker.map(copy));
        copy.update();
        assertPT("2/1", piker.map(copy));
    }
}
