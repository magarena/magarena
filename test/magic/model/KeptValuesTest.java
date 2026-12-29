package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.GeneralConfig;
import magic.model.choice.MagicChoice;
import magic.model.choice.MagicMayChoice;
import magic.model.choice.MagicTargetChoice;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicEquipActivation;
import magic.model.event.MagicEventAction;
import magic.model.event.MagicPermanentActivation;
import magic.model.event.MagicTapManaActivation;
import magic.model.mstatic.MagicStatic;
import magic.model.target.MagicCardFilterImpl;
import magic.model.target.MagicPermanentFilterImpl;
import magic.model.target.MagicStackFilterImpl;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.target.MagicTargetPicker;
import magic.model.trigger.CantBlockTrigger;
import magic.model.trigger.MagicTrigger;

/**
 * What never changes once it is made has a hash code of all that it keeps, see ValueHash. If something is left out then
 * different states have the same id.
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

    /** Ids of cards are not always the same in the same state. The hash code has the state ids of these cards instead. */
    private static final List<String> INSTEAD_BY_STATE_ID = Arrays.asList(
        "magic.model.choice.MagicFromCardListChoice showIds",
        "magic.model.choice.MagicFromCardListChoice choiceIds"
    );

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
        MagicChoice.class,
        MagicMayChoice.Cost.class,
        MagicAbilityList.class
    );

    private static boolean hasOwnHash(final Class<?> type) {
        return UNCHANGING.stream().anyMatch(cls -> cls.isAssignableFrom(type)) &&
            (!MagicEventAction.class.isAssignableFrom(type) || MagicTrigger.class.isAssignableFrom(type) ||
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
        } else if (type == MagicTargetChoice.class || type == MagicChoice.class) {
            return isOther ? MagicTargetChoice.NEG_TARGET_CREATURE : MagicTargetChoice.NONE;
        } else if (type == MagicMayChoice.Cost.class) {
            return MagicMayChoice.payMana(MagicManaCost.create(isOther ? "{2}" : "{1}"));
        } else if (type == MagicCardFilterImpl.class) {
            return MagicTargetFilterFactory.cardName(isOther ? "b" : "a");
        } else if (type == MagicStackFilterImpl.class) {
            return isOther ? MagicTargetFilterFactory.NONCREATURE_SPELL : MagicTargetFilterFactory.SPELL;
        } else if (type == List.class) {
            return isOther ? Collections.singletonList(MagicAbility.Flying) : Collections.emptyList();
        } else if (type.isArray()) {
            return Array.newInstance(type.getComponentType(), isOther ? 1 : 0);
        } else if (type == FixedSet.class) {
            return FixedSet.noneOf(MagicAbility.class).with(isOther ? MagicAbility.Flying : MagicAbility.Haste);
        } else if (type == Set.class) {
            return Collections.singleton(isOther ? MagicSubType.Elf : MagicSubType.Goblin);
        } else if (type.isInterface()) {
            // only asked for its hash code
            return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> isOther ? 2 : 1);
        } else if (type.isEnum()) {
            return type.getEnumConstants()[isOther ? 1 : 0];
        } else if (type == MagicCondition.class) {
            return isOther ? MagicCondition.HAND_CONDITION : MagicCondition.CARD_CONDITION;
        } else if (type == CantBlockTrigger.class) {
            return CantBlockTrigger.create(isOther ? MagicTargetFilterFactory.CREATURE : MagicTargetFilterFactory.ARTIFACT);
        } else if (type == MagicPermanentActivation.class) {
            return create(MagicEquipActivation.class);
        } else {
            return create(type);
        }
    }

    /** Triggers and statics make it once. */
    private static int getHash(final Object object) throws Exception {
        for (final Class<?> type : new Class<?>[]{MagicTrigger.class, MagicStatic.class}) {
            if (type.isInstance(object)) {
                final Field hash = type.getDeclaredField("hash");
                hash.setAccessible(true);
                hash.set(object, 0);
            }
        }
        return object.hashCode();
    }

    @Test
    public void hashHasAllThatIsKept() throws Exception {
        final List<Class<?>> classes = getClasses();
        assertTrue("found " + classes.size(), classes.size() > 400);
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
            final int hash = getHash(object);
            assertEquals(type.getName(), hash, getHash(object));
            for (final Field field : kept) {
                final Object value = field.get(object);
                field.set(object, getValue(field.getType(), true));
                if (hash == getHash(object) && !INSTEAD_BY_STATE_ID.contains(type.getName() + " " + field.getName())) {
                    missing.add(type.getName() + " " + field.getName());
                }
                field.set(object, value);
            }
        }
        assertEquals(Collections.emptyList(), missing);
    }
}
