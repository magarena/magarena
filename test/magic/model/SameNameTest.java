package magic.model;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.ChangeStateAction;
import magic.model.event.MagicEvent;
import magic.model.event.MagicEventAction;
import magic.model.event.MagicPermanentActivation;
import magic.model.stack.MagicCardOnStack;
import magic.model.trigger.MagicTrigger;
import magic.test.TestGameBuilder;

/**
 * What is face down has no name, so it does not have the same name as anything else. An effect on "target creature and all
 * others with the same name" is still for the target. The same in the real game and in one of the AI.
 */
@RunWith(Parameterized.class)
public class SameNameTest {

    private static final List<String> ON_CREATURES = Arrays.asList(
        "Bile Blight", "Declaration in Stone", "Detention Sphere", "Echoing Courage", "Echoing Decay", "Echoing Truth",
        "Homing Lightning", "Izzet Staticaster", "Maelstrom Pulse", "Sever the Bloodline"
    );

    @Parameters(name = "artificial {0}")
    public static Collection<Object[]> games() {
        return Arrays.asList(new Object[] {false}, new Object[] {true});
    }

    private final boolean isArtificial;
    private MagicGame game;
    private MagicPlayer player;
    private MagicPlayer opponent;

    public SameNameTest(final boolean aIsArtificial) {
        isArtificial = aIsArtificial;
    }

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    private void newGame() {
        game = TestGameBuilder.createDuel().nextGame();
        game.setArtificial(isArtificial);
        player = game.getPlayer(0);
        opponent = game.getPlayer(1);
    }

    private MagicPermanent put(final MagicPlayer controller, final String name, final boolean isFaceDown) {
        final MagicPermanent permanent = TestGameBuilder.createPermanent(controller, name);
        if (isFaceDown) {
            game.doAction(ChangeStateAction.Set(permanent, MagicPermanentState.FaceDown));
        }
        game.update();
        return permanent;
    }

    private MagicEvent getEvent(final String name) {
        final MagicCardDefinition definition = CardDefinitions.getCard(name);
        if (definition.isSpell()) {
            final MagicCard card = new MagicCard(definition, player, 1);
            return new MagicCardOnStack(card, player, MagicPayedCost.NO_COST).getEvent();
        }
        final MagicPermanent source = put(player, name, false);
        // the effect is run here, not also by its own trigger
        game.getEvents().clear();
        game.getStack().removeAllItems();
        return source.getComeIntoPlayTriggers().isEmpty() ?
            ((MagicPermanentActivation)definition.getActivations().iterator().next()).getPermanentEvent(source, MagicPayedCost.NO_COST) :
            source.getComeIntoPlayTriggers().iterator().next().executeTrigger(game, source, MagicPayedCost.NO_COST);
    }

    private void execute(final MagicEvent event, final MagicPermanent target) {
        game.addEvent(event);
        for (final Object[] results : event.getArtificialChoiceResults(game)) {
            if (Arrays.asList(results).contains(target)) {
                game.executeNextEvent(results);
                while (game.hasNextEvent()) {
                    final MagicEvent next = game.getNextEvent();
                    game.executeNextEvent(next.hasChoice() ?
                        next.getArtificialChoiceResults(game).iterator().next() : MagicEvent.NO_CHOICE_RESULTS);
                }
                game.update();
                return;
            }
        }
        throw new AssertionError(target + " is not an option of " + event);
    }

    /** The places in the list of those that left, or have damage or another toughness. */
    private static Set<Integer> getAffected(final List<MagicPermanent> permanents, final Runnable effect) {
        final int[] before = permanents.stream().mapToInt(MagicPermanent::getToughness).toArray();
        effect.run();
        final Set<Integer> affected = new TreeSet<>();
        for (int i = 0; i < before.length; i++) {
            final MagicPermanent permanent = permanents.get(i);
            if (permanent.isInvalid() || permanent.getDamage() > 0 || permanent.getToughness() != before[i]) {
                affected.add(i);
            }
        }
        return affected;
    }

