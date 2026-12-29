package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.codehaus.groovy.runtime.ConversionHandler;
import org.junit.Test;

import groovy.lang.Closure;
import groovy.lang.MetaClass;
import groovy.lang.Reference;
import groovy.lang.Script;
import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.AddStaticAction;
import magic.model.action.AddTriggerAction;
import magic.model.action.AttachAction;
import magic.model.action.ChangeCountersAction;
import magic.model.action.ChangeLifeAction;
import magic.model.action.ChangePlayerStateAction;
import magic.model.action.ChangeStateAction;
import magic.model.action.ExileLinkAction;
import magic.model.action.LoseGameAction;
import magic.model.action.MagicAction;
import magic.model.action.MoveCardAction;
import magic.model.action.PlayCardFromStackAction;
import magic.model.action.RemoveFromPlayAction;
import magic.model.action.SacrificeAction;
import magic.model.action.SetBlockerAction;
import magic.model.action.StackResolveAction;
import magic.model.choice.MagicChoice;
import magic.model.choice.MagicMayChoice;
import magic.model.choice.MagicFromCardListChoice;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicActivation;
import magic.model.event.MagicCardAbilityActivation;
import magic.model.event.MagicEvent;
import magic.model.event.MagicEventAction;
import magic.model.event.MagicHandCastActivation;
import magic.model.event.MagicManaActivation;
import magic.model.event.MagicMorphActivation;
import magic.model.event.MagicPayManaCostEvent;
import magic.model.event.MagicPermanentActivation;
import magic.model.event.MagicPlayAuraEvent;
import magic.model.event.MagicSuspendActivation;
import magic.model.mstatic.MagicLayer;
import magic.model.mstatic.MagicPermanentStatic;
import magic.model.mstatic.MagicStatic;
import magic.model.stack.MagicCardOnStack;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;
import magic.model.trigger.MagicCounterChangeTriggerData;
import magic.model.trigger.MagicLifeChangeTriggerData;
import magic.model.trigger.AtEndOfTurnTrigger;
import magic.model.trigger.AtUpkeepTrigger;
import magic.model.trigger.CantBlockTrigger;
import magic.model.trigger.MagicPermanentTrigger;
import magic.model.trigger.MagicPermanentTriggerMap;
import magic.model.trigger.MagicTrigger;
import magic.model.trigger.MagicTriggerType;
import magic.test.TestGameBuilder;
import magic.utility.MagicSystem;

/**
 * Makes the effects of all cards and runs them, to check that the AI can find states it has seen before by their id:
 * <ul>
 * <li>An effect has the same id if it is made again, also if the cards and permanents have other internal ids.</li>
 * <li>Two copies of a game have the same id after the same steps, of which one has other internal ids.</li>
 * <li>Effects of a card with the same id keep the same values, as otherwise the AI takes one for the other.</li>
 * <li>An effect does not keep an object of the game, as it is then not the one in the copy that the AI plays.</li>
 * <li>An effect does not throw an exception if it can happen in a game.</li>
 * <li>A game is as it was before if an effect is undone, as the minimax AI does.</li>
 * <li>Two copies of a game have the same options in the same order, as the AI remembers an option by its position.</li>
 * <li>Asking a trigger if it accepts something does not change the game, and has the same answer in a copy of it.</li>
 * </ul>
 * Triggers are also given what they do not accept, so that more of them make an effect. An exception is then not a problem.
 * What has no effect, or only one that never ran to its end, is listed as not checked.
 * <p>
 * This is not one of the tests of "java Build.java test" as it keeps most of the computer busy. Run it with
 * "java Build.java test-cards". It uses several processes, as there is one game at a time in each. Set their number with
 * -Dprocesses=N.
 */
public class AllCardsStateIdCheck {

    private static final int HEAP_IN_MB = 1500;
    private static final int MINUTES = 20;
    private static final int MAX_STEPS = 100;
    private static final int MAX_DEPTH = 9;
    private static final int BOARDS = 3;
    private static final long SEED = 77;
    /** Is added to all internal ids. No multiple of a round number, as a part of an id can be shown. */
    private static final long OTHER_IDS = 1_000_000_007L;

    private static final String PROBLEM = "PROBLEM ";
    private static final String MADE = "MADE ";
    private static final String ASKED = "ASKED ";
    private static final String STUBBED = "STUBBED ";
    private static final String DIRECT = "DIRECT ";
    private static final String COST_OF = "cost of ";
    private static final String STOPPED = "STOPPED ";
    private static final String NOT_MADE = "NOT MADE ";
    /** From what is known the least about to the most. */
    private static final List<String> OUTCOMES = Arrays.asList(NOT_MADE, STOPPED, STUBBED, DIRECT, MADE, ASKED);
    private static final String SEPARATOR = "|";
    private static final String DONE = "DONE ";
    private static final String REMEMBERS = "REMEMBERS ";

    // counts that a process reports
    private static final int CARDS = 0;
    private static final int TOTAL = 1;
    private static final int EFFECTS = 2;

    /** Of these it is not of interest that they differ, or it is seen in what they are made of. */
    private static final Set<String> NOT_COMPARED = new HashSet<>(Arrays.asList(
        "keys", "stateId", "time", "actions", "delayedActions", "undoPoints", "logBook", "logMessageBuilder", "startTimeMilli",
        "duel", "gameplay", "players", "scorePlayer", "currGame", "permanents", "score", "fastMana", "artificial", "builderCost",
        "activationPriority", "cachedController", "firstController", "blockedName", "appliedStatics", "turnPlayer", "losingPlayer"
    ));

    /** These only answer yes or no and do not have an effect. */
    private static final Set<MagicTriggerType> ONLY_ACCEPT = EnumSet.of(
        MagicTriggerType.Protection, MagicTriggerType.CannotBeBlocked, MagicTriggerType.CantBlock
    );

    private final Set<String> problems = new TreeSet<>();
    private final Map<String, String> keptById = new HashMap<>();
    private final Map<String, String> outcomes = new TreeMap<>();
    /** Have an effect that stays and is about one card, of which it needs the internal id, that is the same during a game. */
    private final Set<String> remembering = new TreeSet<>();
    /** Conditions of the trigger that is checked are true. */
    private boolean isStubbed;
    private final Set<Long> ran = new HashSet<>();
    private final int[] counts = new int[3];

    private MagicGame game;
    private MagicPlayer player;
    private MagicPlayer opponent;
    private MagicPermanent giant;
    private MagicPermanent opponentsGiant;
    private MagicPayedCost payedCost;
    private long nextId;
    /** Cards and spells that triggers are given, which are not always in the game. */
    private final List<Object> given = new ArrayList<>();
    /** What the ids were before, of those that were changed the last time. */
    private final Map<Long, Long> firstIds = new HashMap<>();

