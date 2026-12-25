package magic.grammar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.model.condition.MagicArtificialCondition;
import magic.model.condition.MagicCondition;
import magic.model.condition.MagicConditionParser;

public class ConditionGrammarTest {

    private static final File SCRIPTS = new File("release/Magarena/scripts");

    // where conditions are found in rules text and in the strings of Groovy scripts
    private static final List<Pattern> PLACES = Arrays.asList(
        Pattern.compile("(?i)\\b(?:if|when|whenever|as long as|unless) (?<cond>(?:(?! and only )[^,.\"\\n])+(?:, non[^,.\"\\n]+)?)"),
        Pattern.compile("(?i)\\b(?<cond>(?:with AI )?only [^.\"\\n]+\\.?)"),
        Pattern.compile("(?i)\\b(?<cond>(?:with AI )?no more than [^.\"\\n]+\\.?)")
    );

    private static final Pattern RESTRICTION = Pattern.compile(
        "with AI |only |no more than |any time |once |during |before |after ", Pattern.CASE_INSENSITIVE
    );

    private static Set<String> conditions;

    @BeforeClass
    public static void loadConditions() throws IOException {
        System.setProperty("magarena.dir", "release");
        final Set<String> found = new TreeSet<>();
        for (final File file : SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt") || name.endsWith(".groovy"))) {
            final String script = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            // the oracle text is not used by the game and may not be supported
            for (final String line : script.replaceAll("(?m)^oracle=.*$", "").split("\n")) {
                for (final Pattern place : PLACES) {
                    final Matcher matcher = place.matcher(line);
                    while (matcher.find()) {
                        found.add(matcher.group("cond").trim());
                    }
                }
            }
        }
        // what follows "if" is not always a condition
        inSmallStack(() -> found.removeIf(text -> viaRegex(text) == null));
        conditions = found;
        assertTrue("found only " + conditions.size() + " conditions", conditions.size() > 400);
    }

    @Test
    public void everyConditionHasOneParse() {
        final List<String> problems = new ArrayList<>();
        for (final String text : conditions) {
            final List<ParseTree> trees = ConditionGrammar.parse(text);
            if (trees.size() != 1) {
                problems.add(text + "\n    " + trees);
            }
        }
        assertNone("not unique", problems);
    }

    @Test
    public void builtConditionIsSameAsRegex() {
        final List<String> different = new ArrayList<>();
        for (final String text : conditions) {
            final String diff = ObjectGraph.diff(viaRegex(text), ConditionGrammar.build(text));
            if (diff != null) {
                different.add(text + "\n    " + diff);
            }
        }
        assertNone("different", different);
    }

    /** Looks for ambiguity that no card shows yet, with a fixed seed to be repeatable. */
    @Test
    public void generatedConditionHasOneParse() {
        final Random random = new Random(1);
        final Set<Production> unused = ConditionGrammar.getGrammar().getReachable("Clause");
        final Set<MagicConditionParser> unusedRegex = EnumSet.allOf(MagicConditionParser.class);
        conditions.forEach(text -> unusedRegex.remove(regexRule(text)));
        final List<String> failures = new ArrayList<>();
        for (int i = 0; i < 30000; i++) {
            final String text = ConditionGrammar.getGrammar().generate("Clause", random);
            final List<ParseTree> trees = ConditionGrammar.parse(text);
            if (trees.size() != 1) {
                failures.add(text + "\n    " + trees);
            } else {
                final Set<Production> used = new HashSet<>();
                trees.get(0).collectProductions(used);
                unused.removeAll(used);
                unusedRegex.remove(regexRule(text));
            }
        }
        assertNone("not unique", failures);
        assertTrue("never generated: " + unused, unused.isEmpty());
        assertTrue("regex that the grammar does not cover: " + unusedRegex, unusedRegex.isEmpty());
    }

    /** Text that no card uses yet must not get another meaning than it has with the regex. */
    @Test
    public void generatedConditionIsSameAsRegex() {
        inSmallStack(() -> {
            final Random random = new Random(2);
            final Map<String, String> different = new TreeMap<>();
            int compared = 0;
            for (int i = 0; i < 8000; i++) {
                final String text = ConditionGrammar.getGrammar().generate("Clause", random);
                final List<?> viaRegex = viaRegex(text);
                // the grammar may accept more than the regex
                if (viaRegex == null) {
                    continue;
                }
                compared++;
                final String diff = ObjectGraph.diff(viaRegex, buildOrNull(() -> ConditionGrammar.build(text)));
                if (diff != null) {
                    different.putIfAbsent("" + regexRule(text), text + "\n    " + regexRule(text) + " " + diff);
                }
            }
            assertTrue("compared only " + compared, compared > 2000);
            assertNone("different", new ArrayList<>(different.values()));
        });
    }

