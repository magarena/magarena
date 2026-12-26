package magic.data;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import magic.model.MagicSubType;

/** The plural of the nouns in rules text, which are the types and what can have them. */
public class EnglishPlural {

    private static final List<String> NOUNS = Arrays.asList(
        "artifact", "creature", "enchantment", "land", "planeswalker", "permanent", "token", "card", "spell"
    );

    private static final Map<String, String> IRREGULAR = new HashMap<>();
    static {
        IRREGULAR.put("Cyclops", "Cyclopes");
        IRREGULAR.put("Dwarf", "Dwarves");
        IRREGULAR.put("Elf", "Elves");
        IRREGULAR.put("Fungus", "Fungi");
        IRREGULAR.put("Homunculus", "Homunculi");
        IRREGULAR.put("Locus", "Loci");
        IRREGULAR.put("Nautilus", "Nautiluses");
        IRREGULAR.put("Octopus", "Octopuses");
        IRREGULAR.put("Ox", "Oxen");
        IRREGULAR.put("Pegasus", "Pegasi");
        IRREGULAR.put("Werewolf", "Werewolves");
        IRREGULAR.put("Wolf", "Wolves");
    }

    // as are the others that end with "s", such as "Plains" and "Aurochs", and with "folk" or "fish"
    private static final Set<String> SAME_FOR_SEVERAL = new HashSet<>(Arrays.asList(
        "Aetherborn", "Eldrazi", "Equipment", "Kavu", "Kithkin", "Kor", "Myr", "Samurai", "Sheep", "Spawn"
    ));

    // in lower case
    private static final Map<String, String> SINGULARS = new HashMap<>();
    static {
        NOUNS.forEach(EnglishPlural::addSingular);
        for (final MagicSubType subType : MagicSubType.values()) {
            addSingular(subType.toString());
        }
    }

    private static void addSingular(final String noun) {
        SINGULARS.put(plural(noun).toLowerCase(Locale.ENGLISH), noun.toLowerCase(Locale.ENGLISH));
    }

    /** the word for several of a type, or of one of the other nouns */
    public static String plural(final String noun) {
        if (IRREGULAR.containsKey(noun)) {
            return IRREGULAR.get(noun);
        } else if (SAME_FOR_SEVERAL.contains(noun) || noun.matches(".*(s|folk|fish)")) {
            return noun;
        } else if (noun.matches(".*[^aeiou]y")) {
            return noun.substring(0, noun.length() - 1) + "ies";
        } else if (noun.matches(".*(x|ch|sh)")) {
            return noun + "es";
        } else {
            return noun + "s";
        }
    }

    /** the word in lower case, for one if it is the plural of a known noun */
    public static String singular(final String word) {
        final String lower = word.toLowerCase(Locale.ENGLISH);
        return SINGULARS.getOrDefault(lower, lower);
    }

    /** Changes a description of several permanents or cards to that of any one of them, to be shown to the player. */
    public static String describeOne(final String description) {
        final String[] parts = description.split(" named ", 2);
        final StringBuilder one = new StringBuilder();
        for (final String word : parts[0].split(" ")) {
            final boolean hasComma = word.endsWith(",");
            one.append(one.length() == 0 ? "" : " ")
                .append(singular(hasComma ? word.substring(0, word.length() - 1) : word))
                .append(hasComma ? "," : "");
        }
        parts[0] = one.toString()
            .replaceAll("\\bthat each share\\b", "that shares")
            .replaceAll("\\bon them\\b", "on it")
            .replaceAll("\\band(/or)?\\b(?! control)", "or");
        return String.join(" named ", parts);
    }
}
