package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.codehaus.groovy.runtime.ConversionHandler;
import org.junit.Test;

import groovy.lang.Closure;
import groovy.lang.MetaClass;
import groovy.lang.Reference;
import groovy.lang.Script;
import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.ChangeCountersAction;
import magic.model.action.MoveCardAction;
import magic.model.action.PlayCardFromStackAction;
import magic.model.action.StackResolveAction;
import magic.model.choice.MagicChoice;
import magic.model.choice.MagicFromCardListChoice;
import magic.model.choice.MagicMayChoice;
import magic.model.event.MagicActivation;
import magic.model.event.MagicEvent;
import magic.model.event.MagicEventAction;
import magic.model.event.MagicPayLifeEvent;
import magic.model.event.MagicPermanentActivation;
import magic.model.stack.MagicCardOnStack;
import magic.model.stack.MagicItemOnStack;
import magic.model.trigger.MagicLifeChangeTriggerData;
import magic.model.trigger.MagicTrigger;
import magic.test.TestGameBuilder;
import magic.utility.MagicSystem;

/**
 * Makes the effects of all cards and runs them, to check that the AI can find states it has seen before by their id:
 * <ul>
 * <li>An effect has the same id if it is made again.</li>
 * <li>Two copies of a game have the same id after the same steps.</li>
 * <li>Effects of a card with the same id keep the same values, as otherwise the AI takes one for the other.</li>
 * <li>An effect does not keep an object of the game, as it is then not the one in the copy that the AI plays.</li>
 * </ul>
 * This is not one of the tests of "ant test" as it keeps most of the computer busy. Run it with "ant test-cards". It uses
 * several processes, as there is one game at a time in each. Set their number with -Dprocesses=N.
 */
public class AllCardsStateIdCheck {

    private static final int HEAP_IN_MB = 1500;
    private static final int MINUTES = 20;
    private static final int MAX_STEPS = 14;
    private static final int MAX_DEPTH = 9;
    private static final int BOARDS = 2;
    private static final long SEED = 77;

    private static final String PROBLEM = "PROBLEM ";
    private static final String DONE = "DONE ";

    // counts that a process reports
    private static final int CARDS = 0;
    private static final int TOTAL = 1;
    private static final int EFFECTS = 2;
    private static final int EXCEPTIONS = 3;

    private final Set<String> problems = new TreeSet<>();
    private final Map<String, String> keptById = new HashMap<>();
    private final int[] counts = new int[4];

    private MagicGame game;
    private MagicPlayer player;
    private MagicPlayer opponent;
    private MagicPermanent giant;
    private MagicPermanent opponentsGiant;
    private long nextId;

