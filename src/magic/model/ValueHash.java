package magic.model;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import groovy.lang.GroovyObject;
import groovy.lang.Reference;

/**
 * The hash code of something that never changes once it is made, such as a trigger, static, filter or action, from its
 * class and all the values that it keeps.
 *
 * The AI looks up states by id. What changes during a game, such as a player or permanent, has getStateId(), which is of
 * its current state and has the hash codes of the rest. So something that is made during the game needs a hash code that
 * is the same each time it is made with the same values, and has all of these, or different states have the same id.
 */
public final class ValueHash {

    // for a class of a card script the values that are used from the code around it, which Groovy stores in references,
    // for one in Java also what it is made in, as a filter made from another one uses that
    private static final ClassValue<Field[]> KEPT = new ClassValue<Field[]>() {
        @Override
        protected Field[] computeValue(final Class<?> type) {
            final boolean isScript = GroovyObject.class.isAssignableFrom(type);
            final List<Field> fields = new ArrayList<>();
            for (Class<?> cls = type; cls != Object.class; cls = cls.getSuperclass()) {
                for (final Field field : cls.getDeclaredFields()) {
                    if (isScript ? field.getType() == Reference.class : !Modifier.isStatic(field.getModifiers())) {
                        field.setAccessible(true);
                        fields.add(field);
                    }
                }
            }
            return fields.toArray(new Field[0]);
        }
    };

    private ValueHash() {}

    public static int of(final Object object, final Object... values) {
        final long[] keys = new long[values.length + 1];
        keys[0] = object.getClass().hashCode();
        for (int i = 0; i < values.length; i++) {
            keys[i + 1] = Objects.hashCode(values[i]);
        }
        return Long.hashCode(MurmurHash3.hash(keys));
    }

    /** Finds the values, for filters and for what card scripts make, see ScriptStateCheck. */
    public static int ofKept(final Object object) {
        final Field[] kept = KEPT.get(object.getClass());
        final Object[] values = new Object[kept.length];
        try {
            for (int i = 0; i < kept.length; i++) {
                final Object value = kept[i].get(object);
                values[i] = value instanceof Reference ? ((Reference<?>)value).get() : value;
            }
        } catch (final IllegalAccessException ex) {
            throw new RuntimeException(ex);
        }
        return of(object, values);
    }
}
