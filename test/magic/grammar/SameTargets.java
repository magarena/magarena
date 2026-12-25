package magic.grammar;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Stream;

import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;

/**
 * Compares a filter from the regex with one from the grammar. They have to be for the
 * same description, and what the filters for that description accept has to be the same.
 */
final class SameTargets {
    private static final Map<MagicTargetFilter<?>, Set<String>> DESCRIPTIONS = new IdentityHashMap<>();
    private static final Map<String, String> DIFFERENCES = new ConcurrentHashMap<>();

    private static int seen = 0;

    private SameTargets() {}

    /** Is it from the grammar? */
    static boolean isBuilt(final MagicTargetFilter<?> filter) {
        return !getDescriptions(filter).isEmpty();
    }

    /** Returns null if they are the same. */
    static String diff(final MagicTargetFilter<?> viaRegex, final MagicTargetFilter<?> viaGrammar) {
        final Set<String> descriptions = getDescriptions(viaGrammar);
        for (final String text : descriptions) {
            if (isFor(text, viaRegex)) {
                final String diff = DIFFERENCES.computeIfAbsent(text, SameTargets::diffAccepted);
                return diff.isEmpty() ? null : diff;
            }
        }
        return "not the filter for " + descriptions;
    }

    private static String diffAccepted(final String text) {
        final String diff = TargetGrammarTest.isKnownDifference(text) ? null : TargetGrammarTest.diff(text, 300, false);
        return diff == null ? "" : diff;
    }

    private static boolean isFor(final String text, final MagicTargetFilter<?> viaRegex) {
        return Stream.<Function<String, MagicTargetFilter<?>>>of(
            MagicTargetFilterFactory::Permanent,
            MagicTargetFilterFactory::Card,
            MagicTargetFilterFactory::Player,
            MagicTargetFilterFactory::ItemOnStack,
            MagicTargetFilterFactory::Target
        ).anyMatch(factory -> {
            final MagicTargetFilter<?> filter = GrammarTesting.buildOrNull(() -> factory.apply(text));
            return filter != null && ObjectGraph.diffStructure(viaRegex, filter) == null;
        });
    }

    /** some are for more than one, such as "SN" and "this creature" */
    private static synchronized Set<String> getDescriptions(final MagicTargetFilter<?> filter) {
        final Map<String, MagicTargetFilter<?>> built = TargetBuilder.getBuilt();
        if (built.size() != seen) {
            seen = built.size();
            DESCRIPTIONS.clear();
            built.forEach((text, value) -> DESCRIPTIONS.computeIfAbsent(value, k -> new TreeSet<>()).add(text));
        }
        return DESCRIPTIONS.getOrDefault(filter, Collections.emptySet());
    }
}