    @Test
    public void allCards() throws Exception {
        final int processes = getNumberOfProcesses();
        final List<Process> running = new ArrayList<>();
        final List<File> outputs = new ArrayList<>();
        final Set<String> found = new TreeSet<>();
        final int[] sum = new int[3];
        final Map<String, Integer> tried = new HashMap<>();
        final Map<String, Set<String>> gaps = new TreeMap<>();
        final Set<String> remembers = new TreeSet<>();
        try {
            for (int i = 0; i < processes; i++) {
                final File output = File.createTempFile("cards", ".txt");
                output.deleteOnExit();
                outputs.add(output);
                running.add(new ProcessBuilder(
                    System.getProperty("java.home") + File.separator + "bin" + File.separator + "java",
                    "-Xmx" + HEAP_IN_MB + "m",
                    "-XX:+UseSerialGC",
                    "-Djava.awt.headless=true",
                    "-Dfile.encoding=UTF-8",
                    "-cp", System.getProperty("java.class.path"),
                    AllCardsStateIdCheck.class.getName(), Integer.toString(i), Integer.toString(processes)
                ).redirectErrorStream(true).redirectOutput(output).start());
            }
            for (int i = 0; i < processes; i++) {
                assertTrue("process " + i + " takes too long", running.get(i).waitFor(MINUTES, TimeUnit.MINUTES));
                final List<String> lines = Files.readAllLines(outputs.get(i).toPath(), StandardCharsets.UTF_8);
                final String last = lines.isEmpty() ? "" : lines.get(lines.size() - 1);
                assertTrue(
                    "process " + i + " failed: " + lines.subList(Math.max(0, lines.size() - 20), lines.size()),
                    running.get(i).exitValue() == 0 && last.startsWith(DONE)
                );
                final String[] done = last.substring(DONE.length()).split(" ");
                for (int j = 0; j < sum.length; j++) {
                    sum[j] = j == TOTAL ? Integer.parseInt(done[j]) : sum[j] + Integer.parseInt(done[j]);
                }
                for (final String line : lines) {
                    for (final String outcome : OUTCOMES) {
                        if (line.startsWith(outcome)) {
                            tried.merge(outcome, 1, Integer::sum);
                        }
                    }
                    if (line.startsWith(NOT_MADE) || line.startsWith(STOPPED)) {
                        final String[] parts = line.split("[" + SEPARATOR + "]");
                        gaps.computeIfAbsent(parts[0], key -> new TreeSet<>()).add(parts[1]);
                    }
                }
                lines.stream().filter(it -> it.startsWith(REMEMBERS)).forEach(it -> remembers.add(it.substring(REMEMBERS.length())));
                lines.stream().filter(it -> it.startsWith(PROBLEM)).forEach(it -> found.add(it.substring(PROBLEM.length())));
            }
        } finally {
            running.forEach(Process::destroyForcibly);
        }
        System.out.println(sum[CARDS] + " cards, " + sum[EFFECTS] + " effects");
        System.out.println(
            tried.get(MADE) + " abilities, costs and spells have an effect that was run, " + tried.get(DIRECT) +
            " change something directly. Conditions of " + tried.getOrDefault(STUBBED, 0) + " were made true to run it. " +
            tried.getOrDefault(ASKED, 0) + " only answer yes or no. Not checked are " + tried.getOrDefault(NOT_MADE, 0) + " of which no effect was made and " +
            tried.getOrDefault(STOPPED, 0) + " of which it was only made or stopped as it was run:"
        );
        gaps.forEach((kind, names) -> System.out.println(kind + " (" + names.size() + "): " + String.join("; ", names)));
        System.out.println(
            "Remember a card by its internal id, so these are only compared with the same ids (" +
            remembers.size() + "): " + String.join("; ", remembers)
        );
        assertEquals("cards", sum[TOTAL], sum[CARDS]);
        assertTrue("too few effects: " + sum[EFFECTS], sum[EFFECTS] > 50 * sum[CARDS]);
        assertTrue(found.size() + " problems:\n" + String.join("\n", found), found.isEmpty());
    }

    /** Each kind of problem is found if it is there. */
    @Test
    public void findsProblems() {
        load();
        newBoard(0);

        final MagicEventAction nothing = (aGame, event) -> {};
        check("fine", "", () -> made(MagicChoice.NONE, nothing));
        assertProblems("");

        for (final int life : new int[] {3, 6}) {
            inspect("hidden", made(MagicChoice.NONE, new SetLife(life)));
        }
        assertProblems("hidden: has the same id but keeps 3,none, and 6,none,");

        final MagicPermanent permanent = giant;
        inspect("object", made(MagicChoice.NONE, (aGame, event) -> permanent.getName()));
        assertProblems("object: the action keeps a MagicPermanent of the game");

        // a function is only made again if it captures something
        final int amount = player.getLife() / 2;
        check("function", "", () -> made(MagicChoice.NONE, (aGame, event) -> aGame.doAction(new ChangeLifeAction(event.getPlayer(), amount))));
        assertProblems(" function: has another id if made again, by its action\n" +
            " function: has another id in a copy of the game after the same steps, by game.events");

        check("internal id", "", () -> made(new MagicMayChoice("Sacrifice " + giant.getId() + "?"), nothing));
        assertProblems(" internal id: has another id if made again, by its choice\n" +
            " internal id: has another id in a copy of the game after the same steps, by game.events");

        // is only found as the order of the ids is another one
        check("order of ids", "", () -> made(MagicChoice.NONE, (aGame, event) -> {
            final MagicPermanent first = Collections.min(event.getPlayer().getPermanents(), Comparator.comparing(MagicPermanent::getId));
            aGame.doAction(new ChangeLifeAction(event.getPlayer(), first.getCardDefinition().getIndex() + 1));
        }));
        assertProblems(" order of ids: has another id in a copy of the game after the same steps, by player.life, player.lifeGainThisTurn");

        // an effect that stays can only be about one card by its id
        check("remembering", "", () -> made(MagicChoice.NONE, (aGame, event) ->
            aGame.doAction(new AddTriggerAction(
                AtEndOfTurnTrigger.returnFromGraveyard(event.getSource(), event.getPlayer(), event.getPermanent().getCard())
            ))
        ));
        assertProblems("");
        assertEquals(Collections.singleton(" remembering"), remembering);

        // but not about one permanent
        check("chosen", "", () -> made(MagicChoice.NONE, (aGame, event) ->
            aGame.doAction(new AddStaticAction(event.getPermanent(), event.getPermanent(), MagicStatic.AsLongAsCond(1, 1, MagicCondition.NONE)))
        ));
        assertProblems("");
        check("remembering permanent", "", () -> made(MagicChoice.NONE, (aGame, event) ->
            aGame.doAction(new AddStaticAction(new RememberingStatic(event.getPermanent().getId())))
        ));
        assertProblems(" remembering permanent: has another id in a copy of the game after the same steps, by game.statics");
        assertEquals(Collections.singleton(" remembering"), remembering);

        check("copy", "", () -> made(MagicChoice.NONE, (aGame, event) -> aGame.doAction(new ChangeLifeAction(event.getPlayer(), System.identityHashCode(aGame)))));
        assertProblems(" copy: has another id in a copy of the game after the same steps, by player.life, player.lifeGainThisTurn");

        check("undo", "", () -> made(MagicChoice.NONE, new SetLife(5)));
        assertProblems(" undo: is not undone, by player.life");

        check("options", "", () -> made(new ChangingChoice(), nothing));
        assertFalse(problems.isEmpty());
        problems.forEach(it -> assertTrue(it, it.startsWith(" options: has other options in a copy of the game, ")));
        problems.clear();

        checkTriggers("asked", Collections.singletonList(new ChangingTrigger()), giant, () -> giant);
        assertProblems(
            "asked 0 CantBlock: changes the game as it is asked\n" +
            "asked 0 CantBlock: does not accept the same in a copy of the game"
        );

        final MagicEventAction stops = (aGame, event) -> {
            throw new IllegalStateException("planted");
        };
        check("stops", "", () -> made(MagicChoice.NONE, stops));
        assertEquals(1, problems.size());
        assertTrue(problems.iterator().next().startsWith(" stops: stops with java.lang.IllegalStateException: planted at "));
        assertEquals(STOPPED, outcomes.get("stops" + SEPARATOR));
        problems.clear();

        // a condition that is never true hides a fault, unless it is stubbed
        final AtUpkeepTrigger hiding = (AtUpkeepTrigger)((List<?>)StubbedConditions.getShell().evaluate(
            "[new AtUpkeepTrigger() {\n" +
            "    @Override\n" +
            "    public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPlayer upkeepPlayer) {\n" +
            "        return upkeepPlayer.getLibrary().size() >= 200 ? new MagicEvent(permanent, this, \"PN wins.\") : MagicEvent.NONE;\n" +
            "    }\n" +
            "    @Override\n" +
            "    public void executeEvent(final MagicGame game, final MagicEvent event) {\n" +
            "        if (event.getPlayer().getLibrary().size() >= 200) {\n" +
            "            game.doAction(new ChangeLifeAction(event.getPlayer(), System.identityHashCode(game)));\n" +
            "        }\n" +
            "    }\n" +
            "}]"
        )).get(0);
        checkTriggers("condition", Collections.singletonList(hiding), giant, () -> player);
        assertProblems("condition 0 AtUpkeep: has another id in a copy of the game after the same steps, by player.life, player.lifeGainThisTurn");
        assertEquals(MagicEvent.NONE, hiding.executeTrigger(game, giant, player));

        // it is not a problem if it can not happen in a game, but it is still not checked
        check("impossible", "", () -> made(MagicChoice.NONE, stops), Collections::emptyList, false);
        assertProblems("");
        assertEquals(STOPPED, outcomes.get("impossible" + SEPARATOR));
    }

