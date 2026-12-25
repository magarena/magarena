package magic.grammar;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicPermanent;
import magic.model.MagicSource;
import magic.model.RuleMatch;
import magic.model.event.MagicActivation;
import magic.model.event.MagicRegularCostEvent;
import magic.model.event.MagicRuleEventAction;
import magic.model.target.MagicTargetFilter;

/**
 * Compares objects by structure, including the values captured by lambdas. Two
 * lambdas are the same if they come from the same place in the code and captured
 * the same values, so both sides must be built by the same builder code. Only the
 * filters for a description are built differently, see {@link SameTargets}.
 */
final class ObjectGraph {
    private static final Map<Class<?>, List<Field>> FIELDS = new HashMap<>();

    private static final Pattern GROUP_NAME = Pattern.compile("\\(\\?<([a-zA-Z][a-zA-Z0-9]*)>");
    private static final Set<String> EFFECT_ARGUMENTS = effectArguments();

    private final Map<Object, Object> seen = new IdentityHashMap<>();

    private final boolean isFilterRebuilt;

    private ObjectGraph(final boolean aIsFilterRebuilt) {
        isFilterRebuilt = aIsFilterRebuilt;
    }

    /** Returns null if the objects are the same, otherwise where they first differ. */
    static String diff(final Object a, final Object b) {
        return new ObjectGraph(true).diff(a, b, "");
    }

    /** Also returns where they differ if one is a filter from the grammar. */
    static String diffStructure(final Object a, final Object b) {
        return new ObjectGraph(false).diff(a, b, "");
    }

    /** Compares everything in the definition itself, but other definitions it refers to only by name. */
    static String diffCard(final MagicCardDefinition a, final MagicCardDefinition b) {
        final ObjectGraph graph = new ObjectGraph(true);
        graph.seen.put(a, b);
        return graph.diffFields(a, b, "");
    }

    private String diff(final Object a, final Object b, final String path) {
        if (a == b) {
            return null;
        }
        if (a instanceof List && b instanceof List) {
            // which kind of list it is does not matter
            return diffArray(((List<?>)a).toArray(), ((List<?>)b).toArray(), path);
        }
        if (a instanceof RuleMatch && b instanceof RuleMatch && a.getClass() != b.getClass()) {
            return diffArguments((RuleMatch)a, (RuleMatch)b, path);
        }
        if (isFilterRebuilt && a instanceof MagicTargetFilter && b instanceof MagicTargetFilter && SameTargets.isBuilt((MagicTargetFilter<?>)b)) {
            final String diff = SameTargets.diff((MagicTargetFilter<?>)a, (MagicTargetFilter<?>)b);
            return diff == null ? null : path + ": " + diff;
        }
        if (GrammarTesting.REPLACED.contains(a) && GrammarTesting.REPLACED.contains(b)) {
            // which of these it is only depends on how it is written
            return null;
        }
        if (a == null || b == null || a.getClass() != b.getClass()) {
            return path + ": " + describe(a) + " vs " + describe(b);
        }
        if (seen.containsKey(a)) {
            return seen.get(a) == b ? null : path + ": shared differently";
        }
        seen.put(a, b);
        if (a instanceof Pattern) {
            return same(a.toString(), b.toString(), path);
        }
        if (a instanceof Matcher) {
            return diffMatcher((Matcher)a, (Matcher)b, path);
        }
        if (a instanceof MagicCardDefinition) {
            return same(((MagicCardDefinition)a).getName(), ((MagicCardDefinition)b).getName(), path);
        }
        if (a instanceof MagicRegularCostEvent) {
            return diffCost((MagicRegularCostEvent)a, (MagicRegularCostEvent)b, path);
        }
        if (a.getClass().isArray()) {
            return diffArray(a, b, path);
        }
        if (a instanceof Proxy) {
            // a closure that Groovy uses as an interface
            return diff(Proxy.getInvocationHandler(a), Proxy.getInvocationHandler(b), path);
        }
        if (a.getClass().getName().startsWith("java.") && a instanceof Map) {
            return diffMap((Map<?, ?>)a, (Map<?, ?>)b, path);
        }
        if (a.getClass().getName().startsWith("java.")) {
            return a instanceof Collection && !(a instanceof Set) ?
                diffArray(((Collection<?>)a).toArray(), ((Collection<?>)b).toArray(), path) :
                same(a, b, path);
        }
        if (a instanceof Enum || a instanceof Class) {
            return same(a, b, path);
        }
        return diffFields(a, b, path);
    }

    private String diffFields(final Object a, final Object b, final String path) {
        for (final Field field : fields(a.getClass())) {
            try {
                final String diff = diff(field.get(a), field.get(b), path + "." + field.getName());
                if (diff != null) {
                    return diff;
                }
            } catch (final IllegalAccessException ex) {
                throw new RuntimeException(ex);
            }
        }
        return null;
    }

