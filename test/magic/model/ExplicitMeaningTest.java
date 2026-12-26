package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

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

    @Test
    public void refusesOtherIfCardIsNotOneOfThem() {
        final String others = "is read as other than SN";
        assertRefused("Enchantment", "Aura", "Other creatures you control get -1/-1.", others);
        assertRefused("Enchantment", "Aura", "Enchanted creature gets +1/+1 for each other creature you control.", others);
        assertRefused("Creature", "Treefolk", "Other Forests you control have indestructible.", others);
        assertRefused("Land", "", "Whenever a Mountain enters the battlefield under your control, " +
            "if you control five or more other Mountains, you gain 1 life.", others);
        try {
            CardProperty.LOAD_EFFECT.setProperty(
                card("Instant", ""), "SN deals 3 damage to target creature.~Other creatures you control get +1/+1 until end of turn."
            );
            fail("is not refused");
        } catch (final ScriptParseException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().contains(others));
        }

        assertLoaded("Creature", "Treefolk", "Other Treefolk and Forests you control have indestructible.");
        assertLoaded("Creature", "Elf", "Other creatures you control get +1/+1.");
        assertLoaded("Enchantment", "Aura", "Creatures you control other than enchanted creature get -1/-1.");
        assertLoaded("Enchantment", "Aura", "Enchanted creature gets +2/+2 for each other enchantment on the battlefield.");
        // is about what has the ability
        assertLoaded("Enchantment", "Aura",
            "Enchanted creature has \"Whenever SN attacks, other creatures you control get +1/+1 until end of turn.\"");
    }

    @Test
    public void refusesToMoveDeadPermanentFromBattlefield() {
        final String dead = "SN is not on the battlefield";
        assertRefused("Creature", "Elf", "When SN dies, exile SN.", dead);
        assertRefused("Creature", "Elf", "When SN dies, return SN to its owner's hand.", dead);
        assertRefused("Creature", "Elf", "When SN dies, draw a card.~Exile SN.", dead);
        assertLoaded("Creature", "Elf", "When SN dies, exile SN from the graveyard.");
        assertLoaded("Creature", "Elf", "When SN enters the battlefield, exile SN.");
        assertLoaded("Creature", "Elf", "Whenever another creature dies, exile SN.");
    }

    @Test
    public void refusesToGiveStaticAbility() {
        assertRefused("Creature", "Sliver", "All Slivers have \"SN gets +1/+1 as long as you control a Swamp.\"", "static ability");
        assertLoaded("Creature", "Sliver", "All Slivers have \"{B}: Regenerate this permanent.\"");

        final String bonus = "\"SN gets +1/+1 as long as you control a Swamp.\"";
        for (final String effect : new String[]{
            "target creature gains " + bonus + " until end of turn.",
            "until end of turn, target creature gains " + bonus,
            "target creature gets +1/+1 and gains " + bonus + " until end of turn.",
            "SN becomes a 1/1 Elf creature with " + bonus + " until end of turn."
        }) {
            assertRefused("Creature", "Elf", "{T}: " + effect, "static ability");
            assertLoaded("Creature", "Elf", "{T}: " + effect.replace(bonus, "\"{B}: Regenerate this permanent.\""));
        }
        // an emblem can have it
        assertLoaded("Creature", "Elf", "{T}: You get an emblem with \"Creatures you control get +1/+1.\"");
    }

    @Test
    public void refusesItIfEventIsAboutSomethingElse() {
        final String self = "is read as SN";
        assertRefused("Creature", "Dwarf", "Whenever a land with a mine counter on it becomes tapped, destroy it.", self);
        assertRefused("Enchantment", "Aura", "When enchanted creature is turned face up, destroy it. It can't be regenerated.", self);
        assertRefused("Creature", "Vampire", "Whenever you cast a Vampire creature spell, it gains bloodthirst 3.", self);
        assertRefused("Enchantment", "", "Whenever a creature enters the battlefield under your control, " +
            "that creature deals damage equal to its power to target creature or player.", self);

        assertLoaded("Creature", "Dwarf", "Whenever a land with a mine counter on it becomes tapped, destroy that land.");
        assertLoaded("Enchantment", "Aura", "When enchanted creature is turned face up, destroy that creature. It can't be regenerated.");
        assertLoaded("Creature", "Elf", "When SN becomes blocked, it gets +1/+1 until end of turn.");
        assertLoaded("Creature", "Elf", "At the beginning of your upkeep, sacrifice it.");
    }

    @Test
    public void refusesReferenceThatTriggerDoesNotKnow() {
        assertRefused("Creature", "Horror", "When SN leaves the battlefield, that player gains 3 life.", "RN has to be a player");
        assertRefused("Enchantment", "", "Whenever you cast a noncreature spell, counter that spell.", "RN has to be a spell");
        assertRefused("Creature", "Elf", "Whenever an opponent casts a spell, destroy that creature.", "RN has to be a permanent");

        assertLoaded("Creature", "Elf", "Whenever an opponent casts a spell, that player loses 1 life.");
        assertLoaded("Creature", "Elf", "Whenever another creature dies, that creature's controller loses 1 life.");
        assertLoaded("Creature", "Elf", "Whenever SN deals combat damage to a player, that player discards a card.");
        assertLoaded("Creature", "Elf", "Whenever SN deals combat damage to a creature, destroy that creature.");
    }

    @Test
    public void refusesXThatTriggerDoesNotKnow() {
        final String unknown = "X is not known";
        assertRefused("Creature", "Insect", "When SN is turned face up, all creatures get -X/-X until end of turn.", unknown);
        assertRefused("Creature", "Goblin", "When SN is turned face up, create X 1/1 red Goblin creature tokens.", unknown);
        assertRefused("Creature", "Human", "Whenever you cast a spell that targets SN, you may pay {X}. If you do, put X +1/+1 counters on SN.", unknown);
        assertRefused("Creature", "Devil", "When SN enters the battlefield, you may pay {X}. If you do, " +
            "target creature gets +X/+0 until end of turn.", "not as this payment");

        assertLoaded("Creature", "Elf", "When SN enters the battlefield, draw X cards.");
        assertLoaded("Creature", "Elf", "Whenever SN attacks, you gain X life, where X is the number of creatures you control.");
    }

    @Test
    public void refusesCountersOfCardInGivenAbility() {
        assertRefused("Enchantment", "Aura", "Enchanted creature has \"{T}: This creature deals X damage to target creature, " +
            "where X is the number of arrow counters on SN.\"", "counters on SN");
        assertLoaded("Enchantment", "Aura", "Enchanted creature has \"Whenever this creature is dealt damage, put a +1/+1 counter on SN.\"");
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

    private static MagicCardDefinition card(final String type, final String subType) {
        final MagicCardDefinition card = new MagicCardDefinition();
        card.setName("Card");
        card.setDistinctName("Card");
        CardProperty.TYPE.setProperty(card, type);
        if (!subType.isEmpty()) {
            CardProperty.SUBTYPE.setProperty(card, subType);
        }
        return card;
    }

    private static void assertLoaded(final String type, final String subType, final String ability) {
        CardProperty.LOAD_ABILITY.setProperty(card(type, subType), ability);
    }

    private static void assertRefused(final String type, final String subType, final String ability, final String reason) {
        try {
            assertLoaded(type, subType, ability);
        } catch (final ScriptParseException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().contains(reason));
            return;
        }
        fail("is not refused: " + ability);
    }
}
