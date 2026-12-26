package magic.model;

import java.lang.reflect.Field;
import java.util.Arrays;

import groovy.lang.GroovyObject;
import groovy.lang.Reference;

/**
 * The state id of a trigger or static of a card script, which has all the values that it keeps from the code around it.
 * These are plain values that do not change, see ScriptStateCheck, or are made once, when the card is loaded.
 */
public final class ScriptState {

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

    private ScriptState() {}

    public static long getId(final GroovyObject object) {
        final Field[] kept = KEPT.get(object.getClass());
        final long[] keys = new long[kept.length + 1];
        keys[0] = object.getClass().hashCode();
        try {
            for (int i = 0; i < kept.length; i++) {
                final Object value = ((Reference<?>)kept[i].get(object)).get();
                keys[i + 1] = value instanceof Long ? (Long)value : MagicObjectImpl.getStateId(value);
            }
        } catch (final IllegalAccessException ex) {
            throw new RuntimeException(ex);
        }
        return MurmurHash3.hash(keys);
    }
}