    /** The other tests mean nothing if the comparison cannot tell conditions apart. */
    @Test
    public void comparisonDetectsChanges() {
        final String text = "you control two or more creatures";
        assertNull(ObjectGraph.diff(viaRegex(text), viaRegex(text)));
        for (final String other : Arrays.asList(
            "you control three or more creatures",
            "you control two or fewer creatures",
            "you control two or more artifacts",
            "an opponent controls two or more creatures",
            "with AI only if you control two or more creatures"
        )) {
            assertNotNull(other, ObjectGraph.diff(viaRegex(text), viaRegex(other)));
        }
    }

    /** "and" separates restrictions, but is part of a condition */
    @Test
    public void restrictionsAreSeparate() {
        assertEquals(1, ConditionGrammar.build("you control no artifacts and an opponent has no cards in hand").size());
        assertEquals(1, ConditionGrammar.build("only during your upkeep.").size());
        assertEquals(2, ConditionGrammar.build("only any time you could cast a sorcery, and only if you control a Swamp.").size());
        assertEquals(3, ConditionGrammar.build("only during combat and only once each turn and only if you control a Swamp.").size());
    }

    @Test
    public void onlyIfIsForBothConditions() {
        final List<MagicCondition> restrictions = ConditionGrammar.build("only if you control a Swamp and it's your turn and only once each turn.");
        assertEquals(3, restrictions.size());
        assertNull(ObjectGraph.diff(
            ConditionGrammar.build("only if you control a Swamp and only if it's your turn and only once each turn."),
            restrictions
        ));
    }

    @Test
    public void withAIIsForAllRestrictions() {
        final String text = "with AI only during combat and only if you control a Swamp.";
        final List<MagicCondition> restrictions = ConditionGrammar.build(text);
        assertEquals(2, restrictions.size());
        for (final MagicCondition restriction : restrictions) {
            assertTrue(restriction instanceof MagicArtificialCondition);
        }
        assertNull(ObjectGraph.diff(viaRegex(text), restrictions));
    }

    private static MagicConditionParser regexRule(final String text) {
        final String condition = text.replaceFirst("(?i)^with AI ", "").replaceFirst("^only ", "").replaceFirst("^if ", "").replaceFirst("\\.$", "");
        for (final MagicConditionParser rule : MagicConditionParser.values()) {
            if (rule.matcher(condition).matches()) {
                return rule;
            }
        }
        return null;
    }

    /** null if the regex does not support it */
    private static List<?> viaRegex(final String text) {
        // generated text is in lower case, and effects are given to the regex with "that player" renamed
        final String cased = text.replaceFirst("^with ai ", "with AI ").replaceAll("\\bthat player\\b", "RN");
        return buildOrNull(() -> RESTRICTION.matcher(cased).lookingAt() ?
            new ArrayList<>(MagicCondition.build(cased)) :
            new ArrayList<>(Arrays.asList(MagicConditionParser.buildCompose(cased)))
        );
    }

    private static List<?> buildOrNull(final Supplier<List<?>> builder) {
        try {
            return builder.get();
        } catch (final RuntimeException | StackOverflowError ex) {
            // some unknown filters make MagicTargetFilterFactory recurse without end
            return null;
        }
    }

    /** It is slow to run out of a large stack, see buildOrNull. */
    private static void inSmallStack(final Runnable runnable) {
        final FutureTask<Void> task = new FutureTask<>(runnable, null);
        new Thread(null, task, "small stack", 256 * 1024).start();
        try {
            task.get();
        } catch (final InterruptedException | ExecutionException ex) {
            throw new AssertionError(ex.getCause() == null ? ex.toString() : ex.getCause().getMessage(), ex);
        }
    }

    private static void assertNone(final String problem, final List<String> texts) {
        assertTrue(
            texts.size() + " " + problem + ":\n  " + String.join("\n  ", texts.subList(0, Math.min(60, texts.size()))),
            texts.isEmpty()
        );
    }
}
