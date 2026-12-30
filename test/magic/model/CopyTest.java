package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.choice.MagicCardChoiceResult;
import magic.model.choice.MagicFromCardListChoice;
import magic.model.choice.MagicTargetChoice;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicActivation;
import magic.model.event.MagicBestowActivation;
import magic.model.event.MagicChainEventFactory;
import magic.model.event.MagicConditionEvent;
import magic.model.event.MagicCrewCostEvent;
import magic.model.event.MagicDiscardEvent;
import magic.model.event.MagicEvent;
import magic.model.event.MagicEventAction;
import magic.model.event.MagicExileTopLibraryEvent;
import magic.model.event.MagicMillEvent;
import magic.model.event.MagicMorphCastActivation;
import magic.model.event.MagicPayEnergyEvent;
import magic.model.event.MagicPayLifeEvent;
import magic.model.event.MagicPlayAbilityEvent;
import magic.model.event.MagicRemoveCounterEvent;
import magic.model.event.MagicRepeatedCostEvent;
import magic.model.event.MagicSacrificeEvent;
import magic.model.event.MagicSacrificePermanentEvent;
import magic.model.event.MagicStackGetChoicesEvent;
import magic.model.event.MagicTapEnchantedEvent;
import magic.model.event.MagicTapEvent;
import magic.model.event.MagicUntapEvent;
import magic.model.phase.MagicMainPhase;
import magic.model.stack.MagicCardOnStack;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicTargetNone;
import magic.test.TestGameBuilder;

/** The AI plays on copies of the game, so a copy has to continue in the same way as the original. */
public class CopyTest {

    private static final MagicEventAction NOTHING = (game, event) -> {};

    private MagicGame game;
    private MagicPlayer player;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void makeGame() {
        game = TestGameBuilder.createDuel().nextGame();
        player = game.getPlayer(0);
        game.setTurnPlayer(player);
        game.setPhase(MagicMainPhase.getFirstInstance());
    }

    private MagicCard card(final String name) {
        return new MagicCard(CardDefinitions.getCard(name), player, game.getUniqueId());
    }

    private static MagicGame copy(final MagicGame game) {
        return new MagicGame(game, game.getPlayer(0));
    }

    private static List<Class<?>> getSubclasses(final Class<?> type) throws Exception {
        final Path root = Paths.get(type.getProtectionDomain().getCodeSource().getLocation().toURI());
        final List<Class<?>> classes = new ArrayList<>();
        try (final Stream<Path> files = Files.walk(root.resolve("magic/model"))) {
            for (final Path file : files.filter(path -> path.toString().endsWith(".class")).collect(Collectors.toList())) {
                final String name = root.relativize(file).toString().replaceAll("[/\\\\]", ".").replaceAll("\\.class$", "");
                final Class<?> found = Class.forName(name, false, type.getClassLoader());
                if (found != type && type.isAssignableFrom(found)) {
                    classes.add(found);
                }
            }
        }
        return classes;
    }

    /** The copy of an event is a plain event, so all that an event is and does has to be in MagicEvent. */
    @Test
    public void eventsHaveNothingOfTheirOwn() throws Exception {
        for (final Method method : MagicEvent.class.getDeclaredMethods()) {
            final int modifiers = method.getModifiers();
            assertTrue(method + " can be overridden", method.isSynthetic() || Modifier.isStatic(modifiers) ||
                Modifier.isPrivate(modifiers) || Modifier.isFinal(modifiers));
        }
        final List<Class<?>> classes = getSubclasses(MagicEvent.class);
        assertTrue("found " + classes.size(), classes.size() > 70);
        for (final Class<?> type : classes) {
            assertEquals(type + " has fields that its copy does not have", Collections.emptyList(),
                Arrays.stream(type.getDeclaredFields())
                    .filter(field -> !Modifier.isStatic(field.getModifiers()))
                    .collect(Collectors.toList()));
        }
    }

    @Test
    public void itemsOnTheStackCanNotBeExtended() throws Exception {
        final List<Class<?>> classes = getSubclasses(MagicItemOnStack.class);
        assertEquals(3, classes.size());
        for (final Class<?> type : classes) {
            assertTrue(type.toString(), Modifier.isFinal(type.getModifiers()));
        }
    }

