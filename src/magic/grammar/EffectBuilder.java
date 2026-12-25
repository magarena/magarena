package magic.grammar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import magic.exception.ScriptParseException;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicRegularCostEvent;
import magic.model.event.MagicRuleEventAction;
import magic.model.event.MagicSourceEvent;

/** Builds the effect that a parsed sentence stands for. */
final class EffectBuilder {

    private static final EarleyParser PARSER = new EarleyParser(AbilityGrammar.getGrammar(), EffectGrammar.START);
    private static final EarleyParser CONTINUED = new EarleyParser(AbilityGrammar.getGrammar(), EffectGrammar.CONTINUED);

    /** between an effect and its riders */
    private static final String SEPARATOR = "~";

    /** captures that do not have a value of their own, but consist of others */
    private static final List<String> PARTS = Arrays.asList("what", "times", "into", "drained", "drawn");

    private EffectBuilder() {}

    /** The names under which ARG looks for whom or what is affected, only one of them is present. */
    enum Target {
        RN, SN, PN, RNC, TNC, CHOICE, GROUP, TPGROUP,
        RN1, SN1, PN1, RNC1, TNC1, GROUP1,
        RN2, SN2, PN2, TNC2, GROUP2;

        String getArgument() {
            return name().toLowerCase(Locale.ENGLISH);
        }
    }

    /** The text may still have "that creature" for RN. Throws ScriptParseException if there is no such effect. */
    static MagicSourceEvent buildOrThrow(final String text) {
        final MagicSourceEvent effect = build(MagicRuleEventAction.renameThisThat(text));
        if (effect == null) {
            throw new ScriptParseException("unknown effect \"" + text + "\"");
        }
        return effect;
    }

    /** Returns null if the grammar does not cover the text, and throws ScriptParseException if it is ambiguous. */
    static MagicSourceEvent build(final String text) {
        return build(text, true);
    }

    private static MagicSourceEvent build(final String text, final boolean isLast) {
        final String[] parts = text.split(SEPARATOR);
        final ParseTree first = match(parts[0], isLast && parts.length == 1);
        if (first == null) {
            return null;
        }
        final List<MagicSourceEvent> riders = new ArrayList<>();
        for (int i = 1; i < parts.length; i++) {
            final MagicSourceEvent rider = build(MagicRuleEventAction.getRider(parts[i]), i == parts.length - 1);
            if (rider == null) {
                return null;
            }
            riders.add(rider);
        }
        return build(first, parts, riders);
    }

    private static ParseTree match(final String text, final boolean isLast) {
        final List<ParseTree> trees = parse(text, isLast);
        if (trees.size() > 1) {
            throw new ScriptParseException("ambiguous effect \"" + text + "\"\n  " + trees.get(0) + "\n  " + trees.get(1));
        }
        return trees.isEmpty() ? null : trees.get(0);
    }

    /** Only for a single part, see {@link #parseParts}. */
    static List<ParseTree> parse(final String text, final boolean isLast) {
        return (isLast ? PARSER : CONTINUED).parse(text);
    }

    /** The ways to read each part of an effect, all of which are sentences of their own. */
    static List<List<ParseTree>> parseParts(final String text) {
        final List<List<ParseTree>> trees = new ArrayList<>();
        final String[] parts = text.split(SEPARATOR);
        for (int i = 0; i < parts.length; i++) {
            trees.add(parse(i == 0 ? parts[i] : MagicRuleEventAction.getRider(parts[i]), i == parts.length - 1));
        }
        return trees;
    }

    private static MagicSourceEvent build(final ParseTree sentence, final String[] parts, final List<MagicSourceEvent> riders) {
        final MagicCondition condition = sentence.child("condition") == null ?
            MagicCondition.NONE :
            ConditionBuilder.buildOrThrow(sentence.child("condition"));

        final ParseTree main = sentence.child("main");
        final ParseTree inner = inner(main);
        final MagicRuleEventAction action = (MagicRuleEventAction)inner.child("action").getLabel();
        final Arguments arguments = arguments(inner.getText(), inner.child("action"));

        // how the effect is wrapped
        final MagicRuleEventAction wrapper = (MagicRuleEventAction)main.getLabel();
        final ParseTree cost = main.child("cost");
        return MagicRuleEventAction.create(
            parts,
            condition,
            wrapper == null ? action : wrapper,
            wrapper == null ? arguments : main,
            cost == null ? MagicRegularCostEvent.NONE : CostBuilder.build(cost.child("cost") == null ? cost : cost.child("cost")),
            action,
            arguments,
            riders
        );
    }

    /** the effect by itself, together with the punctuation after it */
    private static ParseTree inner(final ParseTree main) {
        final ParseTree effect = main.child("wordrun") != null ? main.child("wordrun") : main.child("effect");
        return effect.child("ended") != null ? effect.child("ended") : effect;
    }

    private static Arguments arguments(final String text, final ParseTree effect) {
        final Arguments arguments = new Arguments(text);
        for (final Map.Entry<String, ParseTree> argument : effect.children().entrySet()) {
            final ParseTree value = argument.getValue();
            if (value.getLabel() instanceof Target) {
                arguments.with(((Target)value.getLabel()).getArgument(), withoutPossessive(value.getText()));
                // the player in "all lands target player controls"
                value.captures().forEach(arguments::with);
            } else if (PARTS.contains(argument.getKey())) {
                value.captures().forEach(arguments::with);
                if (value.child("times") != null) {
                    value.child("times").captures().forEach(arguments::with);
                }
            } else {
                arguments.with(argument.getKey(), value.getText());
            }
        }
        if (effect.child("what") != null && effect.child("players") == null) {
            // "draw a card" is what you do
            arguments.with(Target.PN.getArgument(), "");
        }
        return arguments;
    }

    /** "target player" for "target player's life total" and "you" for "your life total" */
    private static String withoutPossessive(final String text) {
        return text.replaceFirst("(?i)('s|(?<=^you)r)$", "");
    }
}
