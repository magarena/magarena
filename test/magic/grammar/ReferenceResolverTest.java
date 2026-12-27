package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.exception.ScriptParseException;
import magic.utility.FileIO;

/** What the grammar finds out after parsing has to be the same as what the regex renames before it. */
public class ReferenceResolverTest {

    private static final Pattern QUOTED = Pattern.compile("\"([^\"]+)\"");

    private static final Set<String> abilities = new TreeSet<>();
    private static final Set<String> effects = new TreeSet<>();

    @BeforeClass
    public static void loadTexts() {
        System.setProperty("magarena.dir", "release");
        for (final File file : GrammarTesting.SCRIPTS.listFiles((dir, name) -> name.endsWith(".txt"))) {
            add(FileIO.toProp(file).getProperty("ability", "").split("\\s*;\\s*"), abilities);
            add(new String[]{FileIO.toProp(file).getProperty("effect", "")}, effects);
        }
    }

    private static void add(final String[] texts, final Set<String> to) {
        for (final String text : texts) {
            if (!text.isEmpty()) {
                to.add(text);
                final Matcher quoted = QUOTED.matcher(text);
                while (quoted.find()) {
                    abilities.add(quoted.group(1).trim());
                }
            }
        }
    }

    @Test
    public void everyAbilityIsSameAsRenamed() {
        final List<String> different = new ArrayList<>();
        int references = 0;
        for (final String text : abilities) {
            final List<ParseTree> renamed = AbilityGrammar.parseUnresolved(GrammarTesting.rename(text));
            // some in quotes are not a whole ability
            if (!renamed.isEmpty() || !AbilityGrammar.parseUnresolved(text).isEmpty()) {
                references += GrammarTesting.rename(text).equals(text) ? 0 : 1;
                compare(text, describe(renamed), () -> describe(AbilityGrammar.parse(text)), different);
            }
        }
        assertNone("different", different);
        assertTrue("only " + references, references > 250);
    }

    @Test
    public void everyEffectIsSameAsRenamed() {
        final List<String> different = new ArrayList<>();
        int references = 0;
        for (final String text : effects) {
            final List<ParseTree> renamed = EffectBuilder.parse(GrammarTesting.rename(text));
            if (!renamed.isEmpty() || !EffectBuilder.parse(text).isEmpty()) {
                references += text.matches("(?is).*\\b(this|that) .*") ? 1 : 0;
                compare(text, describe(renamed), () -> describe(ReferenceResolver.resolve(EffectBuilder.parse(text))), different);
            }
        }
        assertNone("different", different);
        assertTrue("only " + references, references > 40);
    }

    private static void compare(final String text, final String renamed, final Supplier<String> resolver, final List<String> different) {
        String resolved;
        try {
            resolved = resolver.get();
        } catch (final ScriptParseException ex) {
            resolved = ex.getMessage();
        }
        if (!resolved.equals(renamed)) {
            int same = 0;
            while (same < Math.min(renamed.length(), resolved.length()) && renamed.charAt(same) == resolved.charAt(same)) {
                same++;
            }
            different.add(text + "\n    renamed:  " + part(renamed, same) + "\n    resolved: " + part(resolved, same));
        }
    }

    private static String part(final String description, final int from) {
        return description.substring(Math.max(0, from - 60), Math.min(description.length(), from + 80)).replace("\n", " / ");
    }

    /** The symbols, labels and text of everything but the words. What is not renamed is about the target. Riders are trees of their own. */
    private static String describe(final List<ParseTree> trees) {
        final StringBuilder sb = new StringBuilder();
        trees.forEach(tree -> describe(tree, sb));
        return sb.toString();
    }

    private static void describe(final ParseTree tree, final StringBuilder sb) {
        if (tree.getSymbol().matches("<(SNs?|That.*|SameThing)>")) {
            sb.append(tree.getSymbol()).append(' ').append(tree.getText()).append('\n');
            return;
        }
        if (tree.getSymbol().startsWith("<") && !tree.getSymbol().equals("<Riders>")) {
            final boolean isTarget = tree.getChildren().stream().anyMatch(child -> child.getLabel() instanceof Reference);
            final String label = String.valueOf(tree.getLabel());
            sb.append(tree.getSymbol()).append(' ').append(isTarget ? label.replaceFirst("^RNC", "TNC") : label)
                .append(' ').append(tree.getText().replaceFirst("(?s)~.*", "~")).append('\n');
        }
        tree.getChildren().forEach(child -> describe(child, sb));
        if (tree.child("riders") != null) {
            tree.getRiders().forEach(rider -> describe(rider, sb));
        }
    }

    /** Otherwise nothing checks whether "that creature" can be what caused the trigger. */
    @Test
    public void everyTriggerIsKnown() {
        final Set<String> unknown = new TreeSet<>();
        for (final String text : abilities) {
            final List<ParseTree> trees = AbilityGrammar.parseUnresolved(text);
            if (trees.size() == 1 && trees.get(0).getLabel() == AbilityGrammar.Form.Triggered) {
                for (final TriggerBuilder.Part part : TriggerBuilder.parts(trees.get(0).child("ability"))) {
                    if (TriggerReferences.get(part.getAbility()) == null) {
                        unknown.add(part.getAbility().name() + " in " + text);
                    }
                }
            }
        }
        assertNone("not in TriggerReferences", new ArrayList<>(unknown));
    }
}