    @Test
    public void allCards() throws Exception {
        final int processes = getNumberOfProcesses();
        final List<Process> running = new ArrayList<>();
        final List<File> outputs = new ArrayList<>();
        final Set<String> found = new TreeSet<>();
        final int[] sum = new int[4];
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
                lines.stream().filter(it -> it.startsWith(PROBLEM)).forEach(it -> found.add(it.substring(PROBLEM.length())));
            }
        } finally {
            running.forEach(Process::destroyForcibly);
        }
        System.out.println(
            sum[CARDS] + " cards, " + sum[EFFECTS] + " effects, " + sum[EXCEPTIONS] + " stopped by an exception"
        );
        assertEquals("cards", sum[TOTAL], sum[CARDS]);
        assertTrue("too few effects: " + sum[EFFECTS], sum[EFFECTS] > 8 * sum[CARDS]);
        assertTrue(found.size() + " problems:\n" + String.join("\n", found), found.isEmpty());
    }

    /** Each kind of problem is found if it is there. */
    @Test
    public void findsProblems() {
        load();
        newBoard(0);

        final MagicEventAction nothing = (aGame, event) -> {};
        check("fine", () -> made(MagicChoice.NONE, nothing));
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
        check("function", () -> made(
            new MagicMayChoice("Pay?", (source, payer) -> new MagicPayLifeEvent(source, payer, amount), MagicChoice.NONE), nothing
        ));
        assertProblems("function: has another id if made again, by its choice");

        check("copy", () -> made(MagicChoice.NONE, (aGame, event) -> event.getPlayer().setLife(System.identityHashCode(aGame))));
        assertProblems("copy: has another id in a copy of the game after the same steps");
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
            .getTotalPhysicalMemorySize() >> 20;
        final long fitting = Math.min(Runtime.getRuntime().availableProcessors() * 3 / 4, memoryInMb / 2 / HEAP_IN_MB);
        return Integer.getInteger("processes", (int)Math.max(1, fitting));
    }

    private static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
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
        for (final String problem : check.problems) {
            System.out.println(PROBLEM + problem.replace('\n', ' '));
        }
        System.out.println(DONE + check.counts[CARDS] + " " + check.counts[TOTAL] + " " + check.counts[EFFECTS] + " " + check.counts[EXCEPTIONS]);
        System.out.flush();
        // the user interface could have started threads
        Runtime.getRuntime().halt(0);
    }

    /** With something to pay with and to choose from. The second one differs in what amounts are counted from. */
    private void newBoard(final int board) {
        nextId = 5000;
        game = TestGameBuilder.createDuel().nextGame();
        player = game.getPlayer(0);
        opponent = game.getPlayer(1);
        giant = fill(player, board);
        opponentsGiant = fill(opponent, board);
        settle();
    }

    private MagicPermanent fill(final MagicPlayer owner, final int board) {
        owner.setLife(board == 0 ? 20 : 13);
        TestGameBuilder.addToLibrary(owner, "Forest", 20);
        for (final String land : new String[] {"Tundra", "Badlands", "Savannah", "Forest", "Mountain", "Swamp", "Island", "Plains"}) {
            put(owner, CardDefinitions.getCard(land));
        }
        final MagicPermanent creature = put(owner, CardDefinitions.getCard("Hill Giant"));
        put(owner, CardDefinitions.getCard("Llanowar Elves"));
        put(owner, CardDefinitions.getCard("Chromatic Lantern"));
        put(owner, CardDefinitions.getCard("Glorious Anthem"));
        TestGameBuilder.addToHand(owner, "Hill Giant");
        TestGameBuilder.addToHand(owner, "Lightning Bolt");
        TestGameBuilder.addToGraveyard(owner, "Hill Giant");
        TestGameBuilder.addToGraveyard(owner, "Forest");
        TestGameBuilder.addToGraveyard(owner, "Lightning Bolt");
        if (board == 1) {
            game.doAction(new ChangeCountersAction(owner, creature, MagicCounterType.PlusOne, 3));
            put(owner, CardDefinitions.getCard("Hill Giant"));
            TestGameBuilder.addToHand(owner, "Island");
        }
        return creature;
    }

    private MagicPermanent put(final MagicPlayer owner, final MagicCardDefinition definition) {
        final MagicCard card = new MagicCard(definition, owner, nextId++);
        final MagicPermanent made = new MagicPermanent(nextId++, card, owner);
        game.doAction(new PlayCardFromStackAction(new MagicCardOnStack(card, owner, MagicPayedCost.NOT_SPELL)) {
            @Override
            protected MagicPermanent createPermanent(final MagicGame aGame) {
                return made;
            }
        });
        game.getEvents().clear();
        return made;
    }

    private void settle() {
        game.update();
        game.getEvents().clear();
        game.getStack().removeAllItems();
        game.getPendingTriggers().clear();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void checkCard(final MagicCardDefinition definition, final int board) {
        final String name = definition.getDistinctName();
        if (definition.isSpell()) {
            final MagicCard card = new MagicCard(definition, player, nextId++);
            check(name + " spell", () -> new MagicCardOnStack(card, player, MagicPayedCost.NO_COST).getEvent());
            return;
        }

        final MagicPermanent permanent;
        try {
            permanent = put(player, definition);
            if (board == 1) {
                for (final MagicCounterType type : new MagicCounterType[] {
                    MagicCounterType.PlusOne, MagicCounterType.Age, MagicCounterType.Charge, MagicCounterType.Time
                }) {
                    permanent.changeCounters(type, 2);
                }
            }
            settle();
        } catch (final RuntimeException ex) {
            counts[EXCEPTIONS]++;
            return;
        }

        int index = 0;
        for (final MagicTrigger trigger : new ArrayList<MagicTrigger>(definition.getETBTriggers())) {
            check(name + " as it enters " + index++, () -> trigger.executeTrigger(game, permanent, MagicPayedCost.NO_COST));
        }

        index = 0;
        final MagicCardOnStack spell = new MagicCardOnStack(
            new MagicCard(CardDefinitions.getCard("Hill Giant"), player, nextId++), player, MagicPayedCost.NO_COST
        );
        final Object[] data = {
            player, opponent, permanent, giant, spell, MagicPayedCost.NO_COST,
            new MoveCardAction(giant, MagicLocationType.Graveyard),
            new MoveCardAction(opponentsGiant, MagicLocationType.Graveyard),
            new MagicLifeChangeTriggerData(opponent, 2),
        };
        for (final MagicTrigger trigger : new ArrayList<MagicTrigger>(permanent.getTriggers())) {
            for (final Object each : data) {
                check(name + " trigger " + index + " of " + each.getClass().getSimpleName(), () -> trigger.executeTrigger(game, permanent, each));
            }
            index++;
        }

        index = 0;
        for (final MagicActivation<MagicPermanent> each : new ArrayList<>(permanent.getActivations())) {
            if (each instanceof MagicPermanentActivation) {
                final MagicPermanentActivation activation = (MagicPermanentActivation)each;
                check(name + " ability " + index, () -> activation.getPermanentEvent(permanent, MagicPayedCost.NO_COST));
                for (int i = 0; i < getCosts(activation, permanent).size(); i++) {
                    final int cost = i;
                    check(name + " cost " + i + " of ability " + index, () -> getCosts(activation, permanent).get(cost));
                }
            }
            index++;
        }
    }

    private static List<MagicEvent> getCosts(final MagicPermanentActivation activation, final MagicPermanent permanent) {
        final List<MagicEvent> costs = new ArrayList<>();
        activation.getCostEvent(permanent).forEach(costs::add);
        return costs;
    }

    private void check(final String name, final Supplier<MagicEvent> maker) {
        try {
            final long before = getUpdatedId(game);
            final MagicEvent event = make(maker);
            if (event == null || !event.isValid()) {
                return;
            }
            inspect(name, event);

            // some triggers change the game as they are made, such as by a counter for cumulative upkeep
            final boolean isSameGame = before == getUpdatedId(game);
            final MagicEvent again = make(maker);
            if (isSameGame && event.getStateId() != again.getStateId()) {
                problems.add(name + ": has another id if made again, by its " + getDifference(event, again));
            }

            for (final boolean isFirstOption : new boolean[] {true, false}) {
                game.getEvents().clear();
                game.addEvent(event);
                final MagicGame one = new MagicGame(game, player);
                final MagicGame other = new MagicGame(game, player);
                run(name, one, other, isFirstOption);
            }
        } catch (final ClassCastException ex) {
            // the trigger is not one of this data
        } catch (final RuntimeException ex) {
            // the data is not always of something that could happen
            counts[EXCEPTIONS]++;
        } finally {
            game.getEvents().clear();
        }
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

    private void run(final String name, final MagicGame one, final MagicGame other, final boolean isFirstOption) {
        for (int i = 0; i < MAX_STEPS; i++) {
            next(one);
            next(other);
            if (one.getStateId() != other.getStateId()) {
                problems.add(name + ": has another id in a copy of the game after the same steps");
                return;
            }
            if (!one.hasNextEvent()) {
                return;
            }
            inspect(name, one.getNextEvent());
            if (!execute(one, isFirstOption) || !execute(other, isFirstOption)) {
                return;
            }
        }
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
    private static boolean execute(final MagicGame aGame, final boolean isFirstOption) {
        final MagicEvent event = aGame.getNextEvent();
        if (!event.hasChoice()) {
            MagicRandom.setRNGState(SEED);
            aGame.executeNextEvent();
            return true;
        }
        final List<Object[]> options = event.getArtificialChoiceResults(aGame);
        if (options.isEmpty()) {
            return false;
        }
        MagicRandom.setRNGState(SEED);
        aGame.executeNextEvent(options.get(isFirstOption ? 0 : options.size() - 1));
        return true;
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
            get(event, "sourceDescription").toString(),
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

    private static String getDifference(final MagicEvent event, final MagicEvent other) {
        final List<String> parts = new ArrayList<>();
        if (event.getChoice().hashCode() != other.getChoice().hashCode()) {
            parts.add("choice");
        }
        for (final String part : new String[] {"action", "targetPicker", "sourceDescription"}) {
            if (get(event, part).hashCode() != get(other, part).hashCode()) {
                parts.add(part);
            }
        }
        if (MagicObjectImpl.getStateId(event.getRef()) != MagicObjectImpl.getStateId(other.getRef())) {
            parts.add("reference");
        }
        return parts.isEmpty() ? "source or player" : String.join(", ", parts);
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
