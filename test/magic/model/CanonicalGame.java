package magic.model;

import java.lang.ref.Reference;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.SortedSet;
import java.util.regex.Pattern;

import groovy.lang.Closure;
import groovy.lang.GroovyObject;
import groovy.lang.MetaClass;
import groovy.lang.Script;
import magic.model.event.MagicActivation;
import magic.model.event.MagicActivationPriority;
import magic.model.event.MagicEvent;
import magic.model.mstatic.MagicPermanentStatic;
import magic.model.mstatic.MagicStatic;
import magic.model.phase.MagicMainPhase;
import magic.model.phase.MagicPhase;
import magic.model.stack.MagicItemOnStack;
import magic.model.trigger.MagicPermanentTrigger;
import magic.model.trigger.MagicTrigger;
import org.codehaus.groovy.runtime.ConversionHandler;

/**
 * All that is in a game, which is equal for two games if and only if they are the same except for the internal ids. It is slow
 * but does not depend on any getStateId() or hashCode() of the game, so that these can be checked with it.
 * <p>
 * Players, permanents, cards and items on the stack are objects that others can point to. Each has a number, from when it is
 * first met, that is a Ref wherever it is met again. So it can be seen if two others point to the same one or to two that are
 * equal, which is lost if only the ids of what they point to are put together.
 * <p>
 * It has every field, unless there is a reason not to in LEFT_OUT. It fails for what it does not know.
 */
final class CanonicalGame {


    private static final Map<Class<?>, Set<String>> LEFT_OUT = new HashMap<>();

    private static void not(final Class<?> type, final String... names) {
        LEFT_OUT.computeIfAbsent(type, it -> new HashSet<>()).addAll(Arrays.asList(names));
    }

    static {
        // same for the whole game
        not(MagicGame.class, "duel", "gameplay", "scorePlayer", "startTurn", "startTimeMilli");
        not(MagicPlayer.class, "playerConfig", "startingLife", "currGame");
        // not part of the rules, such as the log and what is only for undoing it
        not(MagicGame.class, "logBook", "logMessageBuilder", "disableLog", "isConceded", "actions", "delayedActions", "undoPoints");
        not(MagicPermanent.class, "blockedName");
        // how the AI searches
        not(MagicGame.class, "score", "mainPhaseCount", "skipTurnTill", "artificial", "immediate", "fastMana", "fastTarget",
            "fastBlocker", "fastGameplay", "hintTiming", "hintPriority", "hintTarget");
        not(MagicPermanent.class, "score", "fixedScore");
        // the ids that are checked, and the internal ones
        not(MagicGame.class, "keys", "stateId", "time");
        not(MagicPlayer.class, "keys");
        not(MagicPermanent.class, "id", "stateId");
        not(MagicCard.class, "id");
        not(MagicItemOnStack.class, "id");
        not(MagicPermanentStatic.class, "id");
        not(MagicPermanentTrigger.class, "id");
        not(MagicTrigger.class, "hash");
        not(MagicStatic.class, "hash");
        // made from the rest by an update, or only used during it
        not(MagicGame.class, "triggers");
        not(MagicPermanent.class, "appliedStatics", "abilitiesLostFrom");
        // made from the rest when it is shown
        not(MagicEvent.class, "generatedDescription");
    }

    /** Permanents or players that are not in the state id of what has them, which is wrong, see the cases of StateIdOracleTest. */
    private static final Set<String> NOT_IN_STATE_ID = new HashSet<>(Arrays.asList(
        "owner", "firstController", "equippedCreature", "enchantedPermanent", "blockedCreature"
    ));

    private static final Pattern IDS = (Pattern)getStatic(MagicMessage.class, "IDS");
    /** Internal ids are not smaller, and other numbers that are kept as a long are. */
    private static final long SMALLEST_ID = 1000;