    /** Gains life each time it is asked, which also changes its answer. */
    private static final class ChangingTrigger extends CantBlockTrigger {
        @Override
        public boolean accept(final MagicPermanent source, final MagicPermanent other) {
            source.getController().setLife(source.getController().getLife() + 1);
            return source.getController().getLife() % 2 == 0;
        }

        @Override
        public MagicEvent executeTrigger(final MagicGame aGame, final MagicPermanent source, final MagicPermanent other) {
            return MagicEvent.NONE;
        }
    }

    /** Keeps the id of a permanent. */
    private static final class RememberingStatic extends MagicStatic {
        private final long id;

        RememberingStatic(final long aId) {
            super(MagicLayer.Game);
            id = aId;
        }
    }

    /** Has other options each time. */
    private static final class ChangingChoice extends MagicMayChoice {
        private static int made;

        ChangingChoice() {
            super("choose");
        }

        @Override
        public List<Object[]> getArtificialChoiceResults(final MagicGame aGame, final MagicEvent event) {
            made++;
            return Collections.singletonList(new Object[] {made});
        }
    }

    /** Its hash code does not have the value that it keeps. */
    private static final class SetLife implements MagicEventAction {
        private final int life;

        SetLife(final int aLife) {
            life = aLife;
        }

        @Override
        public void executeEvent(final MagicGame aGame, final MagicEvent event) {
            event.getPlayer().setLife(life);
        }

        @Override
        public int hashCode() {
            return 7;
        }
    }

    private void assertProblems(final String expected) {
        assertEquals(expected, String.join("\n", problems));
        problems.clear();
    }

    private MagicEvent made(final MagicChoice choice, final MagicEventAction action) {
        return new MagicEvent(giant, player, choice, MagicEvent.NO_REF, action, "Test.");
    }

    private static int getNumberOfProcesses() {
        final long memoryInMb = ((com.sun.management.OperatingSystemMXBean)ManagementFactory.getOperatingSystemMXBean())
            .getTotalMemorySize() >> 20;
        final long fitting = Math.min(Runtime.getRuntime().availableProcessors() * 3 / 4, memoryInMb / 2 / HEAP_IN_MB);
        return Integer.getInteger("processes", (int)Math.max(1, fitting));
    }

