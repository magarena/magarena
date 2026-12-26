package magic.model;

import java.lang.reflect.Field;
import java.util.Arrays;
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

    // Groovy stores each value that is used from the code around an object in a field of this type
    private static final ClassValue<Field[]> KEPT = new ClassValue<Field[]>() {
        @Override
        protected Field[] computeValue(final Class<?> type) {
            final Field[] fields = Arrays.stream(type.getDeclaredFields())
                .filter(field -> field.getType() == Reference.class)
                .toArray(Field[]::new);
            for (final Field field : fields) {
                field.setAccessible(true);
            }
            return fields;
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

    /** Finds the values of a trigger or static of a card script, which are plain or made once, see ScriptStateCheck. */
    public static int ofScript(final GroovyObject object) {
        final Field[] kept = KEPT.get(object.getClass());
        final Object[] values = new Object[kept.length];
        try {
            for (int i = 0; i < kept.length; i++) {
                values[i] = ((Reference<?>)kept[i].get(object)).get();
            }
        } catch (final IllegalAccessException ex) {
            throw new RuntimeException(ex);
        }
        return of(object, values);
    }
}
