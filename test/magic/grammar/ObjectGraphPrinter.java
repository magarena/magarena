package magic.grammar;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import groovy.lang.MetaClass;
import groovyjarjarasm.asm.ClassReader;
import groovyjarjarasm.asm.ClassVisitor;
import groovyjarjarasm.asm.Label;
import groovyjarjarasm.asm.MethodVisitor;
import groovyjarjarasm.asm.Opcodes;
import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.FixedSet;
import magic.model.MagicCardDefinition;
import magic.model.MagicManaCost;

/**
 * Prints what the text of a card is made into, to compare it by hand with other code such as Groovy, which can not have
 * objects of the same classes. Each object has its values below it, and a lambda has the place in the code that it is from
 * with the values that it captured. Values that are not set are left out.
 * <pre>
 * java --add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/jdk.internal.reflect=ALL-UNNAMED \
 *     -cp ... magic.grammar.ObjectGraphPrinter Granulate "Eye of Ugin"
 * </pre>
 * Java 8 does not need the options. Without them later versions do not tell where a lambda is from.
 */
final class ObjectGraphPrinter {

    private static final int CLASS_VERSION = 52;

    // of a card, these do not come from its text
    private static final List<String> OTHER_FIELDS = Arrays.asList(
        "name", "distinctName", "imageURL", "value", "rarity", "index", "subTypeText", "powerToughnessText", "flavorText", "score", "freeScore",
        "imageUpdated", "removal", "valid", "typeFlags", "cardType", "subTypeFlags", "colorFlags", "cost", "manaSourceText", "manaSource",
        "power", "toughness", "startingLoyalty", "staticType", "timing", "flipCardDefinition", "transformCardDefinition", "splitCardDefinition"
    );

    private static final Map<Class<?>, Map<String, Integer>> LINES = new HashMap<>();

    private final StringBuilder text = new StringBuilder();
    private final Map<Object, Integer> seen = new IdentityHashMap<>();
    private final MagicCardDefinition card;

    private ObjectGraphPrinter(final MagicCardDefinition aCard) {
        card = aCard;
    }

    static String print(final MagicCardDefinition card) {
        final ObjectGraphPrinter printer = new ObjectGraphPrinter(card);
        printer.seen.put(card, 0);
        printer.text.append(card.getName()).append('\n');
        printer.addFields(card, 1);
        return printer.text.toString();
    }

    private void add(final String name, final Object obj, final int depth) {
        if (isUnset(obj)) {
            return;
        }
        for (int i = 0; i < depth; i++) {
            text.append("  ");
        }
        text.append(name).append(": ");
        if (obj instanceof String) {
            text.append('"').append(obj).append("\"\n");
        } else if (obj instanceof Enum) {
            final Enum<?> value = (Enum<?>)obj;
            text.append(value.getDeclaringClass().getSimpleName()).append('.').append(value.name()).append('\n');
        } else if (obj instanceof Number || obj instanceof Boolean || obj instanceof Character || obj instanceof Class || obj instanceof Pattern) {
            text.append(obj).append('\n');
        } else if (obj instanceof MagicCardDefinition) {
            text.append(obj == card ? "this card" : "card " + ((MagicCardDefinition)obj).getName()).append('\n');
        } else if (obj instanceof MagicManaCost) {
            text.append("cost ").append(((MagicManaCost)obj).getText()).append('\n');
        } else if (seen.containsKey(obj)) {
            text.append("same as #").append(seen.get(obj)).append('\n');
        } else {
            seen.put(obj, seen.size());
            text.append(describe(obj)).append(" #").append(seen.get(obj)).append('\n');
            addContents(obj, depth + 1);
        }
    }

    private void addContents(final Object obj, final int depth) {
        if (obj instanceof Map) {
            ((Map<?, ?>)obj).forEach((key, value) -> add(String.valueOf(key), value, depth));
        } else if (obj instanceof FixedSet) {
            addElements(((FixedSet<?>)obj).toSet().toArray(), depth);
        } else if (obj instanceof Collection) {
            addElements(((Collection<?>)obj).toArray(), depth);
        } else if (obj.getClass().isArray()) {
            addElements(obj, depth);
        } else if (obj instanceof Proxy) {
            add("closure", Proxy.getInvocationHandler(obj), depth);
        } else if (!obj.getClass().getName().startsWith("java.")) {
            addFields(obj, depth);
        }
    }

    private void addElements(final Object array, final int depth) {
        for (int i = 0; i < Array.getLength(array); i++) {
            // also shows that there is something at this place
            add("[" + i + "]", Array.get(array, i), depth);
        }
    }

