package magic.grammar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

import magic.exception.ScriptParseException;
import magic.model.choice.MagicChoice;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicRegularCostEvent;
import magic.model.event.MagicRuleEventAction;
import magic.model.event.MagicSourceEvent;

/** Builds the effect that a parsed sentence stands for. */
final class EffectBuilder {

    private static final EarleyParser PARSER = new EarleyParser(AbilityGrammar.getGrammar(), EffectGrammar.WITH_RIDERS);
    private static final EarleyParser LAST = new EarleyParser(AbilityGrammar.getGrammar(), EffectGrammar.START);
    private static final EarleyParser CONTINUED = new EarleyParser(AbilityGrammar.getGrammar(), EffectGrammar.CONTINUED);

    /** between an effect and its riders */
    static final String SEPARATOR = "~";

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

    /** The effect may be that of a trigger. Throws ScriptParseException if there is no such effect. */
    static MagicSourceEvent buildOrThrow(final String text) {
        return build(ReferenceResolver.resolve(matchOrThrow(text)));
    }

    /** The effect of a spell. The check can throw an exception for what was parsed, before the effect is built. */
    static MagicSourceEvent buildOrThrow(final String text, final Consumer<ParseTree> check) {
        final ParseTree effect = ReferenceResolver.resolveWithoutTrigger(matchOrThrow(text));
        check.accept(effect);
        return build(effect);
    }

    private static ParseTree matchOrThrow(final String text) {
        final ParseTree effect = match(text, PARSER);
        if (effect == null) {
            throw new ScriptParseException("unknown effect \"" + text + "\"");
        }
        return effect;
    }

    /** Returns null if the grammar does not cover the text, and throws ScriptParseException if it is ambiguous. */
    static MagicSourceEvent build(final String text) {
        final ParseTree effect = match(text, PARSER);
        return effect == null ? null : build(ReferenceResolver.resolve(effect));
    }

    /** Throws ScriptParseException if there is no such rider. */
    static MagicSourceEvent build(final ParseTree effect) {
        final List<String> parts = new ArrayList<>(Collections.singletonList(effect.capture("first")));
        parts.addAll(riders(effect));
        final List<MagicSourceEvent> riders = new ArrayList<>();
        for (final ParseTree rider : effect.getRiders()) {
            final String text = MagicRuleEventAction.getRider(parts.get(riders.size() + 1));
            riders.add(build(rider, new String[]{text}, Collections.emptyList(), Collections.emptyList()));
        }
        return build(effect.child("first"), parts.toArray(new String[0]), riders, effect.getRiders());
    }

    static List<String> riders(final ParseTree effect) {
        final String riders = effect.capture("riders");
        return riders == null ? Collections.emptyList() : Arrays.asList(riders.split(SEPARATOR));
    }

    private static ParseTree match(final String text, final EarleyParser parser) {
        final List<ParseTree> trees = parser.parse(text);
        if (trees.size() > 1) {
            throw new ScriptParseException("ambiguous effect \"" + text + "\"\n  " + trees.get(0) + "\n  " + trees.get(1));
        }
        return trees.isEmpty() ? null : trees.get(0);
    }

    /** The ways to read the text, without its riders. */
    static List<ParseTree> parse(final String text) {
        return PARSER.parse(text);
    }

    /** The only way to read each rider. Throws ScriptParseException if there is none or more than one. */
    static List<ParseTree> matchRiders(final ParseTree effect) {
        final List<ParseTree> trees = new ArrayList<>();
        for (final Iterator<String> rest = riders(effect).iterator(); rest.hasNext();) {
            final String text = MagicRuleEventAction.getRider(rest.next());
            final ParseTree rider = match(text, rest.hasNext() ? CONTINUED : LAST);
            if (rider == null) {
                throw new ScriptParseException("unknown effect \"" + text + "\"");
            }
            trees.add(rider);
        }
        return trees;
    }

    /** The ways to read each rider. */
    static List<List<ParseTree>> parseRiders(final ParseTree effect) {
        final List<List<ParseTree>> trees = new ArrayList<>();
        for (final Iterator<String> rest = riders(effect).iterator(); rest.hasNext();) {
            final String text = MagicRuleEventAction.getRider(rest.next());
            trees.add((rest.hasNext() ? CONTINUED : LAST).parse(text));
        }
        return trees;
    }

    private static MagicSourceEvent build(
        final ParseTree sentence,
        final String[] parts,
        final List<MagicSourceEvent> riders,
        final List<ParseTree> riderTrees
    ) {
        final MagicCondition condition = sentence.child("condition") == null ?
            MagicCondition.NONE :
            ConditionBuilder.buildOrThrow(sentence.child("condition"));

        final ParseTree main = sentence.child("main");
        if (main.getLabel() == MagicRuleEventAction.UnlessTheyPay) {
            final ParseTree penalty = main.child("wordrun");
            return MagicRuleEventAction.unlessTheyPay(
                main, build(
                    penalty, MagicCondition.NONE, new String[]{penalty.getText()}, Collections.emptyList(), choice -> MessageBuilder.build(penalty, choice)
                )
            );
        }
        return build(main, condition, parts, riders, choice -> MessageBuilder.build(sentence, choice, parts, riderTrees));
    }

    private static MagicSourceEvent build(
        final ParseTree main,
        final MagicCondition condition,
        final String[] parts,
        final List<MagicSourceEvent> riders,
        final Function<MagicChoice, String> message
    ) {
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
            riders,
            message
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