    private static final ClassValue<Field[]> FIELDS = new ClassValue<Field[]>() {
        @Override
        protected Field[] computeValue(final Class<?> type) {
            final List<Field> fields = new ArrayList<>();
            for (Class<?> each = type; each != null && each != Object.class; each = each.getSuperclass()) {
                // what a closure has besides the values it captured is of Groovy
                if (each == Closure.class) {
                    break;
                }
                final Set<String> leftOut = LEFT_OUT.getOrDefault(each, Collections.emptySet());
                for (final Field field : each.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers()) && !leftOut.contains(field.getName())) {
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

    // A value is one of these, a List of values, or a String, Number, Boolean or Character. Null is a Name.

    /** Of an enum, class or card. It is not equal to a text. */
    private record Name(String name) {
        static final Name NULL = new Name("null");
        static final Name NONE = new Name("none");
    }

    private record Member(String name, Object value) {}

    private record Item(String type, List<Member> members) {}

    /** The position in the objects of the game. */
    private record Ref(int number) {}

    // While it is made a value can also be one of these.

    /** An object that others can point to. */
    private static final class Node {
        final String type;
        final String name;
        Item item;
        long color;
        long nextColor;
        /** Is not 0 if it was picked from equal ones. */
        long pick;
        int number = -1;

        Node(final String aType, final String aName) {
            type = aType;
            name = aName;
            item = new Item(aType, Collections.emptyList());
        }
    }

    /** Has no order of its own. */
    private record Unordered(List<Object> elements) {}

    /** Of a permanent, card or item on the stack, which can be gone. */
    private record Id(long id) {}

    /** From where a node is pointed to, with the place there, as it can be the first or the second in a list. */
    private record Pointer(Node from, long place) {}

    private final Map<Object, Node> nodes = new IdentityHashMap<>();
    private final Map<Long, Node> byId = new HashMap<>();
    private final Set<Long> remembered = new HashSet<>();
    private final List<Node> all = new ArrayList<>();
    private final Deque<Object> waiting = new ArrayDeque<>();
    private final Map<Node, List<Pointer>> pointers = new IdentityHashMap<>();
    /** What is being looked at, to stop at something that has itself. */
    private final List<Object> path = new ArrayList<>();

    /** Colors are made without NOT_IN_STATE_ID. */
    private boolean isStateId;

    private final List<Item> objects = new ArrayList<>();
    private final List<MagicPermanent> permanents = new ArrayList<>();
    private final long valueHash;
    private final int hash;

    /** Updates the game first, as many values are only up to date then. */
    CanonicalGame(final MagicGame game) {
        game.update();
        final Node root = getNode(game);
        while (!waiting.isEmpty()) {
            final Object object = waiting.remove();
            nodes.get(object).item = getItem(nodes.get(object).type, object);
        }
        for (final long id : remembered) {
            if (!byId.containsKey(id)) {
                // to see if two are about the same that is gone
                byId.put(id, new Node("gone", ""));
                all.add(byId.get(id));
            }
        }
        nodes.keySet().stream().filter(MagicPermanent.class::isInstance).map(MagicPermanent.class::cast).forEach(permanents::add);
        // from what each object has, and then also from what the ones that it points to have
        isStateId = true;
        updateColors();
        updateColors();
        valueHash = all.stream().mapToLong(node -> mix(4, node.color)).sum();
        isStateId = false;

        order();
        number(root);
        hash = objects.hashCode();
        // only what it was made from
        nodes.clear();
        byId.clear();
        all.clear();
        pointers.clear();
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof CanonicalGame game && hash == game.hash && objects.equals(game.objects);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    /**
     * Is also the same if two games only differ in which one of some equal objects others point to, or in NOT_IN_STATE_ID.
     */
    long getValueHash() {
        return valueHash;
    }

    /** Also those that are no longer in play, which something still points to. */
    List<MagicPermanent> getPermanents() {
        return permanents;
    }

    /** Has an effect that remembers a card or permanent by its internal id. */
    boolean isRemembering() {
        return !remembered.isEmpty();
    }

    /** The first value that is not the same, or an empty text. */
    String getDifference(final CanonicalGame other) {
        for (int i = 0; i < Math.min(objects.size(), other.objects.size()); i++) {
            final String found = getDifference("#" + i, objects.get(i), other.objects.get(i));
            if (!found.isEmpty()) {
                return found;
            }
        }
        return objects.size() == other.objects.size() ? "" : "has " + objects.size() + " and " + other.objects.size() + " objects";
    }

    private static String getDifference(final String where, final Object one, final Object other) {
        if (one.equals(other)) {
            return "";
        }
        if (one instanceof Item item && other instanceof Item otherItem &&
            item.type.equals(otherItem.type) && item.members.size() == otherItem.members.size()) {
            for (int i = 0; i < item.members.size(); i++) {
                final Member member = item.members.get(i);
                final String found = getDifference(where + " " + item.type + "." + member.name, member.value, otherItem.members.get(i).value);
                if (!found.isEmpty()) {
                    return found;
                }
            }
        }
        if (one instanceof List<?> list && other instanceof List<?> otherList && list.size() == otherList.size()) {
            for (int i = 0; i < list.size(); i++) {
                final String found = getDifference(where + "[" + i + "]", list.get(i), otherList.get(i));
                if (!found.isEmpty()) {
                    return found;
                }
            }
        }
        return where + ": " + getShown(one) + " and " + getShown(other);
    }

    private static String getShown(final Object value) {
        return value instanceof Item item ? item.type :
            value instanceof List<?> list ? list.size() + " elements" :
            value instanceof Ref ref ? "#" + ref.number :
            value instanceof Name name ? name.name : value.toString();
    }

    // which objects there are and what they have

    private Node getNode(final Object object) {
        Node node = nodes.get(object);
        if (node == null) {
            node = new Node(object.getClass().getSimpleName(), getName(object));
            nodes.put(object, node);
            all.add(node);
            waiting.add(object);
            final long id = object instanceof MagicPermanent permanent ? permanent.getId() :
                object instanceof MagicCard card ? card.getId() :
                object instanceof MagicItemOnStack item ? item.getId() : -1;
            if (id >= SMALLEST_ID) {
                byId.put(id, node);
            }
        }
        return node;
    }

    private static String getName(final Object object) {
        return object instanceof MagicPermanent permanent ? permanent.getRealCardDefinition().getDistinctName() :
            object instanceof MagicCard card ? card.getCardDefinition().getDistinctName() : "";
    }

    private static boolean isNode(final Object object) {
        return object instanceof MagicGame || object instanceof MagicPlayer || object instanceof MagicPermanent ||
            object instanceof MagicCard || object instanceof MagicItemOnStack;
    }

    private Item getItem(final String type, final Object object) {
        final List<Member> members = new ArrayList<>();
        // two games are the same for the AI if only cards that it does not know differ
        final boolean isUnknown = object instanceof MagicCard card && !card.isKnown();
        for (final Field field : FIELDS.get(object.getClass())) {
            if (isUnknown && field.getType() == MagicCardDefinition.class) {
                continue;
            }
            // what a class of a card script has besides the values it captured is of Groovy
            if (object instanceof GroovyObject && field.getType() == MetaClass.class) {
                continue;
            }
            try {
                final Object value = field.get(object);
                members.add(new Member(field.getName(), isNumberOfActivation(field) ? value : getValue(value)));
            } catch (final IllegalAccessException ex) {
                throw new AssertionError(ex);
            }
        }
        return new Item(type, members);
    }

    /** It is the same for all of a card, unlike an internal id. */
    private static boolean isNumberOfActivation(final Field field) {
        return field.getType() == long.class &&
            (field.getDeclaringClass() == MagicActivationPriority.class || field.getDeclaringClass() == MagicActivation.class);
    }

    private Object getValue(final Object object) {
        if (object == null) {
            return Name.NULL;
        } else if (NONE.contains(object)) {
            return Name.NONE;
        } else if (isNode(object)) {
            return getNode(object);
        } else if (object instanceof Long number && number >= SMALLEST_ID) {
            remembered.add(number);
            return new Id(number);
        } else if (object instanceof Number || object instanceof Boolean || object instanceof Character) {
            return object;
        } else if (object instanceof CharSequence) {
            return IDS.matcher(object.toString()).replaceAll("");
        } else if (object instanceof Enum<?> value) {
            return new Name(value.name());
        } else if (object instanceof Class<?> type) {
            return new Name(type.getName());
        } else if (object instanceof MagicCardDefinition definition) {
            return new Name(definition.getDistinctName());
        } else if (object instanceof MagicManaCost cost) {
            return new Name(cost.getText());
        } else if (object instanceof FixedSet<?> set) {
            return new Name(set.toString());
        } else if (object instanceof MagicPhase phase) {
            return new Name(phase.getType() + (phase == MagicMainPhase.getSecondInstance() ? " second" : ""));
        } else if (object instanceof Script || object instanceof ClassLoader || object instanceof MetaClass) {
            return new Name(object.getClass().getName());
        }
        for (int i = path.size() - 1; i >= 0; i--) {
            if (path.get(i) == object) {
                return new Name("^" + (path.size() - i));
            }
        }
        path.add(object);
        final Object value = getContent(object);
        path.remove(path.size() - 1);
        return value;
    }

    private Object getContent(final Object object) {
        if (Proxy.isProxyClass(object.getClass())) {
            return getValue(Proxy.getInvocationHandler(object));
        } else if (object instanceof ConversionHandler handler) {
            return getValue(handler.getDelegate());
        } else if (object instanceof groovy.lang.Reference<?> reference) {
            return getValue(reference.get());
        } else if (object instanceof Reference<?> reference) {
            return getValue(reference.get());
        } else if (object.getClass().isArray()) {
            final List<Object> elements = new ArrayList<>();
            for (int i = 0; i < Array.getLength(object); i++) {
                elements.add(getValue(Array.get(object, i)));
            }
            return elements;
        } else if (object instanceof MagicPermanentSet permanents) {
            // is sorted by id
            return new Unordered(getValues(permanents));
        } else if (object instanceof PriorityQueue<?> queue) {
            // iterates in an order that depends on what was in it before
            final List<Object> sorted = new ArrayList<>();
            for (final PriorityQueue<?> rest = new PriorityQueue<>(queue); !rest.isEmpty();) {
                sorted.add(getValue(rest.remove()));
            }
            return sorted;
        } else if (object instanceof Set<?> set && !(object instanceof SortedSet)) {
            return new Unordered(getValues(set));
        } else if (object instanceof Collection<?> collection) {
            return getValues(collection);
        } else if (object instanceof Map<?, ?> map) {
            final List<Object> entries = new ArrayList<>();
            map.forEach((key, value) -> {
                // an empty one is left when the last one is removed
                if (!(value instanceof Collection<?> collection && collection.isEmpty())) {
                    entries.add(List.of(getValue(key), getValue(value)));
                }
            });
            return map instanceof EnumMap ? entries : new Unordered(entries);
        } else if (object.getClass().getName().startsWith("java.")) {
            throw new AssertionError("does not know what is in a " + object.getClass().getName());
        } else {
            // a copy of an event is always a MagicEvent
            return getItem(object instanceof MagicEvent ? "MagicEvent" : object.getClass().getName(), object);
        }
    }

    private List<Object> getValues(final Collection<?> elements) {
        final List<Object> values = new ArrayList<>();
        for (final Object each : elements) {
            values.add(getValue(each));
        }
        return values;
    }

    // the order of what has none, which can not be that of the internal ids

    /**
     * A node gets a color from what it has, and from the colors of what it points to until these no longer tell more apart.
     * If two of a set still have the same color then these are equal, so it does not matter which one is picked as first.
     */
    private void order() {
        all.forEach(node -> addPointers(node, node.item, 0));
        refine();
        final List<Unordered> sets = new ArrayList<>();
        all.forEach(node -> addSets(sets, node.item));
        long picked = 0;
        for (Node equal = getEqual(sets); equal != null; equal = getEqual(sets)) {
            equal.pick = ++picked;
            refine();
        }
        // by name first, so that it is easier to see what differs
        final Comparator<Object> byName = Comparator.comparing(element -> element instanceof Node node ? node.name : "");
        sets.forEach(set -> set.elements.sort(byName.thenComparing(this::getColor)));
    }

    /** So that also what points to it tells it apart, such as a spell of which it is the target. */
    private void addPointers(final Node from, final Object value, final long place) {
        if (value instanceof Node to) {
            pointers.computeIfAbsent(to, key -> new ArrayList<>()).add(new Pointer(from, place));
        } else if (value instanceof Id id) {
            addPointers(from, byId.get(id.id), mix(place, 1));
        } else if (value instanceof Unordered unordered) {
            unordered.elements.forEach(element -> addPointers(from, element, mix(place, 2)));
        } else {
            final List<?> parts = getParts(value);
            for (int i = 0; i < parts.size(); i++) {
                addPointers(from, parts.get(i), mix(place, 3 + i));
            }
        }
    }

    private static List<?> getParts(final Object value) {
        return value instanceof List<?> list ? list :
            value instanceof Item item ? item.members :
            value instanceof Member member ? Collections.singletonList(member.value) : Collections.emptyList();
    }

    private static void addSets(final List<Unordered> sets, final Object value) {
        if (value instanceof Unordered unordered) {
            sets.add(unordered);
        }
        for (final Object each : value instanceof Unordered unordered ? unordered.elements : getParts(value)) {
            addSets(sets, each);
        }
    }

    private void refine() {
        int before = 0;
        for (int colors = updateColors(); colors != before; colors = updateColors()) {
            before = colors;
        }
    }

    /** @return the number of colors */
    private int updateColors() {
        final Set<Long> colors = new HashSet<>();
        for (final Node node : all) {
            long from = 0;
            for (final Pointer each : pointers.getOrDefault(node, Collections.emptyList())) {
                from += mix(each.place, each.from.color);
            }
            node.nextColor = mix(mix(mix(node.color, node.pick), getColor(node.item)), from);
            colors.add(node.nextColor);
        }
        all.forEach(node -> node.color = node.nextColor);
        return colors.size();
    }

    private long getColor(final Object value) {
        if (value instanceof Node node) {
            return mix(1, node.color);
        } else if (value instanceof Id id) {
            return mix(2, byId.get(id.id).color);
        } else if (value instanceof Unordered unordered) {
            long sum = 0;
            for (final Object element : unordered.elements) {
                sum += mix(3, getColor(element));
            }
            return sum;
        }
        if (isStateId && value instanceof Member member && NOT_IN_STATE_ID.contains(member.name)) {
            return 0;
        }
        final String text = value instanceof Item item ? item.type :
            value instanceof Member member ? member.name :
            value instanceof List ? "[" : value.getClass().getSimpleName() + value;
        long color = text.hashCode() * 31L + text.length();
        for (final Object each : getParts(value)) {
            color = mix(color, getColor(each));
        }
        return color;
    }

    /** One of a set that has the same color as another one of it. */
    private static Node getEqual(final List<Unordered> sets) {
        Node found = null;
        for (final Unordered set : sets) {
            final Set<Long> colors = new HashSet<>();
            for (final Object element : set.elements) {
                if (element instanceof Node node && !colors.add(node.color) && (found == null || node.color < found.color)) {
                    found = node;
                }
            }
        }
        return found;
    }

    private static long mix(final long one, final long other) {
        return MurmurHash3.hash(new long[] {one, other});
    }

    // the numbers

    private void number(final Node root) {
        final List<Node> met = new ArrayList<>();
        getRef(root, met);
        for (int i = 0; i < met.size(); i++) {
            objects.add((Item)getNumbered(met.get(i).item, met));
        }
    }

    private static Ref getRef(final Node node, final List<Node> met) {
        if (node.number < 0) {
            node.number = met.size();
            met.add(node);
        }
        return new Ref(node.number);
    }

    private Object getNumbered(final Object value, final List<Node> met) {
        if (value instanceof Node node) {
            return getRef(node, met);
        } else if (value instanceof Id id) {
            return List.of(new Name("id"), getRef(byId.get(id.id), met));
        } else if (value instanceof Item item) {
            final List<Member> members = new ArrayList<>();
            item.members.forEach(each -> members.add(new Member(each.name, getNumbered(each.value, met))));
            return new Item(item.type, members);
        } else if (value instanceof List || value instanceof Unordered) {
            final List<Object> elements = new ArrayList<>();
            for (final Object each : value instanceof Unordered unordered ? unordered.elements : (List<?>)value) {
                elements.add(getNumbered(each, met));
            }
            return elements;
        } else {
            return value;
        }
    }

    private static Object getStatic(final Class<?> type, final String name) {
        try {
            final Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(null);
        } catch (final ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }
}
