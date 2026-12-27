package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.CardProperty;
import magic.data.GeneralConfig;
import magic.exception.ScriptParseException;
import magic.model.action.AttachAction;
import magic.model.action.CleanupTurnStaticsAction;
import magic.model.action.PlayCardFromStackAction;
import magic.model.action.RemoveFromPlayAction;
import magic.model.event.MagicEvent;
import magic.model.stack.MagicCardOnStack;
import magic.model.trigger.MagicTrigger;
import magic.model.trigger.MagicTriggerType;
import magic.model.trigger.OtherEntersBattlefieldTrigger;
import magic.test.TestGameBuilder;
import magic.utility.FileIO;

/** Text that names what "other" or "it" is about, and that a card is not loaded if it has to but does not. */
public class ExplicitMeaningTest {

    private MagicGame game;
    private long id = 1000;

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void newGame() {
        game = TestGameBuilder.createDuel().nextGame();
    }

    private MagicPermanent put(final String name) {
        return put(name, 0);
    }

    private MagicPermanent put(final String name, final int playerIndex) {
        final MagicPlayer player = game.getPlayer(playerIndex);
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

    private void attach(final String name, final MagicPermanent permanent) {
        game.doAction(new AttachAction(put(name), permanent));
        game.update();
    }

    private static void assertPT(final String expected, final MagicPermanent permanent) {
        assertEquals(expected, permanent.getPowerToughness().toString());
    }

    @Test
    public void otherThanEnchantedCreature() {
        final MagicPermanent dragon = put("Shivan Dragon");
        final MagicPermanent giant = put("Hill Giant");
        put("Hill Giant");
        final MagicPermanent opposing = put("Hill Giant", 1);
        attach("Bravado", dragon);
        assertPT("7/7", dragon);
        attach("Vampirism", dragon);
        assertPT("9/9", dragon);
        assertPT("2/2", giant);
        assertPT("3/3", opposing);
    }

    /** "other" by itself is not about the enchanted creature. */
    @Test
    public void otherThanSource() {
        final MagicPermanent dragon = put("Shivan Dragon");
        put("Glorious Anthem");
        attach("Ancestral Mask", dragon);
        // the anthem itself, and +2/+2 for it
        assertPT("8/8", dragon);
    }

    @Test
    public void equipmentOfEquippedCreature() {
        final MagicPermanent giant = put("Hill Giant");
        put("Golem-Skin Gauntlets");
        attach("Golem-Skin Gauntlets", giant);
        assertPT("4/3", giant);
        attach("Golem-Skin Gauntlets", giant);
        assertPT("7/3", giant);
    }

    @Test
    public void otherThanWhatCausedTrigger() {
        final MagicPermanent valakut = put("Valakut, the Molten Pinnacle");
        for (int i = 0; i < 4; i++) {
            put("Mountain");
        }
        // is the fifth
        assertFalse(isTriggered(valakut, put("Mountain")));
        final MagicPermanent sixth = put("Mountain");
        assertTrue(isTriggered(valakut, sixth));
        assertFalse(isTriggered(valakut, put("Mountain", 1)));
        assertFalse(isTriggered(valakut, put("Forest")));
        game.doAction(new RemoveFromPlayAction(sixth, MagicLocationType.Graveyard));
        game.update();
        assertTrue(isTriggered(valakut, put("Mountain")));
    }

    private boolean isTriggered(final MagicPermanent permanent, final MagicPermanent entered) {
        for (final MagicTrigger<?> trigger : permanent.getTriggers()) {
            if (trigger instanceof OtherEntersBattlefieldTrigger) {
                final OtherEntersBattlefieldTrigger enters = (OtherEntersBattlefieldTrigger)trigger;
                return enters.accept(permanent, entered) && enters.executeTrigger(game, permanent, entered) != MagicEvent.NONE;
            }
        }
        throw new AssertionError("no trigger");
    }

    @Test
    public void otherThanTarget() {
        final MagicPermanent target = put("Shivan Dragon");
        final MagicPermanent before = put("Hill Giant");
        final MagicPlayer player = game.getPlayer(0);
        final MagicCard card = new MagicCard(CardDefinitions.getCard("Intimidation Bolt"), player, id++);
        card.getCardDefinition().loadAbilities();
        final MagicCardOnStack spell = new MagicCardOnStack(card, player, MagicPayedCost.NO_COST);
        spell.getEvent().executeEvent(game, new Object[]{target});
        game.update();
        final MagicPermanent after = put("Hill Giant");
        assertEquals(3, target.getDamage());
        assertFalse(target.hasAbility(MagicAbility.CannotAttack));
        assertTrue(before.hasAbility(MagicAbility.CannotAttack));
        assertTrue(after.hasAbility(MagicAbility.CannotAttack));
        game.doAction(new CleanupTurnStaticsAction());
        game.update();
        assertFalse(before.hasAbility(MagicAbility.CannotAttack));
    }

    /** These were read as the card itself. */
    @Test
    public void actsOnWhatCausedTrigger() {
        final MagicPermanent blocker = put("Hill Giant", 1);
        attach("Dwindle", blocker);
        final MagicPermanent dwindle = game.getPlayer(0).getPermanents().first();
        event(dwindle, MagicTriggerType.WhenBlocks, blocker).executeEvent(game, MagicEvent.NO_CHOICE_RESULTS);
        assertFalse(game.getPlayer(1).controlsPermanent(blocker));

        final MagicPermanent electropotence = put("Electropotence");
        final MagicPermanent giant = put("Hill Giant");
        final MagicEvent damage = event(electropotence, MagicTriggerType.WhenOtherComesIntoPlay, giant);
        assertEquals(3, MagicAmountFactory.RN_Power.getAmount(damage));
    }

    @SuppressWarnings("unchecked")
    private MagicEvent event(final MagicPermanent permanent, final MagicTriggerType type, final MagicPermanent cause) {
        for (final MagicTrigger<?> trigger : permanent.getTriggers()) {
            if (trigger.getType() == type) {
                return ((MagicTrigger<MagicPermanent>)trigger).executeTrigger(game, permanent, cause);
            }
        }
        throw new AssertionError("no trigger");
    }

    /** The oracle text of these would be read as something else, so their scripts have to name what is meant. */
    @Test
    public void refusesOracleTextThatHasToBeExplicit() {
        for (final String[] refused : new String[][]{
            {"Bravado", "is read as other than SN"},
            {"Vampirism", "is read as other than SN"},
            {"Valakut, the Molten Pinnacle", "is read as other than SN"},
            {"Shivan Phoenix", "SN is not on the battlefield"},
            {"Launch", "SN is not on the battlefield"},
            {"Dwindle", "is read as SN"},
            {"Angelic Chorus", "is read as SN"},
            {"Trail of Mystery", "is read as SN"},
            {"Rush of Blood", "is read as SN"},
            {"Winged Temple of Orazca", "is read as SN"},
            {"Earth Surge", "is read as SN"},
            {"Depala, Pilot Exemplar", "is read as SN"},
            {"Spectral Cloak", "is read as SN"},
            {"Thelon of Havenwood", "is read as SN"},
            {"Golem-Skin Gauntlets", "is read as SN"},
            {"Massacre Wurm", "RN has to be a player"},
            {"Soul Scourge", "RN has to be a player"},
            {"Diffusion Sliver", "RN has to be a spell"},
            {"Nantuko Mentor", "has to be in a rider"},
            {"Assembled Alphas", "has to be the target"},
            {"Bane of the Living", "X is not known"},
            {"Vigil for the Lost", "X is not known"},
            {"Rise of the Hobgoblins", "not as this payment"},
            {"Archery Training", "SN is read as what has the ability"},
            {"Blazing Torch", "SN is read as what has the ability"},
            {"Sedge Sliver", "static ability"},
            {"Veiled Serpent", "static ability"}
        }) {
            final List<String> reasons = getRefusals(refused[0]);
            assertTrue(refused[0] + " " + reasons, reasons.stream().anyMatch(reason -> reason.contains(refused[1])));
        }
    }

    /** Why the abilities in the oracle text of a card, which may not be in the game yet, are not loaded. */
    private static List<String> getRefusals(final String name) {
        final String file = CardDefinitions.getCanonicalName(name) + ".txt";
        final File script = new File("release/Magarena/scripts", file);
        final Properties properties = FileIO.toProp(script.exists() ? script : new File("release/Magarena/scripts_missing", file));
        final List<String> reasons = new ArrayList<>();
        for (final String line : properties.getProperty("oracle").split("\\\\n|\n")) {
            final MagicCardDefinition card = new MagicCardDefinition();
            card.setName(name);
            card.setDistinctName(name);
            card.setText(properties.getProperty("oracle"));
            CardProperty.TYPE.setProperty(card, properties.getProperty("type"));
            if (properties.getProperty("subtype") != null) {
                CardProperty.SUBTYPE.setProperty(card, properties.getProperty("subtype"));
            }
            try {
                final boolean isSpell = card.hasType(MagicType.Instant) || card.hasType(MagicType.Sorcery);
                (isSpell ? CardProperty.LOAD_EFFECT : CardProperty.LOAD_ABILITY).setProperty(card, line.replaceAll("\\([^)]*\\)", "").replace(name, "SN").trim());
            } catch (final ScriptParseException ex) {
                reasons.add(ex.getMessage());
            }
        }
        return reasons;
    }
}