    private static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
        StubbedConditions.addToScripts();
        MagicSystem.loadPlayable.run();
    }

    /** Checks each card of which the position divided by the number of processes has this remainder. */
    public static void main(final String[] args) {
        load();
        final int first = Integer.parseInt(args[0]);
        final int processes = Integer.parseInt(args[1]);
        final List<MagicCardDefinition> cards = new ArrayList<>(CardDefinitions.getAllPlayableCardDefs());
        cards.sort(Comparator.comparing(MagicCardDefinition::getDistinctName));

        final AllCardsStateIdCheck check = new AllCardsStateIdCheck();
        check.counts[TOTAL] = cards.size();
        for (int i = first; i < cards.size(); i += processes) {
            for (int board = 0; board < BOARDS; board++) {
                check.newBoard(board);
                check.checkCard(cards.get(i), board);
            }
            check.keptById.clear();
            check.counts[CARDS]++;
        }
        check.outcomes.forEach((name, outcome) -> System.out.println(outcome + name));
        check.remembering.forEach(name -> System.out.println(REMEMBERS + name));
        for (final String problem : check.problems) {
            System.out.println(PROBLEM + problem.replace('\n', ' '));
        }
        System.out.println(DONE + check.counts[CARDS] + " " + check.counts[TOTAL] + " " + check.counts[EFFECTS]);
        System.out.flush();
        // the user interface could have started threads
        Runtime.getRuntime().halt(0);
    }

    /**
     * With something to pay with and to choose from. The first one is of a quiet turn, the second one has combat, kicked
     * spells and counters and the third one has an empty hand, a full graveyard and artifacts after a creature died.
     */
    private void newBoard(final int board) {
        ran.clear();
        given.clear();
        nextId = 5000;
        game = TestGameBuilder.createDuel().nextGame();
        player = game.getPlayer(0);
        opponent = game.getPlayer(1);
        giant = fill(player, board);
        opponentsGiant = fill(opponent, board);
        payedCost = new MagicPayedCost();
        if (board == 1) {
            payedCost.setKicker(1);
            // with X
            game.setFastMana(true);
            final List<Object[]> payments = new MagicPayManaCostEvent(giant, player, "{X}").getArtificialChoiceResults(game);
            payedCost.set(payments.get(payments.size() - 1)[0]);
            game.setFastMana(false);
        } else if (board == 2) {
            game.setCreatureDiedThisTurn(true);
        }
        settle();
    }

    private MagicPermanent fill(final MagicPlayer owner, final int board) {
        owner.setLife(board == 0 ? 20 : board == 1 ? 13 : 5);
        TestGameBuilder.addToLibrary(owner, "Forest", 20);
        // equal lands are one option to pay with, so that these are not as slow as ones for any color
        for (final String land : new String[] {"Plains", "Island", "Swamp", "Mountain", "Forest"}) {
            for (int i = 0; i < 3; i++) {
                put(owner, CardDefinitions.getCard(land));
            }
        }
        final MagicPermanent creature = put(owner, CardDefinitions.getCard("Hill Giant"));
        put(owner, CardDefinitions.getCard("Llanowar Elves"));
        put(owner, CardDefinitions.getCard("Glorious Anthem"));
        // has all creature types
        put(owner, CardDefinitions.getCard("Woodland Changeling"));
        // has all colors and is an artifact
        put(owner, CardDefinitions.getCard("Transguild Courier"));
        put(owner, CardDefinitions.getCard("Wastes"));
        put(owner, CardDefinitions.getCard("Snow-Covered Forest"));
        game.doAction(new AttachAction(put(owner, CardDefinitions.getCard("Bonesplitter")), creature));
        if (board != 2) {
            TestGameBuilder.addToHand(owner, "Hill Giant");
            // is Arcane
            TestGameBuilder.addToHand(owner, "Lava Spike");
            TestGameBuilder.addToHand(owner, "Lightning Bolt");
        }
        TestGameBuilder.addToGraveyard(owner, "Hill Giant");
        TestGameBuilder.addToGraveyard(owner, "Forest");
        TestGameBuilder.addToGraveyard(owner, "Lightning Bolt");
        if (board == 1) {
            game.doAction(new ChangeCountersAction(owner, creature, MagicCounterType.PlusOne, 3));
            put(owner, CardDefinitions.getCard("Hill Giant"));
            TestGameBuilder.addToHand(owner, "Island");
            owner.setSpellsCastLastTurn(2);
            owner.incSpellsCast();
            owner.incSpellsCast();
        } else if (board == 0) {
            owner.incDrawnCards();
        } else {
            for (final String name : new String[] {"Hill Giant", "Llanowar Elves", "Bitterblossom", "Darksteel Relic", "Ancestral Recall"}) {
                TestGameBuilder.addToGraveyard(owner, name);
            }
            put(owner, CardDefinitions.getCard("Darksteel Relic"));
            put(owner, CardDefinitions.getCard("Ornithopter"));
            owner.changeLifeLossThisTurn(4);
            owner.changeLifeGainThisTurn(4);
            owner.incCreaturesAttacked();
        }
        return creature;
    }

    private MagicPermanent put(final MagicPlayer owner, final MagicCardDefinition definition) {
        final MagicCard card = new MagicCard(definition, owner, nextId++);
        final MagicPermanent made = new MagicPermanent(nextId++, card, owner);
        game.doAction(new PlayCardFromStackAction(new MagicCardOnStack(card, owner, MagicPayedCost.NOT_SPELL), getEnchanted(definition, card)) {
            @Override
            protected MagicPermanent createPermanent(final MagicGame aGame) {
                return made;
            }
        });
        game.getEvents().clear();
        return made;
    }

    private MagicCard newCard(final MagicCardDefinition definition, final MagicPlayer owner) {
        final MagicCard card = new MagicCard(definition, owner, nextId++);
        given.add(card);
        return card;
    }

    private void settle() {
        game.update();
        game.getEvents().clear();
        game.getStack().removeAllItems();
        game.getPendingTriggers().clear();
    }

    private void checkCard(final MagicCardDefinition definition, final int board) {
        final String name = definition.getDistinctName();
        final MagicCard card = newCard(definition, player);
        final MagicCardOnStack cardOnStack = getChosen(new MagicCardOnStack(card, player, payedCost));
        checkTriggers(name, definition.getSpellIsCastTriggers(), MagicPermanent.NONE, () -> cardOnStack);
        checkTriggers(name, definition.getCycleTriggers(), MagicPermanent.NONE, () -> card);
        checkTriggers(name, definition.getDrawnTriggers(), MagicPermanent.NONE, () -> card);
        checkTriggers(name, definition.getPutIntoGraveyardTriggers(), MagicPermanent.NONE,
            () -> new MoveCardAction(card, MagicLocationType.OwnersHand, MagicLocationType.Graveyard),
            () -> new MoveCardAction(card, MagicLocationType.OwnersLibrary, MagicLocationType.Graveyard),
            () -> new MoveCardAction(card, MagicLocationType.Battlefield, MagicLocationType.Graveyard)
        );
        player.addCardToHand(card);
        checkCardAbilities("hand ability", name, definition.getHandActivations(), card);
        final MagicCard cardInGraveyard = newCard(definition, player);
        player.getGraveyard().addToTop(cardInGraveyard);
        checkCardAbilities("graveyard ability", name, definition.getGraveyardActivations(), cardInGraveyard);
        if (definition.isSpell()) {
            // is also checked as it is cast, unless it can not be cast from the hand
            check("spell", name, () -> cardOnStack.getEvent(), Collections::emptyList, false);
            if (outcomes.get("hand ability" + SEPARATOR + name + " 0").equals(MADE)) {
                setOutcome("spell", name, MADE);
            }
            return;
        }

        final MagicPermanent permanent;
        try {
            permanent = put(player, definition);
            if (permanent.isEquipment()) {
                game.doAction(new AttachAction(permanent, giant));
            }
            if (board == 1) {
                final MagicPermanent attacker = permanent.isCreature() ? permanent : giant;
                attacker.setState(MagicPermanentState.Attacking);
                for (final MagicPermanent blocker : new ArrayList<>(opponent.getPermanents())) {
                    if (blocker.getName().equals(opponentsGiant.getName())) {
                        game.doAction(new SetBlockerAction(attacker, blocker));
                    }
                }
                game.doAction(new ChangePlayerStateAction(opponent, MagicPlayerState.WasDealtDamage));
                for (final MagicCounterType type : new MagicCounterType[] {
                    MagicCounterType.PlusOne, MagicCounterType.Age, MagicCounterType.Charge, MagicCounterType.Time
                }) {
                    permanent.changeCounters(type, 2);
                }
            }
            settle();
        } catch (final RuntimeException ex) {
            problems.add(name + ": can not be put onto the battlefield, " + getCause(ex));
            return;
        }

        if (board == 2) {
            permanent.setState(MagicPermanentState.Tapped);
            game.doAction(new ExileLinkAction(permanent, newCard(CardDefinitions.getCard("Hill Giant"), player), MagicLocationType.OwnersHand));
        } else {
            permanent.clearState(MagicPermanentState.Tapped);
        }
        // is chosen again as it enters
        final MagicPlayer chosen = permanent.getChosenPlayer();
        permanent.setChosenPlayer(MagicPlayer.NONE);
        checkTriggers(name, definition.getETBTriggers().toList(), permanent, () -> payedCost);
        permanent.setChosenPlayer(chosen);
        checkTriggers(name, permanent.getTriggers().toList(), permanent, getData(permanent));

        permanent.clearState(MagicPermanentState.Tapped);
        checkAbilities("ability", name, permanent.getActivations().toList(), permanent);
        int index = 0;
        for (final MagicManaActivation activation : permanent.getManaActivations()) {
            checkCosts("mana ability", name + " " + index++, () -> activation.getCostEvent(permanent));
        }
    }

    /** A spell or trigger that is on the stack in a game has already chosen. */
    private MagicCardOnStack getChosen(final MagicCardOnStack spell) {
        given.add(spell);
        if (spell.hasChoice()) {
            final List<Object[]> options = spell.getEvent().getArtificialChoiceResults(game);
            if (!options.isEmpty()) {
                spell.setChoiceResults(options.get(0));
            }
        }
        return spell;
    }

    @SuppressWarnings("unchecked")
    private MagicPermanent getEnchanted(final MagicCardDefinition definition, final MagicCard card) {
        if (!definition.isAura()) {
            return MagicPermanent.NONE;
        }
        final MagicTargetFilter<MagicTarget> filter = ((MagicPlayAuraEvent)definition.getCardEvent())
            .getTargetChoice().getTargetFilter();
        return Stream.concat(Stream.of(giant), player.getPermanents().stream())
            .filter(it -> filter.accept(card, player, it))
            .findFirst()
            .orElse(MagicPermanent.NONE);
    }

    /** What the triggers of permanents are given. It is made each time, as a trigger can change it. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private Supplier<Object>[] getData(final MagicPermanent permanent) {
        final List<Supplier<Object>> all = new ArrayList<>();
        for (final MagicPlayer owner : new MagicPlayer[] {player, opponent}) {
            final MagicPermanent creature = owner == player ? giant : opponentsGiant;
            all.add(() -> owner);
            all.add(() -> new ChangeLifeAction(owner, 2));
            all.add(() -> new ChangeLifeAction(owner, -2));
            all.add(() -> new LoseGameAction(owner));
            all.add(() -> new MagicLifeChangeTriggerData(owner, 2));
            final Set<String> names = new HashSet<>();
            for (final MagicPermanent each : owner.getPermanents()) {
                if (names.add(each.getName())) {
                    all.add(() -> each);
                }
            }
            for (final String name : new String[] {
                "Hill Giant", "Lightning Bolt", "Glorious Anthem", "Forest", "Woodland Changeling", "Transguild Courier"
            }) {
                final MagicCard card = newCard(CardDefinitions.getCard(name), owner);
                final MagicCardOnStack spell = getChosen(new MagicCardOnStack(card, owner, MagicPayedCost.NO_COST));
                all.add(() -> card);
                all.add(() -> spell);
                for (final MagicPermanent target : new MagicPermanent[] {permanent, giant, opponentsGiant}) {
                    final MagicCardOnStack withTarget = new MagicCardOnStack(card, owner, MagicPayedCost.NO_COST);
                    withTarget.setChoiceResults(new Object[] {target});
                    given.add(withTarget);
                    all.add(() -> withTarget);
                }
                all.add(() -> new MoveCardAction(card, MagicLocationType.OwnersHand, MagicLocationType.Graveyard));
                all.add(() -> new MoveCardAction(card, MagicLocationType.OwnersLibrary, MagicLocationType.Graveyard));
            }
            for (final MagicPermanent each : new MagicPermanent[] {permanent, creature}) {
                all.add(() -> new MoveCardAction(each, MagicLocationType.Graveyard));
                all.add(() -> new MoveCardAction(each, MagicLocationType.Exile));
                all.add(() -> new RemoveFromPlayAction(each, MagicLocationType.Graveyard));
                all.add(() -> new RemoveFromPlayAction(each, MagicLocationType.Exile));
                all.add(() -> new SacrificeAction(each));
                all.add(() -> new ChangeCountersAction(owner, each, MagicCounterType.PlusOne, 1));
                all.add(() -> new ChangeCountersAction(owner, each, MagicCounterType.MinusOne, 1));
                all.add(() -> new MagicCounterChangeTriggerData(owner, each, MagicCounterType.PlusOne, 1));
                all.add(() -> new MagicCounterChangeTriggerData(owner, each, MagicCounterType.MinusOne, 1));
                for (final MagicPermanentState state : MagicPermanentState.values()) {
                    all.add(() -> ChangeStateAction.Set(each, state));
                }
                for (final MagicTarget target : new MagicTarget[] {player, opponent, giant, opponentsGiant, permanent}) {
                    all.add(() -> getDamage(MagicDamage.Combat(each, target, 2)));
                    all.add(() -> getDamage(new MagicDamage(each, target, 2)));
                }
            }
        }
        return all.toArray(new Supplier[0]);
    }

    private static MagicDamage getDamage(final MagicDamage damage) {
        damage.setDealtAmount(damage.getAmount());
        return damage;
    }

    @SafeVarargs
    @SuppressWarnings({"unchecked", "rawtypes"})
    private final void checkTriggers(
        final String name, final Collection<? extends MagicTrigger<?>> triggers, final MagicPermanent permanent, final Supplier<Object>... data
    ) {
        int index = 0;
        for (final MagicTrigger trigger : new ArrayList<MagicTrigger>(triggers)) {
            final Class<?> type = getDataType(trigger);
            final String id = name + " " + index++;
            checkAccept(trigger, id, type, permanent, data);
            if (ONLY_ACCEPT.contains(trigger.getType())) {
                setOutcome(trigger.getType().name(), id, ASKED);
                continue;
            }
            isTried(trigger.getType().name(), id);
            checkTrigger(trigger, id, type, permanent, data);
            if (outcomes.get(trigger.getType().name() + SEPARATOR + id).equals(NOT_MADE)) {
                isStubbed = true;
                StubbedConditions.during(trigger, () -> checkTrigger(trigger, id, type, permanent, data));
                isStubbed = false;
            }
        }
    }

    /** Each trigger is asked if it accepts something, which must not change anything and has the same answer in a copy. */
    @SafeVarargs
    @SuppressWarnings("rawtypes")
    private final void checkAccept(
        final MagicTrigger trigger, final String id, final Class<?> type, final MagicPermanent permanent, final Supplier<Object>... data
    ) {
        final String name = id + " " + trigger.getType().name();
        final long before = getUpdatedId(game);
        MagicGame copy = null;
        for (final Supplier<Object> each : data) {
            final Object given = each.get();
            if (!type.isInstance(given)) {
                continue;
            }
            try {
                final boolean isAccepted = isAccepted(trigger, permanent, given);
                if (permanent.isValid() && (given instanceof MagicPermanent || given instanceof MagicPlayer)) {
                    copy = copy == null ? new MagicGame(game, player) : copy;
                    if (isAccepted != isAccepted(trigger, permanent.map(copy), ((MagicMappable<?>)given).map(copy))) {
                        problems.add(name + ": does not accept the same in a copy of the game");
                    }
                }
            } catch (final RuntimeException ex) {
                problems.add(name + ": can not be asked if it accepts " + type.getSimpleName() + ", " + getCause(ex));
            }
        }
        if (before != getUpdatedId(game)) {
            problems.add(name + ": changes the game as it is asked");
        }
        for (final String kept : new Kept(trigger).objects) {
            problems.add(name + ": the trigger keeps a " + kept + " of the game");
        }
    }

    @SafeVarargs
    @SuppressWarnings({"unchecked", "rawtypes"})
    private final void checkTrigger(
        final MagicTrigger trigger, final String id, final Class<?> type, final MagicPermanent permanent, final Supplier<Object>... data
    ) {
        for (final Supplier<Object> each : data) {
            if (type.isInstance(each.get())) {
                check(
                    trigger.getType().name(), id, () -> trigger.executeTrigger(game, permanent, each.get()),
                    Collections::emptyList, !isStubbed && isAccepted(trigger, permanent, each.get())
                );
                final Object given = each.get();
                checkDirect(trigger.getType().name(), id, () -> trigger.executeTrigger(game, permanent, given), given);
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean isAccepted(final MagicTrigger trigger, final MagicPermanent permanent, final Object given) {
        return trigger.accept(permanent, given);
    }

    /** The T of its MagicTrigger<T>. */
    private static Class<?> getDataType(final MagicTrigger<?> trigger) {
        Class<?> type = trigger.getClass();
        while (type.getSuperclass() != MagicTrigger.class) {
            type = type.getSuperclass();
        }
        return (Class<?>)((ParameterizedType)type.getGenericSuperclass()).getActualTypeArguments()[0];
    }

    private void checkAbilities(
        final String kind, final String name, final Collection<MagicActivation<MagicPermanent>> activations, final MagicPermanent permanent
    ) {
        int index = 0;
        for (final MagicActivation<MagicPermanent> each : new ArrayList<>(activations)) {
            final MagicPermanentActivation activation = (MagicPermanentActivation)each;
            final String id = name + " " + index++;
            // is turned face up without making an effect
            if (!(activation instanceof MagicMorphActivation)) {
                check(kind, id, () -> activation.getPermanentEvent(permanent, MagicPayedCost.NO_COST), Collections::emptyList, false);
            }
            checkUse(kind, id, () -> activation.getEvent(permanent), () -> activation.getCostEvent(permanent));
            checkCosts(kind, id, () -> activation.getCostEvent(permanent));
        }
    }

    private void checkCardAbilities(
        final String kind, final String name, final Collection<MagicActivation<MagicCard>> activations, final MagicCard card
    ) {
        int index = 0;
        for (final MagicActivation<MagicCard> each : activations) {
            final MagicHandCastActivation activation = (MagicHandCastActivation)each;
            final String id = name + " " + index++;
            // is exiled without making an effect
            if (!(activation instanceof MagicSuspendActivation)) {
                check(kind, id, () -> activation instanceof MagicCardAbilityActivation ?
                    ((MagicCardAbilityActivation)activation).getCardEvent(card, MagicPayedCost.NO_COST) :
                    activation.getEvent(new MagicCardOnStack(card, activation, MagicPayedCost.NO_COST), MagicPayedCost.NO_COST),
                    Collections::emptyList, false
                );
            }
            checkUse(kind, id, () -> activation.getEvent(card), () -> activation.getCostEvent(card));
            checkCosts(kind, id, () -> activation.getCostEvent(card));
        }
    }

    /** With its costs, first those without a choice as in a game. */
    private void checkUse(
        final String kind, final String name, final Supplier<MagicEvent> use, final Supplier<Iterable<? extends MagicEvent>> costs
    ) {
        final Supplier<List<MagicEvent>> payable = () -> getAll(costs).stream()
            .filter(AllCardsStateIdCheck::isPayable)
            .sorted(Comparator.comparing(MagicEvent::hasChoice))
            .map(MagicEvent::asCost)
            .collect(Collectors.toList());
        check(kind, name, use, payable, payable.get().size() == getAll(costs).size());
    }

    private static boolean isPayable(final MagicEvent cost) {
        return cost.getManaChoiceResultIndex() >= 0 || cost.isSatisfied();
    }

    private void checkCosts(final String kind, final String name, final Supplier<Iterable<? extends MagicEvent>> costs) {
        for (int i = 0; i < getAll(costs).size(); i++) {
            final int index = i;
            check(
                COST_OF + kind, name + " cost " + i, () -> getAll(costs).get(index),
                Collections::emptyList, isPayable(getAll(costs).get(index))
            );
        }
    }

    private static List<MagicEvent> getAll(final Supplier<Iterable<? extends MagicEvent>> costs) {
        final List<MagicEvent> all = new ArrayList<>();
        costs.get().forEach(all::add);
        return all;
    }

    /** Changes the game or what it is given, instead of making an effect. */
    private void checkDirect(final String kind, final String card, final Runnable execute, final Object given) {
        if (outcomes.get(kind + SEPARATOR + card).equals(NOT_MADE)) {
            final long before = getUpdatedId(game);
            final String valuesBefore = getGivenValues(given);
            try {
                execute.run();
            } catch (final RuntimeException ex) {
                return;
            }
            if (before != getUpdatedId(game) || !valuesBefore.equals(getGivenValues(given))) {
                setOutcome(kind, card, DIRECT);
            }
        }
    }

    private static String getGivenValues(final Object given) {
        // also changes who or what it is about, such as another target of damage
        final int objects = given instanceof MagicDamage || given instanceof MagicAction ? ValueHash.of(given) : 0;
        return new Kept(given).values.toString() + objects;
    }

    private void isTried(final String kind, final String card) {
        setOutcome(kind, card, NOT_MADE);
    }

    /** Keeps the best one, as it is enough if one way to do it is checked. */
    private void setOutcome(final String kind, final String card, final String found) {
        final String outcome = isStubbed && (found == DIRECT || found == MADE) ? STUBBED : found;
        outcomes.merge(kind + SEPARATOR + card, outcome, (a, b) -> OUTCOMES.indexOf(a) > OUTCOMES.indexOf(b) ? a : b);
    }

    private void check(final String kind, final String card, final Supplier<MagicEvent> maker) {
        check(kind, card, maker, Collections::emptyList, true);
    }

    /**
     * @param costs are paid before
     * @param isPossible in a game, so that it must not throw an exception
     */
    private void check(
        final String kind, final String card, final Supplier<MagicEvent> maker, final Supplier<List<MagicEvent>> costs, final boolean isPossible
    ) {
        isTried(kind, card);
        final String name = card + " " + kind;
        final long firstId = nextId;
        game.snapshot();
        try {
            final long before = getUpdatedId(game);
            final long time = (long)get(game, "time");
            final MagicEvent event = make(maker);
            if (event == null || !event.isValid()) {
                if (before != getUpdatedId(game)) {
                    setOutcome(kind, card, DIRECT);
                }
                return;
            }
            setOutcome(kind, card, STOPPED);
            inspect(name, event);

            final boolean hasRun = ran.contains(event.getStateId());
            // as in simulations of the AI, mana does not have to be there and there is one way to pay
            final boolean isFastMana = !kind.startsWith(COST_OF) || !event.isSatisfied();
            final MagicGame one = hasRun ? null : getCopy(costs.get(), event, isFastMana);

            // some triggers change the game as they are made, such as by a counter for cumulative upkeep
            game.restore();
            game.snapshot();
            final boolean isSameGame = before == getUpdatedId(game);
            nextId = firstId;
            final MagicGame other;
            try (OtherIds ids = new OtherIds(time, name.hashCode())) {
                final MagicEvent again = make(maker);
                if (isSameGame && event.getStateId() != again.getStateId()) {
                    problems.add(name + ": has another id if made again, by its " + getDifference(event, again));
                }
                other = hasRun ? null : getCopy(costs.get(), again, isFastMana);
            }

            if (hasRun) {
                setOutcome(kind, card, MADE);
                return;
            }
            boolean isRun = false;
            for (final boolean isFirstOption : new boolean[] {true, false}) {
                isRun |= run(name, one, isSameGame ? other : one, isFastMana, isFirstOption);
            }
            if (isRun) {
                ran.add(event.getStateId());
                setOutcome(kind, card, MADE);
            }
        } catch (final StackOverflowError ex) {
            // a trigger that always happens can be its own cause
            if (!isStubbed) {
                problems.add(name + ": has something that has itself, so its id can not be made");
            }
        } catch (final RuntimeException ex) {
            if (isPossible) {
                problems.add(name + ": stops with " + getCause(ex));
            }
        } finally {
            // some change the game as they are made, which must not add up
            game.restore();
        }
    }

    private static String getCause(final Throwable thrown) {
        Throwable cause = thrown;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        final StackTraceElement[] trace = cause.getStackTrace();
        return cause + " at " + Arrays.asList(trace).subList(0, Math.min(6, trace.length));
    }

    /** A permanent has its earlier id until the update. */
    private static long getUpdatedId(final MagicGame aGame) {
        aGame.update();
        return aGame.getStateId();
    }

    private static MagicEvent make(final Supplier<MagicEvent> maker) {
        MagicRandom.setRNGState(SEED);
        return maker.get();
    }

    /** A copy of the game in which the costs and then the event are next. */
    private MagicGame getCopy(final List<MagicEvent> costs, final MagicEvent event, final boolean isFastMana) {
        final List<MagicEvent> queued = new ArrayList<>(game.getEvents());
        game.getEvents().clear();
        game.resetPayedCost();
        costs.forEach(game.getEvents()::add);
        game.getEvents().add(event);
        final MagicGame copy = new MagicGame(game, player);
        copy.setFastMana(isFastMana);
        game.getEvents().clear();
        game.getEvents().addAll(queued);
        return copy;
    }

    private static MagicGame getCopy(final MagicGame aGame, final boolean isFastMana) {
        final MagicGame copy = new MagicGame(aGame, aGame.getPlayer(0));
        copy.setFastMana(isFastMana);
        return copy;
    }

    /** @return is at the end, not stopped by a choice without options or by too many steps */
    private boolean run(
        final String name, final MagicGame first, final MagicGame second, final boolean isFastMana, final boolean isFirstOption
    ) {
        final int before = remembering.size();
        final boolean isKnown = remembering.contains(name);
        final boolean isAtEnd = !isKnown && runOnce(name, first, second, isFastMana, isFirstOption);
        return isKnown || before != remembering.size() ? runOnce(name, first, first, isFastMana, isFirstOption) : isAtEnd;
    }

    private boolean runOnce(
        final String name, final MagicGame first, final MagicGame second, final boolean isFastMana, final boolean isFirstOption
    ) {
        final MagicGame one = getCopy(first, isFastMana);
        final MagicGame other = getCopy(second, isFastMana);
        final long before = getUpdatedId(one);
        // as updating can use up ids for new permanents
        other.update();
        one.snapshot();
        final boolean isAtEnd = runBoth(name, one, other, isFirstOption);
        one.restore();
        if (before != getUpdatedId(one)) {
            final MagicGame unchanged = getCopy(first, isFastMana);
            unchanged.update();
            problems.add(name + ": is not undone, by " + getDifference(unchanged, one));
        }
        return isAtEnd;
    }

    private boolean runBoth(final String name, final MagicGame one, final MagicGame other, final boolean isFirstOption) {
        for (int i = 0; i < MAX_STEPS; i++) {
            next(one);
            next(other);
            if (one.getStateId() != other.getStateId() && isRemembering(other)) {
                remembering.add(name);
                return false;
            }
            if (one.getStateId() != other.getStateId()) {
                problems.add(name + ": has another id in a copy of the game after the same steps, by " + getDifference(one, other));
                return false;
            }
            if (!one.hasNextEvent()) {
                return true;
            }
            inspect(name, one.getNextEvent());
            final List<Object[]> options = getOptions(one);
            final List<Object[]> otherOptions = getOptions(other);
            final String asText = getText(options);
            if (!asText.equals(getText(otherOptions))) {
                problems.add(name + ": has other options in a copy of the game, " + asText + " and " + getText(otherOptions));
                return false;
            }
            if (options.isEmpty()) {
                return false;
            }
            final int index = isFirstOption ? 0 : options.size() - 1;
            execute(one, options.get(index));
            execute(other, otherOptions.get(index));
        }
        return false;
    }

    private static List<Object[]> getOptions(final MagicGame aGame) {
        final MagicEvent event = aGame.getNextEvent();
        return event.hasChoice() ?
            event.getArtificialChoiceResults(aGame) :
            Collections.singletonList(MagicEvent.NO_CHOICE_RESULTS);
    }

    /** Has the state id of each, as the AI remembers an option by its position, so it has to be equivalent in the same state. */
    private static String getText(final List<Object[]> options) {
        final StringBuilder text = new StringBuilder();
        for (final Object[] option : options) {
            text.append('[');
            for (final Object part : option) {
                final long id = MagicObjectImpl.getStateId(part);
                // the text of what has no id of its own
                text.append(id == System.identityHashCode(part) ? part.getClass().getSimpleName() + part : Long.toString(id));
                text.append(',');
            }
            text.append(']');
        }
        return text.toString();
    }

    private static void next(final MagicGame aGame) {
        if (!aGame.hasNextEvent() && aGame.getStack().isEmpty() && !aGame.getPendingTriggers().isEmpty()) {
            aGame.checkStatePutTriggers();
        }
        if (!aGame.hasNextEvent() && !aGame.getStack().isEmpty()) {
            aGame.doAction(new StackResolveAction());
        }
        aGame.update();
    }

    /** False if there is nothing that can be chosen. */
    private static void execute(final MagicGame aGame, final Object[] option) {
        MagicRandom.setRNGState(SEED);
        aGame.executeNextEvent(option);
    }


    /** Looks for what an effect keeps but is not in its id, and for objects of the game. */
    private void inspect(final String name, final MagicEvent event) {
        if (!event.isValid()) {
            return;
        }
        counts[EFFECTS]++;
        final MagicEventAction action = (MagicEventAction)get(event, "action");
        final Kept keptByAction = new Kept(action);
        final Kept keptByChoice = new Kept(event.getChoice());
        final Kept keptByRef = new Kept(getOther(event.getRef()));
        addObjects(name, "action", keptByAction);
        addObjects(name, "choice", keptByChoice);
        addObjects(name, "reference", keptByRef);

        // not of the source and player, as these are of the board
        final String id = String.join("|",
            name,
            Integer.toString(event.getChoice().hashCode()),
            Integer.toString(action.hashCode()),
            Integer.toString(getTextId(event)),
            Long.toString(MagicObjectImpl.getStateId(event.getRef()))
        );
        final String values = keptByAction.values.toString() + keptByChoice.values;
        final String earlier = keptById.putIfAbsent(id, values);
        if (earlier != null && !earlier.equals(values)) {
            problems.add(name + ": has the same id but keeps " + earlier + " and " + values);
        }
    }

    private void addObjects(final String name, final String part, final Kept kept) {
        for (final String object : kept.objects) {
            problems.add(name + ": the " + part + " keeps a " + object + " of the game");
        }
    }

    /** What is not mapped to the copy of the game. */
    private static List<Object> getOther(final Object ref) {
        if (ref instanceof MagicTuple) {
            final List<Object> all = new ArrayList<>();
            for (final Object each : (Object[])get(ref, "tuple")) {
                all.addAll(getOther(each));
            }
            return all;
        }
        final boolean isMapped = ref == null || ref instanceof MagicCopyable || ref instanceof MagicMappable || ref instanceof Collection;
        return isMapped ? Collections.emptyList() : Collections.singletonList(ref);
    }

    /** The fields of the game, its players and permanents that have another value. */
    private String getDifference(final MagicGame one, final MagicGame other) {
        final Map<String, String> values = getValues(one);
        final Map<String, String> otherValues = getValues(other);
        final Set<String> names = new TreeSet<>(values.keySet());
        names.addAll(otherValues.keySet());
        return names.stream()
            .filter(it -> !Objects.equals(values.get(it), otherValues.get(it)))
            .map(it -> it.replaceAll("#.*?[.]", "."))
            .distinct()
            .collect(Collectors.joining(", "));
    }

    private Map<String, String> getValues(final MagicGame aGame) {
        final Map<String, String> values = new TreeMap<>();
        addValues(values, "game", aGame);
        for (final MagicPlayer each : aGame.getPlayers()) {
            addValues(values, "player#" + each.getIndex(), each);
            for (final MagicPermanent permanent : each.getPermanents()) {
                addValues(values, "permanent#" + getFirstId(permanent.getId()), permanent);
            }
        }
        return values;
    }

    private static void addValues(final Map<String, String> values, final String name, final Object object) {
        for (final Field field : Kept.FIELDS.get(object.getClass())) {
            if (NOT_COMPARED.contains(field.getName()) || field.getName().equals("id")) {
                continue;
            }
            try {
                final Object value = field.get(object);
                values.put(name + "." + field.getName(), String.valueOf(getStateIdOr(value)));
            } catch (final ReflectiveOperationException ex) {
                throw new AssertionError(ex);
            }
        }
    }

    private static Object getStateIdOr(final Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof MagicPowerToughness) {
            return value.toString();
        }
        for (Class<?> type = value.getClass(); type != null; type = type.getSuperclass()) {
            try {
                final Method method = type.getDeclaredMethod("getStateId");
                method.setAccessible(true);
                return method.invoke(value);
            } catch (final NoSuchMethodException ex) {
                continue;
            } catch (final ReflectiveOperationException | RuntimeException ex) {
                break;
            }
        }
        return value.hashCode();
    }


    private static String getDifference(final MagicEvent event, final MagicEvent other) {
        final List<String> parts = new ArrayList<>();
        if (event.getChoice().hashCode() != other.getChoice().hashCode()) {
            parts.add("choice");
        }
        for (final String part : new String[] {"action", "targetPicker"}) {
            if (get(event, part).hashCode() != get(other, part).hashCode()) {
                parts.add(part);
            }
        }
        if (getTextId(event) != getTextId(other)) {
            parts.add("sourceDescription");
        }
        if (MagicObjectImpl.getStateId(event.getRef()) != MagicObjectImpl.getStateId(other.getRef())) {
            parts.add("reference");
        }
        return parts.isEmpty() ? "source or player" : String.join(", ", parts);
    }

    private static int getTextId(final MagicEvent event) {
        return MagicMessage.getHashCode((String)get(event, "sourceDescription"));
    }

    private static Object get(final Object object, final String name) {
        try {
            final Class<?> type = object instanceof MagicEvent ? MagicEvent.class : object.getClass();
            final Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(object);
        } catch (final ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    /**
     * For the game with other ids, as there no other number is that large. Not if it is the id of a permanent, as these are
     * not the same if the game is reached in another way. They are chosen in MagicPermanentStatic and MagicPermanentTrigger.
     */
    private static boolean isRemembering(final MagicGame aGame) {
        final Set<Long> ids = new HashSet<>();
        for (final MagicLayer layer : MagicLayer.values()) {
            for (final MagicPermanentStatic each : aGame.getStatics(layer)) {
                ids.addAll(new Kept(each.getStatic()).otherIds);
            }
        }
        for (final String triggers : new String[] {"triggers", "additionalTriggers"}) {
            for (final MagicTriggerType type : MagicTriggerType.values()) {
                for (final MagicPermanentTrigger each : ((MagicPermanentTriggerMap)get(aGame, triggers)).get(type)) {
                    ids.addAll(new Kept(each.getTrigger()).otherIds);
                }
            }
        }
        for (final MagicPlayer each : aGame.getPlayers()) {
            for (final MagicPermanent permanent : each.getPermanents()) {
                if (ids.contains(permanent.getId())) {
                    return false;
                }
            }
        }
        return !ids.isEmpty();
    }

    private long getFirstId(final long id) {
        return id >= OTHER_IDS ? firstIds.getOrDefault(id, id - OTHER_IDS) : id;
    }

    /**
     * All cards, permanents and items on the stack have other ids until it is closed. These are larger, as if more happened
     * before in the game, and those of the permanents and of the cards are shuffled, as if they were made in another order.
     * Those of the same card keep their order, as it is also the order of the options of the AI and so part of the state.
     */
    private final class OtherIds implements AutoCloseable {

        private final Map<Object, Long> ids = new IdentityHashMap<>();
        private final long firstId = nextId;
        private final long time;

        OtherIds(final long aTime, final long seed) {
            time = aTime;
            final List<Object> permanents = new ArrayList<>();
            final List<Object> cards = new ArrayList<>();
            final List<Object> items = new ArrayList<>();
            for (final MagicPlayer each : game.getPlayers()) {
                cards.addAll(each.getPrivateHand());
                cards.addAll(each.getLibrary());
                cards.addAll(each.getGraveyard());
                cards.addAll(each.getExile());
                for (final MagicPermanent permanent : each.getPermanents()) {
                    permanents.add(permanent);
                    cards.add(permanent.getCard());
                    cards.addAll(permanent.getExiledCards());
                }
            }
            given.forEach(each -> (each instanceof MagicCard ? cards : items).add(each));
            firstIds.clear();
            final Random random = new Random(seed);
            change(permanents, random);
            change(cards, random);
            change(items, null);
            sort();
            GameField.set(game, "time", time + OTHER_IDS);
            nextId += OTHER_IDS;
        }

        /** @param random is null to keep the order, which is that of the stack */
        private void change(final List<Object> all, final Random random) {
            final Map<Object, Long> found = new IdentityHashMap<>();
            final List<Object> objects = new ArrayList<>();
            for (final Object each : all) {
                // the same for all tokens
                if (!Kept.NONE.contains(each) && getId(each) >= 0 && found.put(each, getId(each)) == null) {
                    objects.add(each);
                }
            }
            objects.sort(Comparator.comparing(found::get));
            final List<Object> shuffled = new ArrayList<>(objects);
            if (random != null) {
                Collections.shuffle(shuffled, random);
            }
            final Map<Object, Deque<Object>> inOrder = new HashMap<>();
            for (final Object each : objects) {
                inOrder.computeIfAbsent(getDefinition(each), key -> new ArrayDeque<>()).add(each);
            }
            for (int i = 0; i < objects.size(); i++) {
                final long id = found.get(objects.get(i)) + OTHER_IDS;
                final Object next = inOrder.get(getDefinition(shuffled.get(i))).remove();
                firstIds.put(id, found.get(next));
                GameField.set(next, "id", id);
            }
            ids.putAll(found);
        }

        private Object getDefinition(final Object object) {
            return object instanceof MagicPermanent permanent ? permanent.getRealCardDefinition() : ((MagicObject)object).getCardDefinition();
        }

        private long getId(final Object object) {
            return object instanceof MagicPermanent permanent ? permanent.getId() :
                object instanceof MagicCard card ? card.getId() : ((MagicItemOnStack)object).getId();
        }

        /** The sets of permanents are sorted by id. */
        private void sort() {
            for (final MagicPlayer each : game.getPlayers()) {
                sort(each.getPermanents());
                for (final MagicPermanent permanent : each.getPermanents()) {
                    sort(permanent.getEquipmentPermanents());
                    sort(permanent.getAuraPermanents());
                }
            }
        }

        private void sort(final MagicPermanentSet permanents) {
            final List<MagicPermanent> all = new ArrayList<>(permanents);
            permanents.clear();
            permanents.addAll(all);
        }

        @Override
        public void close() {
            ids.forEach((object, id) -> GameField.set(object, "id", id));
            sort();
            GameField.set(game, "time", time);
            nextId = firstId;
        }
    }

    private static final class GameField {
        static void set(final Object object, final String name, final long value) {
            for (final Field field : Kept.FIELDS.get(object.getClass())) {
                if (field.getName().equals(name)) {
                    try {
                        field.setLong(object, value);
                        return;
                    } catch (final IllegalAccessException ex) {
                        throw new AssertionError(ex);
                    }
                }
            }
            throw new AssertionError(object.getClass() + " has no " + name);
        }
    }

    /** The values in an object and in all that it keeps, and which objects of the game it has. */
    private static final class Kept {

        private static final ClassValue<Field[]> FIELDS = new ClassValue<Field[]>() {
            @Override
            protected Field[] computeValue(final Class<?> type) {
                final List<Field> fields = new ArrayList<>();
                for (Class<?> each = type; each != null && each != Object.class; each = each.getSuperclass()) {
                    for (final Field field : each.getDeclaredFields()) {
                        if (!Modifier.isStatic(field.getModifiers()) && !Modifier.isTransient(field.getModifiers())) {
                            field.setAccessible(true);
                            fields.add(field);
                        }
                    }
                }
                return fields.toArray(new Field[0]);
            }
        };

        private static final Set<Object> NONE = Collections.newSetFromMap(new IdentityHashMap<>());
        static {
            NONE.addAll(Arrays.asList(MagicPlayer.NONE, MagicSource.NONE, MagicPermanent.NONE, MagicCard.NONE, MagicEvent.NONE));
        }

        final StringBuilder values = new StringBuilder();
        final Set<String> objects = new TreeSet<>();
        final Set<Long> otherIds = new HashSet<>();
        private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());

        Kept(final Object object) {
            add(object, 0);
        }

        private void addValue(final Object value) {
            values.append(value).append(',');
        }

        private void add(final Object object, final int depth) {
            if (object == null || depth > MAX_DEPTH || NONE.contains(object)) {
                return;
            } else if (object instanceof Number || object instanceof Boolean || object instanceof Character || object instanceof CharSequence) {
                addValue(object);
                if (object instanceof Long number && number >= OTHER_IDS) {
                    otherIds.add(number);
                }
            } else if (object instanceof Enum) {
                addValue(((Enum<?>)object).name());
            } else if (object instanceof MagicManaCost) {
                addValue(((MagicManaCost)object).getText());
            } else if (object instanceof int[]) {
                addValue(Arrays.toString((int[])object));
            } else if (object instanceof MagicFromCardListChoice) {
                // is mapped, and has the state ids of its cards
                addValue(object.hashCode());
            } else if (object instanceof MagicGame || object instanceof MagicPlayer || object instanceof MagicSource || object instanceof MagicItemOnStack) {
                objects.add(object.getClass().getSimpleName());
            } else if (object instanceof MagicCardDefinition || object instanceof Class || object instanceof Script ||
                object instanceof ClassLoader || object instanceof MetaClass || object instanceof Map || !seen.add(object)) {
                return;
            } else if (Proxy.isProxyClass(object.getClass())) {
                add(Proxy.getInvocationHandler(object), depth + 1);
            } else if (object instanceof ConversionHandler) {
                add(((ConversionHandler)object).getDelegate(), depth + 1);
            } else if (object instanceof Reference) {
                add(((Reference<?>)object).get(), depth + 1);
            } else if (object instanceof Object[]) {
                for (final Object each : (Object[])object) {
                    add(each, depth + 1);
                }
            } else if (object instanceof Collection) {
                for (final Object each : (Collection<?>)object) {
                    add(each, depth + 1);
                }
            } else if (!object.getClass().getName().startsWith("java.")) {
                addFields(object, depth);
            }
        }

        private void addFields(final Object object, final int depth) {
            for (final Field field : FIELDS.get(object.getClass())) {
                // what a closure has besides the values it captured is of Groovy
                if (object instanceof Closure && field.getDeclaringClass() == Closure.class) {
                    continue;
                }
                try {
                    add(field.get(object), depth + 1);
                } catch (final IllegalAccessException ex) {
                    throw new AssertionError(ex);
                }
            }
        }
    }
}
