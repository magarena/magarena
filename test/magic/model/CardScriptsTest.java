package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.ChangeStateAction;
import magic.model.action.CombatDamageAction;
import magic.model.action.DestroyAction;
import magic.model.action.ExileLinkAction;
import magic.model.action.SetBlockerAction;
import magic.model.action.StackResolveAction;
import magic.model.choice.MagicChoice;
import magic.model.choice.MagicPayManaCostResult;
import magic.model.event.MagicActivation;
import magic.model.event.MagicEvent;
import magic.model.event.MagicSourceActivation;
import magic.model.phase.MagicMainPhase;
import magic.model.stack.MagicCardOnStack;
import magic.model.target.MagicTarget;
import magic.model.trigger.MagicTrigger;
import magic.model.trigger.MagicTriggerType;
import magic.test.TestGameBuilder;

/** Plays cards whose script did something else than their text. */
public class CardScriptsTest {

    private MagicGame game;
    private MagicPlayer player;
    private MagicPlayer opponent;
    private Predicate<Object[]> wanted = result -> false;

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

    /** The first of the choices of the AI, or the first that is wanted if there is one. */
    private Object[] choose(final MagicEvent event) {
        final List<Object[]> results = event.getArtificialChoiceResults(game);
        for (final Object[] result : results) {
            if (wanted.test(result)) {
                return result;
            }
        }
        return results.get(0);
    }