    /** Two that are face up, two that are face down, all of the same card, and another card. */
    private List<MagicPermanent> putCreatures(final MagicPlayer controller) {
        return Arrays.asList(
            put(controller, "Hill Giant", false), put(controller, "Hill Giant", false),
            put(controller, "Hill Giant", true), put(controller, "Hill Giant", true),
            put(controller, "Grizzly Bears", false)
        );
    }

    private void checkTarget(final String name, final int target, final Integer... expected) {
        newGame();
        final List<MagicPermanent> creatures = putCreatures(opponent);
        final MagicEvent event = getEvent(name);
        assertEquals(name, new TreeSet<>(Arrays.asList(expected)), getAffected(creatures, () -> execute(event, creatures.get(target))));
    }

    @Test
    public void targetIsFaceDown() {
        for (final String name : ON_CREATURES) {
            checkTarget(name, 2, 2);
        }
    }

    @Test
    public void targetIsFaceUp() {
        for (final String name : ON_CREATURES) {
            checkTarget(name, 0, 0, 1);
        }
    }

    /** These can not be face down. */
    @Test
    public void otherTypes() {
        final String[][] effects = {
            {"Echoing Calm", "Glorious Anthem"}, {"Echoing Ruin", "Mox Ruby"}, {"Wake of Destruction", "Forest"}
        };
        for (final String[] effect : effects) {
            newGame();
            final List<MagicPermanent> permanents = Arrays.asList(
                put(opponent, effect[1], false), put(opponent, effect[1], false), put(opponent, "Mountain", false)
            );
            final MagicEvent event = getEvent(effect[0]);
            assertEquals(effect[0], new TreeSet<>(Arrays.asList(0, 1)), getAffected(permanents, () -> execute(event, permanents.get(0))));
        }
    }

    @Test
    public void sameNameAsSource() {
        for (final boolean isFaceDown : new boolean[] {false, true}) {
            newGame();
            final MagicEvent event = getEvent("Cylian Sunsinger");
            final MagicPermanent source = event.getPermanent();
            final List<MagicPermanent> creatures = Arrays.asList(
                source, put(opponent, "Cylian Sunsinger", false), put(opponent, "Cylian Sunsinger", true), put(player, "Hill Giant", false)
            );
            if (isFaceDown) {
                game.doAction(ChangeStateAction.Set(source, MagicPermanentState.FaceDown));
                game.update();
            }
            final Set<Integer> affected = getAffected(creatures, () -> {
                game.executeEvent(event, MagicEvent.NO_CHOICE_RESULTS);
                game.update();
            });
            assertEquals(new TreeSet<>(isFaceDown ? Arrays.asList(0) : Arrays.asList(0, 1)), affected);
        }
    }

    /** Only those with a name are destroyed. */
    @Test
    public void eyeOfSingularity() {
        newGame();
        final List<MagicPermanent> creatures = putCreatures(opponent);
        final MagicEvent event = getEvent("Eye of Singularity");
        final Set<Integer> affected = getAffected(creatures, () -> {
            game.executeEvent(event, MagicEvent.NO_CHOICE_RESULTS);
            game.update();
        });
        assertEquals(new TreeSet<>(Arrays.asList(0, 1)), affected);
    }

    @Test
    public void eightArtifactsWithSameName() {
        for (final int amount : new int[] {6, 7}) {
            newGame();
            final MagicPermanent artifact = put(player, "Mox Ruby", false);
            for (int i = 1; i < amount; i++) {
                put(player, "Mox Ruby", false);
            }
            put(player, "Mox Jet", false);
            put(opponent, "Mox Ruby", false);
            final MagicPermanent source = TestGameBuilder.createPermanent(player, "Mechanized Production");
            final MagicTrigger<?> trigger = source.getCardDefinition().getTriggers().iterator().next();
            game.executeEvent(new MagicEvent(source, artifact, (MagicEventAction)trigger, ""), MagicEvent.NO_CHOICE_RESULTS);
            while (game.hasNextEvent()) {
                game.executeNextEvent();
            }
            game.update();
            assertEquals(amount + " and a new one", amount == 7, game.getLosingPlayer() == opponent);
        }
    }
}