    @Test
    public void costsAreStillTheSameCosts() {
        final MagicPermanent bears = TestGameBuilder.createPermanent(player, "Grizzly Bears", false, 3);
        final MagicPermanent aura = TestGameBuilder.createPermanent(player, "Pacifism");
        TestGameBuilder.addToHand(player, "Forest", 2);
        TestGameBuilder.addToLibrary(player, "Forest", 3);
        game.update();
        final MagicTargetChoice creature = MagicTargetChoice.A_CREATURE_YOU_CONTROL;
        final MagicItemOnStack spell = new MagicCardOnStack(
            card("Shock"), player, new MagicPayedCost());
        final List<MagicEvent> costs = Arrays.asList(
            new MagicConditionEvent(bears, MagicCondition.CAN_TAP_CONDITION, NOTHING),
            new MagicConditionEvent(bears, MagicCondition.CAN_UNTAP_CONDITION, NOTHING),
            new MagicCrewCostEvent(bears, 3),
            new MagicCrewCostEvent(bears, 30),
            new MagicDiscardEvent(bears, player, 2),
            new MagicDiscardEvent(bears, player, 3),
            MagicDiscardEvent.Random(bears, player, 2),
            new MagicExileTopLibraryEvent(bears, 3),
            new MagicExileTopLibraryEvent(bears, 100),
            new MagicMillEvent(bears, 3),
            new MagicMillEvent(bears, 100),
            new MagicPayEnergyEvent(bears, 1),
            new MagicPayLifeEvent(bears, 2),
            new MagicPayLifeEvent(bears, 100),
            new MagicPlayAbilityEvent(bears),
            new MagicRemoveCounterEvent(bears, MagicCounterType.PlusOne, 1),
            new MagicRepeatedCostEvent(bears, creature, 1, MagicChainEventFactory.Sac),
            new MagicRepeatedCostEvent(bears, creature, 2, MagicChainEventFactory.Sac),
            new MagicRepeatedCostEvent(bears, creature, 9, MagicChainEventFactory.Sac),
            new MagicSacrificeEvent(bears),
            new MagicStackGetChoicesEvent(spell),
            new MagicTapEnchantedEvent(aura),
            new MagicTapEvent(bears),
            new MagicUntapEvent(bears)
        );
        for (final MagicEvent event : costs) {
            final String name = event.getClass().getSimpleName() + " " + event;
            game.addCostEvent(event);
            assertFalse(name, event.isCost());
            final MagicEvent cost = game.getEvents().getLast();
            assertTrue(name, cost.isCost());
            assertEquals(name, event.isSatisfied(), cost.isSatisfied());
            assertEquals(name, event.getDescription(), cost.getDescription());
            MagicGame copied = game;
            for (int i = 0; i < 3; i++) {
                copied = copy(copied);
                final MagicEvent other = copied.getEvents().getLast();
                assertTrue(name, other.isCost());
                assertEquals(name, cost.isSatisfied(), other.isSatisfied());
                assertEquals(name, cost.getStateId(), other.getStateId());
                assertEquals(name, cost.getDescription(), other.getDescription());
                assertSame(name, copied, other.getPlayer().getGame());
            }
            assertEquals(name, game.getStateId(), copied.getStateId());
        }
    }

    /** Such as when the creature to sacrifice was sacrificed for mana. */
    @Test
    public void onlyCostsHaveToBePaid() {
        final MagicPermanent forest = TestGameBuilder.createPermanent(player, "Forest");
        final MagicEvent sacrifice = new MagicSacrificePermanentEvent(forest, MagicTargetChoice.SACRIFICE_CREATURE);
        final Object[] none = {MagicTargetNone.getInstance()};
        game.addEvent(sacrifice);
        final MagicGame effect = copy(game);
        effect.executeNextEvent(none);
        assertFalse(effect.isFinished());
        game.getEvents().clear();
        game.addCostEvent(sacrifice);
        final MagicGame cost = copy(game);
        cost.executeNextEvent(none);
        assertTrue(cost.isFinished());
    }

    @Test
    public void copyUsesItsOwnGame() {
        final MagicPermanent bears = TestGameBuilder.createPermanent(player, "Grizzly Bears");
        game.addCostEvent(new MagicTapEvent(bears));
        final MagicGame copied = copy(game);
        bears.setState(MagicPermanentState.Tapped);
        assertFalse(game.getEvents().getLast().isSatisfied());
        assertTrue(copied.getEvents().getLast().isSatisfied());
    }

