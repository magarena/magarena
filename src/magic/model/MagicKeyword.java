package magic.model;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * What a keyword ability looks like in the rules text: its name, followed by its arguments.
 * Both the regex and the grammar are made from it, so neither needs to know about the other.
 * <p>
 * Only for the keyword abilities in section 702 of the comprehensive rules and their variants, not for
 * keyword actions such as "scry" or ability words such as "landfall". A new kind of argument
 * also needs a rule in the grammar.
 */
public final class MagicKeyword {

    public static final String DASH = "\u2014";

    public enum Kind {
        Number(ARG.NUMBER),
        Mana(ARG.MANACOST),
        Cost(ARG.COST),
        Permanents(ARG.WORDRUN),
        Enchanted(ARG.WORDRUN),
        Championed("(a |an )?" + ARG.ANY),
        Effect(ARG.EFFECT);

        private final String regex;

        Kind(final String aRegex) {
            regex = aRegex;
        }
    }

    /** What can follow the name, along with what separates it from the text before it. */
    public enum Argument {
        NUMBER(Kind.Number, " "),
        MANA(Kind.Mana, " "),
        DASH_MANA(Kind.Mana, DASH),
        SPACE_OR_DASH_MANA(Kind.Mana, " ", DASH),
        COST(Kind.Cost, " ", DASH),
        SPACE_COST(Kind.Cost, " "),
        DASH_COST(Kind.Cost, DASH),
        FOR_PERMANENTS(Kind.Permanents, " for "),
        ENCHANTED(Kind.Enchanted, " "),
        CHAMPIONED(Kind.Championed, " "),
        EFFECT(Kind.Effect, " effect ");

        private final Kind kind;
        private final List<String> separators;

        Argument(final Kind aKind, final String... aSeparators) {
            kind = aKind;
            separators = Collections.unmodifiableList(Arrays.asList(aSeparators));
        }

        public Kind getKind() {
            return kind;
        }

        /** any of them can be used */
        public List<String> getSeparators() {
            return separators;
        }

        private String toRegex() {
            return (separators.size() == 1 ? separators.get(0) : "(" + String.join("|", separators) + ")") + kind.regex;
        }
    }

    private final String name;
    private final String nameRegex;
    private final List<Argument> arguments;

    private MagicKeyword(final String aName, final String aNameRegex, final Argument... aArguments) {
        name = aName;
        nameRegex = aNameRegex;
        arguments = Collections.unmodifiableList(Arrays.asList(aArguments));
    }

    static MagicKeyword keyword(final String name, final Argument... arguments) {
        return new MagicKeyword(name, name, arguments);
    }

    /** The first word is left out for the second color in "protection from black and from red". */
    static MagicKeyword protectionFrom(final String color) {
        return new MagicKeyword("protection from " + color, "(protection )?from " + color);
    }

    /** in lower case and without the arguments, such as "first strike" or "cycling" */
    public String getName() {
        return name;
    }

    /** the names of all keywords */
    public static List<String> getNames() {
        return Arrays.stream(MagicAbility.values())
            .filter(ability -> ability.getKeyword() != null)
            .map(ability -> ability.getKeyword().getName())
            .collect(Collectors.toList());
    }

    public List<Argument> getArguments() {
        return arguments;
    }

    String toRegex() {
        final StringBuilder regex = new StringBuilder(nameRegex);
        for (final Argument argument : arguments) {
            regex.append(argument.toRegex());
        }
        return regex.toString();
    }
}
