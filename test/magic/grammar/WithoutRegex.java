package magic.grammar;

import static org.junit.Assert.fail;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import magic.model.MagicAbility;
import magic.model.MagicAmountParser;
import magic.model.condition.MagicConditionParser;
import magic.model.event.MagicCostEvent;
import magic.model.event.MagicRegularCostEvent;
import magic.model.event.MagicRuleEventAction;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.target.MagicTargetFilterParser;

/** Takes the patterns and names away from the tables of the regex until it is closed, so that any use of them fails. */
final class WithoutRegex implements AutoCloseable {

    private static final List<Class<? extends Enum<?>>> TABLES = Arrays.asList(
        MagicAbility.class, MagicRuleEventAction.class, MagicCostEvent.class,
        MagicConditionParser.class, MagicAmountParser.class, MagicTargetFilterParser.class
    );

    private final Map<Enum<?>, Pattern> patterns = new LinkedHashMap<>();
    private final Map<String, Object> filters;

    WithoutRegex() throws ReflectiveOperationException {
        // has a constant that is built by the regex
        Class.forName(MagicRegularCostEvent.class.getName());
        for (final Class<? extends Enum<?>> table : TABLES) {
            final Field pattern = getPattern(table);
            for (final Enum<?> rule : table.getEnumConstants()) {
                patterns.put(rule, (Pattern)pattern.get(rule));
                pattern.set(rule, null);
            }
        }
        filters = new HashMap<>(getFilters());
        getFilters().clear();
    }

    @Override
    public void close() throws ReflectiveOperationException {
        for (final Map.Entry<Enum<?>, Pattern> entry : patterns.entrySet()) {
            getPattern(entry.getKey().getDeclaringClass()).set(entry.getKey(), entry.getValue());
        }
        getFilters().putAll(filters);
    }

    void assertDisabled() {
        assertFails("ability", () -> MagicAbility.getAbility("flying"));
        assertFails("effect", () -> MagicRuleEventAction.create("Draw a card."));
        assertFails("cost", () -> new MagicRegularCostEvent("{T}"));
        assertFails("condition", () -> MagicConditionParser.build("SN is tapped"));
        assertFails("amount", () -> MagicAmountParser.build("3"));
        assertFails("target", () -> MagicTargetFilterFactory.Permanent("creature"));
    }

    private static void assertFails(final String kind, final Runnable regex) {
        try {
            regex.run();
        } catch (final RuntimeException e) {
            return;
        }
        fail("the regex can still be used for an " + kind);
    }

    private static Field getPattern(final Class<?> table) throws ReflectiveOperationException {
        final Field pattern = table.getDeclaredField("pattern");
        pattern.setAccessible(true);
        return pattern;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> getFilters() throws ReflectiveOperationException {
        final Field single = MagicTargetFilterFactory.class.getDeclaredField("single");
        single.setAccessible(true);
        return (Map<String, Object>)single.get(null);
    }
}
