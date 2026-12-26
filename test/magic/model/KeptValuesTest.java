package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicEventAction;
import magic.model.event.MagicTapManaActivation;
import magic.model.mstatic.MagicStatic;
import magic.model.target.MagicCardFilterImpl;
import magic.model.target.MagicPermanentFilterImpl;
import magic.model.target.MagicStackFilterImpl;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.target.MagicTargetPicker;
import magic.model.trigger.MagicTrigger;

/**
 * What is made in Java during the game and never changes has its own hash code, see ValueHash. It has to be of all that is
 * kept, or different states have the same id. For filters and what card scripts make this is done by ValueHash.
 */
public class KeptValuesTest {

    private static Object unsafe;
    private static Method allocate;

    @BeforeClass
    public static void setUp() throws Exception {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
        final Class<?> type = Class.forName("sun.misc.Unsafe");
        final Field field = type.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        unsafe = field.get(null);
        allocate = type.getMethod("allocateInstance", Class.class);
    }

    private static List<Class<?>> getClasses() throws Exception {
        final Path root = Paths.get(MagicStatic.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        final List<Class<?>> classes = new ArrayList<>();
        try (final Stream<Path> files = Files.walk(root.resolve("magic/model"))) {
            for (final Path file : files.filter(path -> path.toString().endsWith(".class")).collect(Collectors.toList())) {
                final String name = root.relativize(file).toString().replaceAll("[/\\\\]", ".").replaceAll("\\.class$", "");
                final Class<?> type = Class.forName(name, false, MagicStatic.class.getClassLoader());
                if (!Modifier.isAbstract(type.getModifiers()) && hasOwnHash(type)) {
                    classes.add(type);
                }
            }
        }
        return classes;
    }

    private static final List<Class<?>> UNCHANGING = Arrays.asList(
        MagicTrigger.class,
        MagicStatic.class,
        MagicTargetFilter.class,
        MagicTargetPicker.class,
        MagicEventAction.class,
        MagicCondition.class,
        MagicAbilityList.class
    );

    private static boolean hasOwnHash(final Class<?> type) {
        return UNCHANGING.stream().anyMatch(cls -> cls.isAssignableFrom(type)) &&
            (MagicTargetFilter.class.isAssignableFrom(type) ||
            Arrays.stream(type.getDeclaredMethods()).anyMatch(method -> method.getName().equals("hashCode")));
    }

    /** Without the constructor, as only what is kept matters. */
    private static Object create(final Class<?> type) throws Exception {
        return allocate.invoke(unsafe, type);
    }

    private static Object getValue(final Class<?> type, final boolean isOther) throws Exception {
        if (type == int.class) {
            return isOther ? 2 : 1;
        } else if (type == long.class) {
            return isOther ? 2L : 1L;
        } else if (type == boolean.class) {
            return isOther;
        } else if (type == String.class) {
            return isOther ? "b" : "a";
        } else if (type == MagicManaCost.class) {
            return MagicManaCost.create(isOther ? "{2}" : "{1}");
        } else if (type == MagicTargetFilter.class) {
            return isOther ? MagicTargetFilterFactory.LAND : MagicTargetFilterFactory.CREATURE;
        } else if (type == MagicAbilityList.class) {
            final MagicAbilityList list = new MagicAbilityList();
            if (isOther) {
                list.add(MagicTapManaActivation.White);
            }
            return list;
        } else if (type == MagicAmount.class) {
            return isOther ? MagicAmountFactory.XCost : MagicAmountFactory.One;
        } else if (type == MagicPermanentFilterImpl.class) {
            return isOther ? MagicTargetFilterFactory.LAND : MagicTargetFilterFactory.CREATURE;
        } else if (type == MagicCardFilterImpl.class) {
            return MagicTargetFilterFactory.cardName(isOther ? "b" : "a");
        } else if (type == MagicStackFilterImpl.class) {
            return isOther ? MagicTargetFilterFactory.NONCREATURE_SPELL : MagicTargetFilterFactory.SPELL;
        } else if (type == MagicEventAction.class) {
            return isOther ? (MagicEventAction)(game, event) -> {} : MagicEventAction.NONE;
        } else if (type == List.class) {
            return isOther ? Collections.singletonList(MagicAbility.Flying) : Collections.emptyList();
        } else if (type.isInterface()) {
            return Collections.singleton(isOther ? MagicSubType.Elf : MagicSubType.Goblin);
        } else if (type.isEnum()) {
            return type.getEnumConstants()[isOther ? 1 : 0];
        } else if (Modifier.isAbstract(type.getModifiers())) {
            for (final Class<?> nested : getClassesOf(type)) {
                return create(nested);
            }
            throw new RuntimeException("no value for " + type);
        } else {
            return create(type);
        }
    }

    private static List<Class<?>> getClassesOf(final Class<?> type) throws Exception {
        final List<Class<?>> found = new ArrayList<>();
        for (int i = 1; i < 5; i++) {
            try {
                final Class<?> nested = Class.forName(type.getName() + "$" + i, false, type.getClassLoader());
                if (type.isAssignableFrom(nested)) {
                    found.add(nested);
                }
            } catch (final ClassNotFoundException ex) {
                break;
            }
        }
        return found;
    }

    @Test
    public void hashHasAllThatIsKept() throws Exception {
        final List<Class<?>> classes = getClasses();
        assertTrue("found " + classes.size(), classes.size() > 200);
        final List<String> missing = new ArrayList<>();
        for (final Class<?> type : classes) {
            final Object object = create(type);
            final List<Field> kept = new ArrayList<>();
            for (final Field field : type.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && (MagicTargetFilter.class.isAssignableFrom(field.getType()) || !field.getName().startsWith("this$"))) {
                    field.setAccessible(true);
                    field.set(object, getValue(field.getType(), false));
                    kept.add(field);
                }
            }
            if (object instanceof MagicStatic) {
                final Field duration = MagicStatic.class.getDeclaredField("isUntilEOT");
                duration.setAccessible(true);
                kept.add(duration);
            }
            final int hash = object.hashCode();
            assertEquals(type.getName(), hash, object.hashCode());
            for (final Field field : kept) {
                final Object value = field.get(object);
                field.set(object, getValue(field.getType(), true));
                if (hash == object.hashCode()) {
                    missing.add(type.getName() + " " + field.getName());
                }
                field.set(object, value);
            }
        }
        assertEquals(Collections.emptyList(), missing);
    }
}