    @Test
    public void castIsStillCast() {
        for (final MagicPayedCost cost : new MagicPayedCost[]{MagicPayedCost.NOT_SPELL, new MagicPayedCost()}) {
            final MagicCard card = card("Grizzly Bears");
            final MagicCardOnStack spell = new MagicCardOnStack(card, player, cost);
            game.getStack().addToTop(spell);
            final MagicGame copied = copy(copy(game));
            final MagicCardOnStack other = (MagicCardOnStack)copied.getStack().getFirst();
            assertEquals(cost != MagicPayedCost.NOT_SPELL, spell.isCast());
            assertEquals(spell.isCast(), other.isCast());
            assertEquals(spell.getStateId(), other.getStateId());
        }
    }

    private MagicCardOnStack cast(final String name, final Class<?> way) {
        TestGameBuilder.addToHand(player, name, 1);
        final MagicCard card = player.getHand().get(player.getHandSize() - 1);
        for (final MagicActivation<MagicCard> activation : card.getCardDefinition().getHandActivations()) {
            if (way.isInstance(activation)) {
                game.executeEvent(activation.getEvent(card), MagicEvent.NO_CHOICE_RESULTS);
                return (MagicCardOnStack)game.getStack().getFirst();
            }
        }
        throw new AssertionError(name + " has no " + way);
    }

    private void checkSpell(final MagicCardOnStack spell) {
        game.update();
        final MagicGame copied = copy(copy(game));
        final MagicCardOnStack other = (MagicCardOnStack)copied.getStack().getFirst();
        for (final MagicType type : MagicType.values()) {
            assertEquals(type.toString(), spell.hasType(type), other.hasType(type));
        }
        for (final MagicSubType type : MagicSubType.values()) {
            assertEquals(type.toString(), spell.hasSubType(type), other.hasSubType(type));
        }
        for (final MagicColor color : MagicColor.values()) {
            assertEquals(color.toString(), spell.hasColor(color), other.hasColor(color));
        }
        for (final MagicAbility ability : MagicAbility.values()) {
            assertEquals(ability.toString(), spell.hasAbility(ability), other.hasAbility(ability));
        }
        // without the number that it only has in the real game
        assertEquals(spell.getName().replaceAll(" #\\d+$", ""), other.getName());
        assertEquals(spell.getConvertedCost(), other.getConvertedCost());
        assertEquals(spell.isFaceDown(), other.isFaceDown());
        assertSame(spell.getCardDefinition(), other.getCardDefinition());
        assertEquals(game.getStateId(), copied.getStateId());
    }

    @Test
    public void bestowedSpellIsStillAnAura() {
        TestGameBuilder.createPermanent(player, "Grizzly Bears");
        final MagicCardOnStack spell = cast("Nyxborn Eidolon", MagicBestowActivation.class);
        assertTrue(spell.hasSubType(MagicSubType.Aura));
        assertFalse(spell.hasType(MagicType.Creature));
        assertTrue(spell.hasType(MagicType.Enchantment));
        assertFalse(spell.hasSubType(MagicSubType.Spirit));
        assertTrue(spell.hasColor(MagicColor.Black));
        checkSpell(spell);
    }

    @Test
    public void faceDownSpellIsStillFaceDown() {
        final MagicCardOnStack spell = cast("Battering Craghorn", MagicMorphCastActivation.class);
        assertTrue(spell.isFaceDown());
        assertTrue(spell.getName().startsWith("Face-down"));
        assertTrue(spell.hasType(MagicType.Creature));
        assertFalse(spell.hasColor(MagicColor.Red));
        assertFalse(spell.hasSubType(MagicSubType.Goblin));
        assertEquals(0, spell.getConvertedCost());
        checkSpell(spell);
    }

    @Test
    public void choiceFromCardsIsOfTheCopy() {
        TestGameBuilder.addToLibrary(player, "Forest", 1);
        TestGameBuilder.addToLibrary(player, "Air Elemental", 1);
        final MagicCardList cards = player.getLibrary().getCardsFromTop(2);
        final MagicPermanent bears = TestGameBuilder.createPermanent(player, "Grizzly Bears");
        game.addEvent(new MagicEvent(bears, player, new MagicFromCardListChoice(cards, 1), NOTHING, "choose$"));
        final MagicGame copied = copy(game);
        final long id = copied.getStateId();
        assertEquals(game.getStateId(), id);
        for (final MagicCard card : cards) {
            card.setSeenBy(MagicCard.SEEN_BY_ALL);
        }
        assertNotEquals(game.getStateId(), id);
        assertEquals(id, copied.getStateId());

        final List<Object[]> options = copied.getNextEvent().getArtificialChoiceResults(copied);
        assertEquals(2, options.size());
        for (final Object[] option : options) {
            for (final MagicCard card : (MagicCardChoiceResult)option[0]) {
                assertSame(copied, card.getOwner().getGame());
            }
        }
    }