    /** The arguments come from either a regex or a grammar, so compares what is done with them. */
    private String diffCost(final MagicRegularCostEvent a, final MagicRegularCostEvent b, final String path) {
        final String cost = same(describeCost(a), describeCost(b), path);
        if (cost != null) {
            return cost;
        }
        for (final MagicSource source : new MagicSource[]{MagicPermanent.NONE, MagicCard.NONE}) {
            final String diff = diff(eventOrError(a, source), eventOrError(b, source), path + ".getEvent()");
            if (diff != null) {
                return diff;
            }
        }
        return null;
    }

    private static String describeCost(final MagicRegularCostEvent cost) {
        final StringBuilder sb = new StringBuilder();
        for (final Field field : fields(MagicRegularCostEvent.class)) {
            try {
                final Object value = field.get(cost);
                sb.append(value instanceof RuleMatch ? ((RuleMatch)value).group().toLowerCase(Locale.ENGLISH) : value).append(' ');
            } catch (final IllegalAccessException ex) {
                throw new RuntimeException(ex);
            }
        }
        return sb.append(cost.isIndependent()).toString();
    }

    /** Some costs can only be paid by a permanent and others only by a card, and a few need a game. */
    private static Object eventOrError(final MagicRegularCostEvent cost, final MagicSource source) {
        try {
            return cost.getEvent(source);
        } catch (final RuntimeException ex) {
            return ex.getClass();
        }
    }

    private String diffArray(final Object a, final Object b, final String path) {
        final int length = Array.getLength(a);
        if (length != Array.getLength(b)) {
            return path + ": length " + length + " vs " + Array.getLength(b);
        }
        for (int i = 0; i < length; i++) {
            final String diff = diff(Array.get(a, i), Array.get(b, i), path + "[" + i + "]");
            if (diff != null) {
                return diff;
            }
        }
        return null;
    }

    private String diffMap(final Map<?, ?> a, final Map<?, ?> b, final String path) {
        final String keys = same(a.keySet(), b.keySet(), path);
        if (keys != null) {
            return keys;
        }
        for (final Object key : a.keySet()) {
            final String diff = diff(a.get(key), b.get(key), path + "." + key);
            if (diff != null) {
                return diff;
            }
        }
        return null;
    }

    private static String diffMatcher(final Matcher a, final Matcher b, final String path) {
        final String pattern = same(a.pattern().toString(), b.pattern().toString(), path);
        if (pattern != null) {
            return pattern;
        }
        for (int i = 0; i <= a.groupCount(); i++) {
            final String group = same(a.group(i), b.group(i), path + ".group(" + i + ")");
            if (group != null) {
                return group;
            }
        }
        return null;
    }

    /** The arguments of an effect, one from a regex and the other from a grammar. */
    private static String diffArguments(final RuleMatch a, final RuleMatch b, final String path) {
        final String text = same(a.group(), b.group(), path);
        if (text != null) {
            return text;
        }
        for (final String name : EFFECT_ARGUMENTS) {
            final String argument = same(argument(a, name), argument(b, name), path + ".group(" + name + ")");
            if (argument != null) {
                return argument;
            }
        }
        return null;
    }

    private static String argument(final RuleMatch match, final String name) {
        try {
            final String argument = match.group(name);
            // these are only used to see if they are there
            return argument != null && name.matches("noregen|random|another|ueot|reveal|legendary|duration|additionTo|dealt|graveyard|bottom|exile") ? "present" : argument;
        } catch (final IllegalArgumentException ex) {
            // there is no such group in the regex
            return null;
        }
    }

    /** the names of all groups in the regex of any effect */
    private static Set<String> effectArguments() {
        final Set<String> names = new TreeSet<>();
        try {
            final Field pattern = MagicRuleEventAction.class.getDeclaredField("pattern");
            pattern.setAccessible(true);
            for (final MagicRuleEventAction action : MagicRuleEventAction.values()) {
                final Matcher group = GROUP_NAME.matcher(pattern.get(action).toString());
                while (group.find()) {
                    names.add(group.group(1));
                }
            }
        } catch (final ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
        return names;
    }

    private static String same(final Object a, final Object b, final String path) {
        return Objects.equals(a, b) ? null : path + ": " + a + " vs " + b;
    }

    private static String describe(final Object obj) {
        return obj == null ? "null" : obj.getClass().getName();
    }

    private static List<Field> fields(final Class<?> type) {
        return FIELDS.computeIfAbsent(type, k -> {
            final List<Field> fields = new ArrayList<>();
            for (Class<?> c = k; c != null && c != Object.class; c = c.getSuperclass()) {
                for (final Field field : c.getDeclaredFields()) {
                    // the id of an activation is its identity hash code
                    final boolean isIdentity = c == MagicActivation.class && field.getName().equals("id");
                    if (!Modifier.isStatic(field.getModifiers()) && !isIdentity) {
                        field.setAccessible(true);
                        fields.add(field);
                    }
                }
            }
            return fields;
        });
    }
}