    private void executeEvents() {
        while (game.hasNextEvent()) {
            final MagicEvent event = game.getNextEvent();
            game.executeNextEvent(event.hasChoice() ? choose(event) : MagicEvent.NO_CHOICE_RESULTS);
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

    /** X = 2, and the opponent always wants the mode. */
    private void tormentOfHailfire(final int mode) {
        TestGameBuilder.createPermanent(player, "Swamp", 4);
        wanted = result -> result[0] instanceof MagicPayManaCostResult payment ? payment.getX() == 2 : result[0].equals(mode);
        cast("Torment of Hailfire");
        assertEquals("on the stack", 1, game.getStack().size());
        resolveStack();
    }

    private void emptyHand(final MagicPlayer owner) {
        for (final MagicCard card : new MagicCardList(owner.getHand())) {
            owner.removeCardFromHand(card);
        }
    }

    @Test
    public void tormentOfHailfireDiscardsOnce() {
        emptyHand(opponent);
        TestGameBuilder.addToHand(opponent, "Forest");
        final int life = opponent.getLife();
        tormentOfHailfire(3);
        assertEquals("hand", 0, opponent.getHandSize());
        assertEquals("life", life - 3, opponent.getLife());
    }

    @Test
    public void tormentOfHailfireSacrificesOnce() {
        TestGameBuilder.createPermanent(opponent, "Grizzly Bears");
        final int life = opponent.getLife();
        tormentOfHailfire(2);
        assertEquals("permanents", 0, opponent.getPermanents().size());
        assertEquals("life", life - 3, opponent.getLife());
    }

    @Test
    public void tormentOfHailfireDiscardsTwice() {
        emptyHand(opponent);
        TestGameBuilder.addToHand(opponent, "Forest", 3);
        final int life = opponent.getLife();
        tormentOfHailfire(3);
        assertEquals("hand", 1, opponent.getHandSize());
        assertEquals("life", life, opponent.getLife());
    }

    /** The Forest is as one that was only a creature on the battlefield. */
    private MagicPermanent exiledWith(final String name) {
        final MagicPermanent source = TestGameBuilder.createPermanent(player, name);
        game.doAction(new ExileLinkAction(source, TestGameBuilder.createPermanent(player, "Forest")));
        game.doAction(new ExileLinkAction(source, TestGameBuilder.createPermanent(player, "Grizzly Bears")));
        game.update();
        return source;
    }

    private void returnsOnlyCreature(final MagicPermanent source) {
        final List<MagicActivation<MagicPermanent>> playable = playable(source);
        play(source, playable.get(playable.size() - 1));
        resolveStack();
        assertEquals("exile", 1, player.getExile().size());
        assertEquals("Forest", player.getExile().get(0).getCardDefinition().getName());
        assertEquals("Bears", 1, count(player, "Grizzly Bears"));
    }

    private static int count(final MagicPlayer controller, final String name) {
        int count = 0;
        for (final MagicPermanent permanent : controller.getPermanents()) {
            if (permanent.getCardDefinition().getName().equals(name)) {
                count++;
            }
        }
        return count;
    }

    @Test
    public void coldStorageReturnsOnlyCreatures() {
        returnsOnlyCreature(exiledWith("Cold Storage"));
    }

    @Test
    public void endlessSandsReturnsOnlyCreatures() {
        TestGameBuilder.createPermanent(player, "Mountain", 4);
        returnsOnlyCreature(exiledWith("Endless Sands"));
    }

    private boolean canCast(final String name, final boolean isAI) {
        final MagicCardDefinition definition = CardDefinitions.getCard(name);
        definition.loadAbilities();
        final MagicCard card = new MagicCard(definition, player, 100000);
        player.addCardToHand(card);
        game.update();
        final boolean canPlay = definition.getHandActivations().iterator().next().canPlay(game, player, card, isAI);
        player.removeCardFromHand(card);
        return canPlay;
    }

    /** Resolves it with a target that the AI would not choose. */
    private void blast(final String name, final int mode, final MagicTarget target) {
        final MagicCardDefinition definition = CardDefinitions.getCard(name);
        definition.loadAbilities();
        final MagicCard card = new MagicCard(definition, player, 100000);
        final MagicEvent event = definition.getCardEvent().getEvent(
            new MagicCardOnStack(card, player, new MagicPayedCost()), new MagicPayedCost());
        game.executeEvent(event, new Object[]{mode, target});
        executeEvents();
    }

    private void checkBlast(final String name, final String land, final String right, final String wrong) {
        TestGameBuilder.createPermanent(player, land);
        final MagicPermanent other = TestGameBuilder.createPermanent(opponent, wrong);
        assertTrue("any permanent", canCast(name, false));
        assertFalse("AI without a target of the color", canCast(name, true));
        blast(name, 2, other);
        assertEquals("other color", 1, count(opponent, wrong));
        final MagicPermanent target = TestGameBuilder.createPermanent(opponent, right);
        blast(name, 2, target);
        assertEquals("right color", 0, count(opponent, right));
        // the AI chooses the one of the right color by itself
        TestGameBuilder.createPermanent(opponent, right);
        cast(name);
        resolveStack();
        assertEquals("right color by AI", 0, count(opponent, right));
        assertEquals("other color by AI", 1, count(opponent, wrong));
    }

    @Test
    public void hydroblastTargetsAnyColor() {
        checkBlast("Hydroblast", "Island", "Hill Giant", "Grizzly Bears");
    }

    @Test
    public void pyroblastTargetsAnyColor() {
        checkBlast("Pyroblast", "Mountain", "Air Elemental", "Grizzly Bears");
    }

    @Test
    public void hydroblastCountersOnlyRedSpell() {
        TestGameBuilder.createPermanent(player, "Mountain");
        for (final String name : new String[]{"Ornithopter", "Raging Goblin"}) {
            cast(name);
            blast("Hydroblast", 1, game.getStack().peek());
            resolveStack();
        }
        assertEquals("not red", 1, count(player, "Ornithopter"));
        assertEquals("red", 0, count(player, "Raging Goblin"));
    }

    private MagicPermanent djinnInUpkeep(final int mode) {
        final MagicPermanent djinn = TestGameBuilder.createPermanent(opponent, "Emberwilde Djinn");
        game.update();
        wanted = result -> result[0].equals(mode);
        game.executeTrigger(MagicTriggerType.AtUpkeep, player);
        executeEvents();
        resolveStack();
        return djinn;
    }

    @Test
    public void emberwildeDjinnForLife() {
        final int life = player.getLife();
        final MagicPermanent djinn = djinnInUpkeep(2);
        assertEquals("controller", player, djinn.getController());
        assertEquals("life", life - 2, player.getLife());
    }

    @Test
    public void emberwildeDjinnForMana() {
        final MagicPermanent mountain = TestGameBuilder.createPermanent(player, "Mountain", 2);
        final int life = player.getLife();
        final MagicPermanent djinn = djinnInUpkeep(1);
        assertEquals("controller", player, djinn.getController());
        assertEquals("life", life, player.getLife());
        assertTrue("tapped", mountain.isTapped());
    }

    @Test
    public void emberwildeDjinnForNothing() {
        TestGameBuilder.createPermanent(player, "Mountain", 2);
        final int life = player.getLife();
        final MagicPermanent djinn = djinnInUpkeep(3);
        assertEquals("controller", opponent, djinn.getController());
        assertEquals("life", life, player.getLife());
    }

    /** Neither the mana nor the life. */
    @Test
    public void emberwildeDjinnThatCanNotBePaid() {
        player.setLife(1);
        assertEquals("controller", opponent, djinnInUpkeep(2).getController());
        assertEquals("life", 1, player.getLife());
    }

    /** The Knight has first strike, so both parts of the damage are tested. */
    private MagicPermanent[] blockedGiant() {
        final MagicPermanent giant = TestGameBuilder.createPermanent(player, "Hill Giant");
        final MagicPermanent bears = TestGameBuilder.createPermanent(opponent, "Grizzly Bears");
        final MagicPermanent knight = TestGameBuilder.createPermanent(opponent, "White Knight");
        game.doAction(ChangeStateAction.Set(giant, MagicPermanentState.Attacking));
        game.doAction(new SetBlockerAction(giant, bears, knight));
        game.update();
        return new MagicPermanent[]{giant, bears, knight};
    }

    private void checkCombatDamage(final MagicPermanent[] creatures, final int... damage) {
        game.doAction(new CombatDamageAction(player, opponent, true));
        game.doAction(new CombatDamageAction(player, opponent, false));
        for (int i = 0; i < damage.length; i++) {
            assertEquals(creatures[i].getName(), damage[i], creatures[i].getDamage());
        }
    }

    @Test
    public void combatWithoutFeint() {
        checkCombatDamage(blockedGiant(), 4, 2, 1);
    }

    @Test
    public void feintPreventsDamageOfAttackerAndBlockers() {
        TestGameBuilder.createPermanent(player, "Mountain");
        final MagicPermanent[] creatures = blockedGiant();
        wanted = result -> result[0] == creatures[0];
        cast("Feint");
        resolveStack();
        assertTrue("Bears tapped", creatures[1].isTapped());
        assertTrue("Knight tapped", creatures[2].isTapped());
        checkCombatDamage(creatures, 0, 0, 0);
    }

    /** There is no mana, and the player always wants to cast the card. */
    private void snapcasterMage(final String name) {
        CardDefinitions.getCard(name).loadAbilities();
        TestGameBuilder.addToGraveyard(player, name);
        final MagicPermanent mage = TestGameBuilder.createPermanent(player, "Snapcaster Mage");
        game.update();
        wanted = result -> MagicChoice.isYesChoice(result[0]);
        for (final MagicTrigger<MagicPayedCost> trigger : mage.getComeIntoPlayTriggers()) {
            game.executeTrigger(trigger, mage, mage, MagicPayedCost.NOT_SPELL);
        }
        executeEvents();
        resolveStack();
    }

    @Test
    public void snapcasterMageNotForCardWithoutManaCost() {
        TestGameBuilder.addToLibrary(player, "Forest", 3);
        final int handSize = player.getHandSize();
        snapcasterMage("Ancestral Vision");
        assertEquals("drawn", handSize, player.getHandSize());
        assertEquals("graveyard", 1, player.getGraveyard().size());
    }

    /** Is a mana cost. */
    @Test
    public void snapcasterMageForZero() {
        snapcasterMage("Pact of the Titan");
        assertEquals("graveyard", 0, player.getGraveyard().size());
        assertEquals("exile", 1, player.getExile().size());
    }

    @Test
    public void snapcasterMageForMana() {
        TestGameBuilder.createPermanent(player, "Mountain");
        final int life = opponent.getLife();
        snapcasterMage("Lava Spike");
        assertEquals("life", life - 3, opponent.getLife());
        assertEquals("exile", 1, player.getExile().size());
    }

    /** Only the ability that scavenges, the other one needs another creature. */
    private MagicPermanent varolzWith(final String name) {
        TestGameBuilder.addToGraveyard(player, name);
        final MagicPermanent varolz = TestGameBuilder.createPermanent(player, "Varolz, the Scar-Striped");
        game.update();
        return varolz;
    }

    @Test
    public void varolzNotForCardWithoutManaCost() {
        assertEquals(0, playable(varolzWith("Dryad Arbor")).size());
    }

    /** Is a mana cost. */
    @Test
    public void varolzForZero() {
        assertEquals(1, playable(varolzWith("Memnite")).size());
    }

    @Test
    public void varolzForMana() {
        final MagicPermanent varolz = varolzWith("Grizzly Bears");
        assertEquals("no mana", 0, playable(varolz).size());
        TestGameBuilder.createPermanent(player, "Forest", 2);
        play(varolz, playable(varolz).get(0));
        resolveStack();
        assertEquals("exile", 1, player.getExile().size());
        assertEquals("counters", 2, plusOne(varolz));
    }
}
