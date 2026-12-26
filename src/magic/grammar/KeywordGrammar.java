package magic.grammar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import magic.model.MagicAbility;
import magic.model.MagicKeyword;
import magic.model.MagicSubType;

/**
 * Grammar for keyword abilities, such as "Cycling {2}", or a list of them, such as "Flying, haste".
 * <p>
 * The keywords are those of {@link MagicAbility}, so a new one only has to be added there, unless it has
 * another kind of argument. Every keyword is labelled with its ability, and the names of its captures
 * are those of the arguments of that ability.
 */
final class KeywordGrammar {

    private static final Map<String, MagicAbility> BY_NAME = new TreeMap<>();
    static {
        for (final MagicAbility ability : MagicAbility.values()) {
            if (ability.getKeyword() != null) {
                BY_NAME.put(ability.getKeyword().getName(), ability);
            }
        }
    }

    private KeywordGrammar() {}

    /** The keywords by their name, which is without number or cost, such as "first strike" or "cycling". */
    static Map<String, MagicAbility> byName() {
        return Collections.unmodifiableMap(BY_NAME);
    }

    /** Adds "Keywords". */
    static void addTo(final Grammar g) {
        g.rule("Keywords",
            "<list:List>", "<list:List> .",
            "<only:WithMana>", "<only:WithMana> .",
            "<only:Unlisted>", "<only:Unlisted> .",
            "<only:WithEffect>"
        );
        g.rule("List", "<last:Listed>", "<list:List> , <last:Listed>");
        BY_NAME.forEach((name, ability) -> keyword(g, ability, name, ability.getKeyword().getArguments()));
        protection(g);
        typeCycling(g);
        g.labelled("Unlisted", MagicAbility.EquipCond, "equip <cost:Mana> to a <wordrun:BarePermanent>");
        g.rule("Enchanted", "<Permanent>", "creature with another aura attached to it");
        g.rule("Championed", "creature", "<SubType>", "<SubType> or <SubType>");
    }

    /** Adds the ways to write a keyword, given the text so far and the arguments that are left. */
    private static void keyword(final Grammar g, final MagicAbility ability, final String text, final List<MagicKeyword.Argument> arguments) {
        if (arguments.isEmpty()) {
            g.labelled(form(text), ability, text);
            return;
        }
        final MagicKeyword.Argument first = arguments.get(0);
        for (final String separator : first.getSeparators()) {
            final boolean isDash = separator.equals(MagicKeyword.DASH);
            keyword(g, ability,
                text + (isDash ? " " + separator + " " : separator) + argument(first.getKind(), isDash),
                arguments.subList(1, arguments.size())
            );
        }
    }

    /** Only a keyword with nothing but numbers can be in a list, as what follows the others may have a comma. */
    private static String form(final String text) {
        if (text.contains("Effects>")) {
            return "WithEffect";
        } else if (text.contains("Mana>")) {
            return "WithMana";
        }
        return text.replace("<number:Number>", "").contains("<") ? "Unlisted" : "Listed";
    }

    private static String argument(final MagicKeyword.Kind kind, final boolean isAfterDash) {
        switch (kind) {
            case Number:
                return "<number:Number>";
            case Mana:
                return "<manacost:Mana>";
            case Cost:
                // more than just mana only comes after a dash
                return isAfterDash ? "<cost:Costs>" : "<cost:Mana>";
            case Permanents:
                return "<wordrun:BarePermanents>";
            case Enchanted:
                return "<wordrun:Enchanted>";
            case Championed:
                return "<An> <any:Championed>";
            case Effect:
                // has a period of its own
                return "<effect:Effects>";
            default:
                throw new IllegalArgumentException("no rule for " + kind);
        }
    }

    private static void protection(final Grammar g) {
        g.labelled("Listed", MagicAbility.ProtectionFromPermanent, "protection from <wordrun:ProtectedFrom>");
        // without a name, as it could also be that of a token with this ability
        g.rule("ProtectedFrom", "<EitherPermanents>", "<EitherPermanents> <Control>", "snow", "arcane");
    }

    private static void typeCycling(final Grammar g) {
        final List<String> typeCycling = new ArrayList<>();
        for (final MagicSubType subType : MagicSubType.values()) {
            typeCycling.add(subType + "cycling");
        }
        g.terminal("SubTypeCycling", Terminal.words(typeCycling));
        g.rule("TypeCycling", "<SubTypeCycling>", "basic landcycling");
        g.labelled("WithMana", MagicAbility.TypeCycling, "<typecycling:TypeCycling> <cost:Mana>");
        g.labelled("Unlisted", MagicAbility.TypeCycling, "<typecycling:TypeCycling> \u2014 <cost:Cost>");
    }
}
