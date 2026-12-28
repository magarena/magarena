package magic.model;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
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

    private static final ClassValue<Field[]> KEPT = new ClassValue<Field[]>() {
        @Override
        protected Field[] computeValue(final Class<?> type) {
            final List<Field> fields = new ArrayList<>();
            for (Class<?> cls = type; cls != Object.class; cls = cls.getSuperclass()) {
                for (final Field field : cls.getDeclaredFields()) {
                    if (isKept(cls, field)) {
                        field.setAccessible(true);
                        fields.add(field);
                    }
                }
            }
            return fields.toArray(new Field[0]);
        }
    };

    private ValueHash() {}

    /**
     * For a class of a card script these are the values that are used from the code around it, which Groovy stores in
     * references, see ScriptStateCheck. For one in Java also what it is made in, as a filter made from another one uses
     * that, but not what is transient, as this is worked out from the rest or has ids that another
     * field has the state ids of.
     */
    private static boolean isKept(final Class<?> cls, final Field field) {
        return GroovyObject.class.isAssignableFrom(cls) ?
            field.getType() == Reference.class :
            !Modifier.isStatic(field.getModifiers()) && !Modifier.isTransient(field.getModifiers());
    }

    public static int of(final Object object) {
        final Field[] kept = KEPT.get(object.getClass());
        final long[] keys = new long[kept.length + 1];
        keys[0] = object.getClass().hashCode();
        try {
            for (int i = 0; i < kept.length; i++) {
                final Object value = kept[i].get(object);
                keys[i + 1] = getHash(value instanceof Reference<?> reference ? reference.get() : value);
            }
        } catch (final IllegalAccessException ex) {
            throw new RuntimeException(ex);
        }
        return Long.hashCode(MurmurHash3.hash(keys));
    }

    /** An array does not have a hash code of what is in it, and a text can have the ids of cards. */
    private static int getHash(final Object value) {
        return value instanceof Object[] values ? Arrays.hashCode(values) :
            value instanceof String text ? MagicMessage.getHashCode(text) :
            Objects.hashCode(value);
    }
}
