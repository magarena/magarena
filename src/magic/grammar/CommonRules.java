package magic.grammar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import magic.model.MagicColor;
import magic.model.MagicSubType;

/** Words and descriptions of permanents that are used by more than one kind of sentence. */
final class CommonRules {

    private CommonRules() {}

    static void addTo(final Grammar g) {
        vocabulary(g);
        permanents(g);
    }

    static Terminal words(final String... words) {
        return Terminal.words(Arrays.asList(words));
    }

    private static List<String> subTypes() {
        final List<String> names = new ArrayList<>();
        for (final MagicSubType subType : MagicSubType.values()) {
            names.add(subType.toString());
        }
        return names;
    }

    private static List<String> colors(final String prefix) {
        final List<String> names = new ArrayList<>();
        for (final MagicColor color : MagicColor.values()) {
            names.add(prefix + color.getName());
        }
        return names;
    }

    private static List<String> prefixed(final String prefix, final List<String> words) {
        final List<String> names = new ArrayList<>();
        for (final String word : words) {
            names.add(prefix + word);
        }
        return names;
    }

    private static List<String> plurals(final List<String> singulars) {
        final List<String> names = new ArrayList<>();
        for (final String word : singulars) {
            if (word.endsWith("s") || word.matches("Aetherborn|Eldrazi|Equipment|Kavu|Kithkin|Kor|Merfolk|Myr|Spawn|Treefolk")) {
                names.add(word);
            } else if (word.matches("Dwarf|Elf|Wolf|Werewolf")) {
                names.add(word.substring(0, word.length() - 1) + "ves");
            } else if (word.matches("Ally|Mercenary")) {
                names.add(word.substring(0, word.length() - 1) + "ies");
            } else {
                names.add(word + "s");
            }
        }
        return names;
    }

    private static void vocabulary(final Grammar g) {
        final List<String> types = Arrays.asList("artifact", "creature", "enchantment", "land", "planeswalker");
        g.terminal("An", words("a", "an"));
        g.terminal("Color", Terminal.words(colors("")));
        g.terminal("NonColor", Terminal.words(colors("non")));
        g.terminal("SubType", Terminal.words(subTypes()));
        g.terminal("SubTypes", Terminal.words(plurals(subTypes())));
        g.terminal("NonSubType", Terminal.words(prefixed("non-", subTypes())));
        g.terminal("PermanentType", Terminal.words(types));
        g.terminal("PermanentTypes", Terminal.words(plurals(types)));
        g.terminal("NonPermanentType", Terminal.words(prefixed("non", types)));
        g.terminal("SpellType", words("instant", "sorcery"));
        g.terminal("Quality", words("legendary", "snow", "multicolored", "colorless"));
        g.terminal("Status", words("nontoken", "face-down", "face-up", "equipped", "enchanted", "tapped", "untapped", "attacking", "nonattacking",
            "blocking", "blocked", "unblocked", "basic", "nonbasic", "nonlegendary", "nonsnow", "monocolored", "historic"));
        g.terminal("Keyword", words(
            "flying", "trample", "infect", "shadow", "defender", "haste", "vigilance", "reach",
            "deathtouch", "lifelink", "menace", "hexproof", "indestructible", "horsemanship", "fear",
            "shroud", "intimidate", "wither", "skulk", "flanking", "flash", "undying", "persist", "exalted", "extort",
            "melee", "myriad", "dethrone", "modular", "fading", "plainswalk", "islandwalk", "swampwalk", "mountainwalk", "forestwalk"
        ));
        g.terminal("Number", Terminal.token(s -> s.matches("[0-9]+"), "0", "3", "20"));
        g.terminal("Count", words("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
            "eleven", "twelve", "thirteen", "fourteen", "fifteen", "twenty"));
        g.terminal("CounterType", Terminal.token(
            s -> s.matches("[+-][0-9]+/[+-][0-9]+|[a-z]+"), "+1/+1", "-1/-1", "ice", "loyalty"
        ));
        g.terminal("Pronoun", words("it", "him", "her"));
        // proper names keep their capitals, which tells them apart from the rest of the sentence
        g.terminal("NameWord", Terminal.cased(
            s -> s.matches("[A-Z].*|of|the"), "Biovisionary", "Eight-and-a-Half-Tails", "Kookus"
        ));
    }

    private static void permanents(final Grammar g) {
        g.rule("OtherPermanent", "this creature", "<Attached>", "<APermanent>");
        g.rule("SinglePermanent", "sn", "<OtherPermanent>");
        g.rule("Attached", "equipped creature", "enchanted <PermanentNoun>");
        g.rule("APermanent", "<An> <Permanent>", "another <Permanent>");

        // "you control" may come before or after the other qualifier
        g.rule("Permanent",
            "<BarePermanent>",
            "<PermanentCores> <Control>",
            "<PermanentCores> <Control> <PermanentQualifier>",
            "<PermanentCores> <PermanentQualifier> <Control>"
        );
        g.rule("BarePermanent", "<PermanentCores>", "<PermanentCores> <PermanentQualifier>");
        // the only place where nouns are joined, so "Wolf or Werewolf" is always two whole descriptions
        g.rule("PermanentCores", "<PermanentCore>", "<PermanentCore> or <PermanentCore>");
        g.rule("PermanentCore", "<PermanentHead>", "<PermanentAdjectives> <PermanentHead>");
        g.rule("PermanentHead", "<PermanentNoun>", "<SubType>", "token");
        g.rule("PermanentNoun", "permanent", "<PermanentType>");
        g.rule("PermanentAdjectives", "<PermanentAdjective>", "<PermanentAdjectives> <PermanentAdjective>");
        g.rule("PermanentAdjective",
            "<Color>", "<Color> or <Color>", "<NonColor>", "<SubType>", "<NonSubType>",
            "<PermanentType>", "<NonPermanentType>", "<Quality>", "<Status>", "attacking or blocking"
        );
        g.rule("PermanentQualifier",
            "with power <Number> <Bound>",
            "with toughness <Number> <Bound>",
            "with converted mana cost <Number> <Bound>",
            "with <Keyword>",
            "with level up",
            "without <Keyword>",
            "with <Keyword> or <Keyword>",
            "without <Keyword> or <Keyword>",
            "with <An> <CounterType> counter on it",
            "with <Amount> or more <CounterType> counters on it",
            "named <Name>",
            "that is enchanted"
        );
        g.rule("Control", "you control", "an opponent controls", "your opponents control", "you don't control");
        g.rule("Bound", "or less", "or greater");

        g.rule("Permanents",
            "<BarePermanents>",
            "<BarePermanents> named <Name>",
            "<Color> and/or <Color> <PermanentsHead>"
        );
        g.rule("BarePermanents",
            "<PermanentsHead>",
            "<PermanentAdjectives> <PermanentsHead>",
            "<NonAdjective> , <PermanentAdjectives> <PermanentsHead>"
        );
        // cannot be a noun, so a comma after it does not end the description
        g.rule("NonAdjective", "<NonColor>", "<NonSubType>", "<NonPermanentType>");
        g.rule("Name", "<NameWord>", "<Name> <NameWord>");
        g.rule("Amount", "<Count>", "<Number>");
        g.rule("PermanentsHead", "permanents", "tokens", "<PermanentTypes>", "<SubTypes>");
    }
}
