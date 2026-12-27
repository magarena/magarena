package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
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

    /** Text that no card uses yet, for which one of the two may not know what is meant. */
    @Test
    public void generatedAbilityIsSameAsRenamed() {
        final Random random = new Random(5);
        final List<String> different = new ArrayList<>();
        int compared = 0;
        for (int i = 0; i < 30000; i++) {
            final String text = AbilityGrammar.getGrammar().generate(i % 2 == 0 ? "Trigger" : "Activated", random, 6)
                .replace("that enchantment", "that permanent");
            final String renamed = GrammarTesting.rename(text);
            final List<ParseTree> expected = AbilityGrammar.parseUnresolved(renamed);
            if (renamed.equals(text) || expected.isEmpty()) {
                continue;
            }
            final String resolved;
            try {
                resolved = describe(AbilityGrammar.parse(text));
            } catch (final ScriptParseException ex) {
                continue;
            }
            compared++;
            compare(text, describe(expected), () -> resolved, different);
        }
        assertNone("different of " + compared, different);
        assertTrue("compared only " + compared, compared > 1000);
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

    /** The symbols, labels and text of everything but the words. What is not renamed is about the target. */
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
        if (tree.getSymbol().startsWith("<")) {
            final boolean isTarget = tree.getChildren().stream().anyMatch(child -> child.getLabel() instanceof Reference);
            final String label = String.valueOf(tree.getLabel());
            sb.append(tree.getSymbol()).append(' ').append(isTarget ? label.replaceFirst("^RNC", "TNC") : label)
                .append(' ').append(tree.getText()).append('\n');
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

    @Test
    public void refersByKind() {
        assertResolved("Whenever a creature blocks, destroy that creature.", "Whenever a creature blocks, destroy RN.");
        assertResolved("Whenever an opponent casts a spell, that player loses 1 life.", "Whenever an opponent casts a spell, RN loses 1 life.");
        assertResolved("When this creature dies, draw a card.", "When SN dies, draw a card.");
        // the controller of the target, or of what caused the trigger
        assertResolved("{T}: SN deals 1 damage to target creature.~SN deals 1 damage to that creature's controller.", null);
        assertResolved(
            "Whenever a creature blocks, SN deals 1 damage to that creature's controller.",
            "Whenever a creature blocks, SN deals 1 damage to RN's controller."
        );
        // who pays can be the controller as well
        assertResolved(
            "Whenever a creature blocks, SN deals 3 damage to that creature's controller unless that player pays {3}.",
            "Whenever a creature blocks, SN deals 3 damage to RN's controller unless RN pays {3}."
        );
    }

    @Test
    public void riderIsAboutWhatIsBeforeIt() {
        assertResolved(
            "Whenever a creature blocks, draw a card.~Then destroy that creature.~This creature deals 1 damage to that creature's controller.",
            "Whenever a creature blocks, draw a card.~Then destroy RN.~SN deals 1 damage to RN's controller."
        );
        assertResolved(
            "{T}: Tap target creature.~*That creature* gets +1/+1 until end of turn.~This creature deals 1 damage to *that creature*.",
            "{T}: Tap target creature.~*That creature* gets +1/+1 until end of turn.~SN deals 1 damage to *that creature*."
        );
        // which is still the only target
        assertResolved("{T}: Tap target creature.~*That creature* gets +1/+1 until end of turn.~SN deals 1 damage to that creature's controller.", null);
        assertResolved(
            "Whenever SN blocks or becomes blocked by a creature, destroy that creature.",
            "Whenever SN blocks or becomes blocked by a creature, destroy RN."
        );
    }

    @Test
    public void refusesWhatIsNotClear() {
        // both are a creature
        assertRefused("Whenever a creature blocks, tap target creature.~SN deals 1 damage to that creature's controller.", "can be the target or");
        // neither is
        assertRefused("{T}: Destroy that creature.", "RN has to be a permanent");
        assertRefused("Whenever an opponent casts a spell, destroy that creature.", "RN has to be a permanent");
        // the trigger does not tell which one
        assertRefused("When SN becomes monstrous, destroy that creature.", "RN has to be a permanent");
        assertRefused("Whenever a creature you control explores, destroy that creature.", "RN has to be a permanent");
        assertRefused("Whenever SN blocks or becomes blocked by one or more red creatures, destroy that creature.", "RN has to be a permanent");
        // either of them
        assertRefused("{T}: Tap target creature.~Untap another target creature.~SN deals 1 damage to that creature's controller.", "more than one of the targets");
        // has to be a rider that names the target
        assertRefused("{T}: Tap target creature.~Destroy that creature.", "has to be in a rider as *that creature*");
    }

    private static void assertResolved(final String text, final String expected) {
        final List<ParseTree> trees = AbilityGrammar.parse(text);
        assertEquals(text, 1, trees.size());
        assertEquals(expected == null ? text : expected, trees.get(0).getText());
        assertEquals(describe(AbilityGrammar.parseUnresolved(expected == null ? text : expected)), describe(trees));
    }

    private static void assertRefused(final String text, final String reason) {
        try {
            AbilityGrammar.parse(text);
        } catch (final ScriptParseException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().contains(reason));
            return;
        }
        fail("is not refused: " + text);
    }
}
