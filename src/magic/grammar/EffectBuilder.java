package magic.grammar;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import magic.exception.ScriptParseException;
import magic.model.event.MagicRuleEventAction;
import magic.model.event.MagicSourceEvent;

/** Builds the effect that a parsed sentence stands for. */
final class EffectBuilder {

    private static final EarleyParser PARSER = new EarleyParser(AbilityGrammar.getGrammar(), EffectGrammar.START);

    private EffectBuilder() {}

    /** The names under which ARG looks for whom or what is affected, only one of them is present. */
    enum Target {
        RN, SN, PN, RNC, TNC, CHOICE, GROUP, TPGROUP,
        RN1, SN1, PN1, RNC1, TNC1, GROUP1;

        String getArgument() {
            return name().toLowerCase(Locale.ENGLISH);
        }
    }

    /** Returns null if the grammar does not cover the text, and throws ScriptParseException if it is ambiguous. */
    static MagicSourceEvent build(final String text) {
        final List<ParseTree> trees = parse(text);
        if (trees.size() > 1) {
            throw new ScriptParseException("ambiguous effect \"" + text + "\"\n  " + trees.get(0) + "\n  " + trees.get(1));
        }
        return trees.isEmpty() ? null : build(trees.get(0));
    }

    static List<ParseTree> parse(final String text) {
        return PARSER.parse(text);
    }

    private static MagicSourceEvent build(final ParseTree sentence) {
        final ParseTree effect = sentence.child("effect");
        return MagicRuleEventAction.create((MagicRuleEventAction)effect.getLabel(), arguments(sentence.getText(), effect));
    }

    private static Arguments arguments(final String text, final ParseTree effect) {
        final Arguments arguments = new Arguments(text);
        for (final Map.Entry<String, ParseTree> argument : effect.children().entrySet()) {
            final ParseTree value = argument.getValue();
            if (value.getLabel() instanceof Target) {
                arguments.with(((Target)value.getLabel()).getArgument(), value.getText());
                // the player in "all lands target player controls"
                value.captures().forEach(arguments::with);
            } else if (argument.getKey().equals("what")) {
                value.captures().forEach(arguments::with);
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
}
