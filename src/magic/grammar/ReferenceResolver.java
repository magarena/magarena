package magic.grammar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import magic.exception.ScriptParseException;

/**
 * Finds out what "this creature", "that creature" and "that player" refer to, after the text is parsed.
 * <p>
 * "This" is always SN. "That" is either a target that is mentioned before it, or RN, which is what caused the trigger.
 * A target of the kind that the text says comes first. The result is what would be parsed if the text already had SN and RN.
 */
final class ReferenceResolver {

    /** What it turned out to be. */
    private enum Resolved {
        Source, Trigger, Target, Same
    }

    /** The kinds of targets, for the rules that have the word "target". */
    private static final Map<String, Set<Reference>> TARGETS = new HashMap<>();
    static {
        for (final String players : new String[]{"<TargetPlayer>", "<TargetWho>", "<OnePlayers>"}) {
            TARGETS.put(players, EnumSet.of(Reference.Player));
        }
        TARGETS.put("<PlayerOrPermanent>", EnumSet.of(Reference.Player, Reference.Permanent));
        for (final String permanents : new String[]{"<TargetPermanent>", "<PermanentsOwn>"}) {
            TARGETS.put(permanents, EnumSet.of(Reference.Permanent));
        }
        TARGETS.put("<Countered>", EnumSet.of(Reference.Spell));
    }
    /** such as a card, which becomes a permanent */
    private static final Set<Reference> OTHER_TARGET = EnumSet.of(Reference.Permanent, Reference.Spell);

    /** The arguments for something of RN, with the one for the same of the target. */
    private static final Map<EffectBuilder.Target, EffectBuilder.Target> OF_TARGET = new EnumMap<>(EffectBuilder.Target.class);
    static {
        OF_TARGET.put(EffectBuilder.Target.RNC, EffectBuilder.Target.TNC);
        OF_TARGET.put(EffectBuilder.Target.RNC1, EffectBuilder.Target.TNC1);
        OF_TARGET.put(EffectBuilder.Target.TNC2, EffectBuilder.Target.TNC2);
    }

    /** what RN can be, null if it is not known */
    private Set<Reference> known;
    private final Set<Reference> targeted = EnumSet.noneOf(Reference.class);
    private final Map<ParseTree, Resolved> resolved = new IdentityHashMap<>();
    private final Map<ParseTree, List<ParseTree>> riders = new IdentityHashMap<>();
    // for the text that is visited
    private Map<Integer, Tokens.Replacement> replacements = new HashMap<>();

    private ReferenceResolver(final Set<Reference> aKnown) {
        known = aKnown;
    }

    /** For text that can be part of any trigger. */
    static ParseTree resolve(final ParseTree tree) {
        return new ReferenceResolver(null).resolveAll(tree);
    }

    /** For text that is not part of a trigger, so that there is no RN. */
    static ParseTree resolveWithoutTrigger(final ParseTree tree) {
        return new ReferenceResolver(EnumSet.noneOf(Reference.class)).resolveAll(tree);
    }

    /** Text with more than one way to read it is refused later. */
    static List<ParseTree> resolve(final List<ParseTree> trees) {
        return trees.size() == 1 ? Collections.singletonList(resolve(trees.get(0))) : trees;
    }

    private ParseTree resolveAll(final ParseTree tree) {
        visit(tree, OTHER_TARGET, true);
        return rebuild(tree, tree.getTokens().replace(replacements));
    }

    /** Goes through the text in order. The target of an event is not one of the effect. */
    private void visit(final ParseTree tree, final Set<Reference> targets, final boolean isEffect) {
        if (tree.getLabel() instanceof Reference) {
            refer(tree, (Reference)tree.getLabel());
            return;
        }
        if (tree.getLabel() == AbilityGrammar.Form.Triggered) {
            known = TriggerReferences.get(tree.child("ability"));
        } else if (tree.getLabel() instanceof AbilityGrammar.Form) {
            known = EnumSet.noneOf(Reference.class);
        }
        if (isEffect && tree.getSymbol().equals("target")) {
            targeted.addAll(targets);
        }
        final Set<Reference> inside = TARGETS.getOrDefault(tree.getSymbol(), targets);
        final ParseTree event = tree.child("event");
        final ParseTree rest = tree.child("riders");
        for (final ParseTree child : tree.getChildren()) {
            if (child == rest) {
                visitRiders(tree);
            } else {
                visit(child, inside, isEffect && child != event);
            }
        }
    }

    private void refer(final ParseTree tree, final Reference reference) {
        final Resolved referent = find(tree, reference);
        resolved.put(tree, referent);
        if (referent == Resolved.Source || referent == Resolved.Trigger) {
            final String name = referent == Resolved.Source ? "SN" : "RN";
            final boolean isPossessive = tree.getText().endsWith("'s");
            replacements.put(tree.getFrom(), new Tokens.Replacement(tree.getTo(), isPossessive ? name + "'s" : name));
        }
    }

    private Resolved find(final ParseTree tree, final Reference reference) {
        if (reference == Reference.Source) {
            return Resolved.Source;
        }
        if (reference == Reference.Same) {
            return targeted.isEmpty() ? Resolved.Trigger : Resolved.Same;
        }
        if (reference == Reference.Payer) {
            if (known != null && known.isEmpty()) {
                TriggerReferences.require(Reference.Player, known, tree.getText());
            }
            return Resolved.Trigger;
        }
        if (!targeted.contains(reference)) {
            if (known != null) {
                TriggerReferences.require(reference, known, tree.getText());
            }
            return Resolved.Trigger;
        }
        return Resolved.Target;
    }

    /** Riders are sentences of their own, but can refer to what is mentioned before them. */
    private void visitRiders(final ParseTree effect) {
        final Map<Integer, Tokens.Replacement> outer = replacements;
        final List<ParseTree> rebuilt = new ArrayList<>();
        for (final ParseTree rider : effect.getRiders()) {
            replacements = new HashMap<>();
            visit(rider, OTHER_TARGET, true);
            rebuilt.add(rebuild(rider, rider.getTokens().replace(replacements)));
        }
        replacements = outer;
        riders.put(effect, rebuilt);
    }

    private ParseTree rebuild(final ParseTree tree, final Tokens tokens) {
        final Resolved referent = resolved.get(tree);
        if (referent != null) {
            return tree.with(tokens, null, Collections.emptyList(), null);
        }
        final List<ParseTree> children = new ArrayList<>(tree.getChildren().size());
        Object label = tree.getLabel();
        for (final ParseTree child : tree.getChildren()) {
            children.add(rebuild(child, tokens));
            final Resolved mentioned = resolved.get(child);
            if (mentioned == Resolved.Target) {
                if (!OF_TARGET.containsKey(label)) {
                    throw new ScriptParseException(
                        "\"" + child.getText() + "\" is the target, which has to be in a rider as *" + child.getText() + "* in \"" + tree.getText() + "\""
                    );
                }
                label = OF_TARGET.get(label);
            } else if (mentioned == Resolved.Trigger && label == EffectBuilder.Target.TNC2) {
                throw new ScriptParseException("\"" + child.getText() + "\" has to be the target in \"" + tree.getText() + "\"");
            }
        }
        return tree.with(tokens, label, children, riders.get(tree));
    }
}
