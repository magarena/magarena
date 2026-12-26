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
 * The keywords are those of {@link MagicAbility}, so a new one only has to be added there. Only those
 * with arguments other than numbers and costs have a rule here. Every keyword is labelled with its ability,
 * and the names of its captures are those of the arguments of that ability.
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
        withDescription(g);
    }

    /**
     * Adds a keyword to those that can be part of a list if it has no cost. The others stand by themselves,
     * as a cost may have a comma, unless it is just mana. A cost that is more than that comes after a dash.
     */
    private static void keyword(final Grammar g, final MagicAbility ability, final String text, final List<MagicKeyword.Argument> arguments) {
        if (arguments.isEmpty()) {
            g.labelled(text.contains("Costs>") ? "Unlisted" : text.contains("Mana>") ? "WithMana" : "Listed", ability, text);
            return;
        }
        final MagicKeyword.Argument first = arguments.get(0);
        for (final char separator : first.getSeparators().toCharArray()) {
            final boolean isDash = separator == MagicKeyword.DASH;
            keyword(g, ability, text + (isDash ? " " + separator + " " : " ") + argument(first.getKind(), isDash), arguments.subList(1, arguments.size()));
        }
    }

    private static String argument(final MagicKeyword.Kind kind, final boolean isAfterDash) {
        switch (kind) {
            case Number:
                return "<number:Number>";
            case Mana:
                return "<manacost:Mana>";
            default:
                return isAfterDash ? "<cost:Costs>" : "<cost:Mana>";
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

    private static void withDescription(final Grammar g) {
        g.labelled("Unlisted", MagicAbility.EquipCond, "equip <cost:Mana> to a <wordrun:BarePermanent>");
        g.labelled("Unlisted", MagicAbility.Affinity, "affinity for <wordrun:BarePermanents>");
        g.labelled("Unlisted", MagicAbility.Champion, "champion <An> <any:Championed>");
        g.rule("Championed", "creature", "<SubType>", "<SubType> or <SubType>");
        g.labelled("Unlisted", MagicAbility.Enchant, "enchant <wordrun:Enchanted>");
        g.rule("Enchanted", "<Permanent>", "creature with another aura attached to it");

        // the effect has a period of its own
        g.labelled("WithEffect", MagicAbility.Tribute, "tribute <number:Number> effect <effect:Effects>");
    }
}