    private void addFields(final Object obj, final int depth) {
        for (final Field field : ObjectGraph.fields(obj.getClass())) {
            if (obj == card && OTHER_FIELDS.contains(field.getName())) {
                continue;
            }
            try {
                add(field.getName().replaceFirst("^arg\\$", "captured "), field.get(obj), depth);
            } catch (final IllegalAccessException ex) {
                throw new AssertionError(ex);
            }
        }
    }

    /** Numbers are always printed, as zero may have been chosen. */
    private static boolean isUnset(final Object obj) {
        return obj == null || obj instanceof MetaClass || Boolean.FALSE.equals(obj)
            || obj instanceof Collection && ((Collection<?>)obj).isEmpty()
            || obj instanceof FixedSet && ((FixedSet<?>)obj).isEmpty()
            || obj instanceof Map && ((Map<?, ?>)obj).isEmpty()
            || obj.getClass().isArray() && Array.getLength(obj) == 0;
    }

    private static String describe(final Object obj) {
        final Class<?> type = obj.getClass();
        if (type.getName().contains("$$Lambda")) {
            return "lambda from " + getSource(type);
        }
        final String name = type.getName().replaceFirst("^.*\\.", "");
        return type.isAnonymousClass() ? name + getCode(type, "<init>") : name;
    }

    /** The class of a lambda refers to the method that has its code. */
    private static String getSource(final Class<?> lambda) {
        final String host = lambda.getName().replaceFirst("\\$\\$Lambda.*", "");
        try {
            final Method getPool = Class.class.getDeclaredMethod("getConstantPool");
            getPool.setAccessible(true);
            final Object pool = getPool.invoke(lambda);
            final Method getSize = pool.getClass().getDeclaredMethod("getSize");
            final Method getMember = pool.getClass().getDeclaredMethod("getMemberRefInfoAt", int.class);
            getSize.setAccessible(true);
            getMember.setAccessible(true);
            for (int i = (Integer)getSize.invoke(pool) - 1; i > 0; i--) {
                final String[] member;
                try {
                    member = (String[])getMember.invoke(pool, i);
                } catch (final ReflectiveOperationException ex) {
                    // is something else than a member
                    continue;
                }
                if (!member[1].equals("<init>") || !member[0].equals("java/lang/Object")) {
                    final Class<?> owner = Class.forName(member[0].replace('/', '.'), false, lambda.getClassLoader());
                    final String place = owner.getName().replaceFirst("^.*\\.", "");
                    return member[1].startsWith("lambda$") ? place + getCode(owner, member[1]) : place + "::" + member[1];
                }
            }
        } catch (final ReflectiveOperationException | RuntimeException ex) {
            // is not allowed without the options
        }
        return host.replaceFirst("^.*\\.", "");
    }

    /** Where the method starts, with what the source has there. */
    private static String getCode(final Class<?> type, final String method) {
        final Integer line = LINES.computeIfAbsent(type, ObjectGraphPrinter::readLines).get(method);
        if (line == null) {
            return "";
        }
        final File source = new File("src", type.getName().replaceFirst("\\$.*", "").replace('.', '/') + ".java");
        try {
            return ":" + line + (source.isFile() ? "  " + Files.readAllLines(source.toPath()).get(line - 1).trim() : "");
        } catch (final IOException ex) {
            throw new AssertionError(ex);
        }
    }

    /** The first line of each method. */
    private static Map<String, Integer> readLines(final Class<?> type) {
        final Map<String, Integer> lines = new HashMap<>();
        try (InputStream input = type.getResourceAsStream(type.getName().replaceFirst("^.*\\.", "") + ".class")) {
            if (input == null) {
                // is a script
                return lines;
            }
            final byte[] code = new byte[1 << 22];
            int size = 0;
            for (int read = input.read(code); read > 0; read = input.read(code, size, code.length - size)) {
                size += read;
            }
            // the reader only knows versions until this one, but line numbers are the same in later ones
            code[7] = (byte)Math.min(code[7], CLASS_VERSION);
            new ClassReader(code, 0, size).accept(new ClassVisitor(Opcodes.ASM7) {
                @Override
                public MethodVisitor visitMethod(
                    final int access, final String name, final String desc, final String signature, final String[] exceptions
                ) {
                    return new MethodVisitor(Opcodes.ASM7) {
                        @Override
                        public void visitLineNumber(final int line, final Label start) {
                            lines.putIfAbsent(name, line);
                        }
                    };
                }
            }, ClassReader.SKIP_FRAMES);
        } catch (final IOException ex) {
            throw new AssertionError(ex);
        }
        return lines;
    }

    public static void main(final String[] names) throws Exception {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
        for (final String name : names) {
            final MagicCardDefinition card = name.contains("token") ? CardDefinitions.getToken(name) : CardDefinitions.getCard(name);
            card.loadAbilities();
            System.out.println(print(card));
        }
        System.out.flush();
        // the user interface could have started threads
        Runtime.getRuntime().halt(0);
    }
}