    /** A token has the same id as all other tokens. */
    @Test
    public void cardsAreFoundWhereverTheyAre() {
        TestGameBuilder.addToHand(player, "Shock", 1);
        TestGameBuilder.addToGraveyard(player, "Shock", 1);
        TestGameBuilder.addToExile(player, "Shock", 1);
        TestGameBuilder.addToLibrary(player, "Shock", 1);
        final MagicPermanent bears = TestGameBuilder.createPermanent(player, "Grizzly Bears");
        final MagicCard spell = card("Shock");
        game.getStack().addToTop(new MagicCardOnStack(spell, player, new MagicPayedCost()));
        for (final MagicCard card : Arrays.asList(
            player.getHand().get(0), player.getGraveyard().get(0), player.getExile().get(0),
            player.getLibrary().getCardAtTop(), bears.getCard(), spell
        )) {
            assertSame(card, game.getCard(card.getId()));
        }
        assertSame(MagicCard.NONE, game.getCard(MagicCard.createTokenCard(bears, player).getId()));
        assertSame(MagicCard.NONE, game.getCard(123456789));
    }

    /** With many ways to attack and block, as a set of creatures without a fixed order gives another block. */
    @Test
    public void sameSeedGivesTheSamePlayout() {
        for (final MagicPlayer each : game.getPlayers()) {
            TestGameBuilder.addToLibrary(each, "Forest", 20);
            TestGameBuilder.createPermanent(each, "Grizzly Bears", false, 4);
            TestGameBuilder.createPermanent(each, "Hill Giant", false, 4);
        }
        game.update();
        for (int seed = 1; seed <= 20; seed++) {
            assertEquals("seed " + seed, playout(seed), playout(seed));
        }
    }

    private List<Long> playout(final long seed) {
        final MagicRandom rng = new MagicRandom(seed);
        final MagicGame playout = copy(game);
        playout.setFastChoices(true);
        final List<Long> ids = new ArrayList<>();
        while (ids.size() < 200 && playout.advanceToNextEventWithChoice()) {
            ids.add(playout.getStateId());
            playout.executeNextEvent(playout.getNextEvent().getSimulationChoiceResult(playout, rng));
        }
        ids.add(playout.getStateId());
        return ids;
    }

    /** At each choice the game is copied, and then both make the same choice. */
    private void play(final long seed, final String... names) {
        MagicRandom.setRNGState(seed);
        makeGame();
        for (final MagicPlayer each : game.getPlayers()) {
            TestGameBuilder.addToLibrary(each, "Swamp", 20);
            for (final String land : new String[]{"Swamp", "Mountain", "Forest", "Island"}) {
                TestGameBuilder.createPermanent(each, land, false, 3);
            }
            TestGameBuilder.createPermanent(each, "Mystic Remora");
            TestGameBuilder.createPermanent(each, "Vodalian Mage", false, 2);
            for (final String name : names) {
                TestGameBuilder.addToHand(each, name, 1);
            }
        }
        game.update();
        MagicGame original = copy(game);
        final MagicRandom rng = new MagicRandom(seed);
        int choices = 0;
        while (choices < 60 && original.advanceToNextEventWithChoice()) {
            final MagicGame copied = copy(original);
            assertEquals("copy " + choices, original.getStateId(), copied.getStateId());
            final MagicGame chooser = copy(original);
            chooser.setFastChoices(true);
            final Object[] choice = chooser.getNextEvent().getSimulationChoiceResult(chooser, rng);
            final String event = original.getNextEvent().toString();
            original.executeNextEvent(original.map(choice));
            copied.executeNextEvent(copied.map(choice));
            assertEquals(event, original.getStateId(), copied.getStateId());
            final boolean isNext = original.advanceToNextEventWithChoice();
            assertEquals(event, isNext, copied.advanceToNextEventWithChoice());
            assertEquals("after " + event, original.getStateId(), copied.getStateId());
            // the next one continues from the copy, so that what is lost adds up
            original = copied;
            choices++;
        }
        assertTrue("only " + choices + " choices", choices > 10);
    }

    @Test
    public void copyContinuesAsTheOriginal() {
        for (int seed = 1; seed <= 20; seed++) {
            play(seed, "Nyxborn Eidolon", "Battering Craghorn", "Coral Trickster", "Shock");
            play(seed, "Arms Dealer", "Goblin Piker", "Mogg Fanatic", "Preferred Selection");
        }
    }
}
