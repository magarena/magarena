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

    /** Adds a list of three or more of the item, such as "artifact, creature, or land". It is about any of them. */
    static void list(final Grammar g, final String name, final String item, final String conjunction) {
        final String rest = name + "Rest";
        final String is = "<is:" + item + "> ";
        final String last = conjunction + " <or:" + item + ">";
        g.labelled(name, Quality.EITHER, is + ", <or:" + rest + ">");
        g.labelled(rest, Quality.EITHER, is + ", " + last);
        g.labelled(rest, Quality.EITHER, is + last);
        g.labelled(rest, Quality.EITHER, is + ", <or:" + rest + ">");
    }

    private static void permanents(final Grammar g) {
        g.rule("OtherPermanent", "<Attached>", "<APermanent>");
        g.rule("SinglePermanent", "sn", "<OtherPermanent>");
        g.rule("Attached", "equipped creature", "enchanted <PermanentNoun>");
        g.rule("APermanent", "<An> <Permanent>", "another <Permanent>");

        // "you control" may come before or after the other qualifier
        g.rule("Permanent",
            "<is:BarePermanent>",
            "<is:PermanentCores> <who:Control>",
            "<is:PermanentCores> <who:Control> <has:PermanentQualifier>",
            "<is:PermanentCores> <has:PermanentQualifier> <who:Control>"
        );
        g.rule("BarePermanent", "<is:PermanentCores>", "<is:PermanentCores> <has:PermanentQualifier>");
        // the only place where nouns are joined, so "Wolf or Werewolf" is always two whole descriptions
        g.rule("PermanentCores", "<is:PermanentCore>");
        g.labelled("PermanentCores", Quality.EITHER, "<is:PermanentCore> or <or:PermanentCore>");
        g.rule("PermanentCore", "<head:PermanentHead>", "<adjectives:PermanentAdjectives> <head:PermanentHead>");
        g.rule("PermanentHead", "<noun:PermanentNoun>", "<subtype:SubType>", "token");
        g.rule("PermanentNoun", "permanent", "<is:PermanentType>");
        g.rule("PermanentAdjectives", "<is:PermanentAdjective>", "<others:PermanentAdjectives> <is:PermanentAdjective>");
        g.rule("PermanentAdjective", "<subtype:SubType>", "<is:PermanentType>", "<is:NotNoun>");
        // adjectives that cannot be a noun as well
        g.rule("NotNoun", "<is:Color>", "<is:NonAdjective>", "<is:Quality>", "<is:Status>");
        g.labelled("NotNoun", Quality.EITHER, "<is:Color> or <or:Color>");
        g.labelled("NotNoun", Quality.EITHER, "<is:AttackingWord> or <or:BlockingWord>");
        g.terminal("AttackingWord", words("attacking"));
        g.terminal("BlockingWord", words("blocking"));
        g.labelled("PermanentQualifier", Quality.POWER, "with power <number:Number> <bound:Bound>");
        g.labelled("PermanentQualifier", Quality.TOUGHNESS, "with toughness <number:Number> <bound:Bound>");
        g.labelled("PermanentQualifier", Quality.MANA_COST, "with converted mana cost <number:Number> <bound:Bound>");
        g.labelled("PermanentQualifier", Quality.WITH, "with <keyword:Keyword>");
        g.labelled("PermanentQualifier", Quality.LEVEL_UP, "with level up");
        g.labelled("PermanentQualifier", Quality.WITHOUT, "without <keyword:Keyword>");
        g.labelled("PermanentQualifier", Quality.WITH, "with <keyword:Keyword> or <keyword2:Keyword>");
        g.labelled("PermanentQualifier", Quality.WITHOUT, "without <keyword:Keyword> or <keyword2:Keyword>");
        g.labelled("PermanentQualifier", Quality.COUNTERS, "with <An> <counter:CounterType> counter on it");
        g.labelled("PermanentQualifier", Quality.COUNTERS, "with <amount:Amount> or more <counter:CounterType> counters on it");
        g.labelled("PermanentQualifier", Quality.NAMED, "named <name:Name>");
        g.labelled("PermanentQualifier", Quality.ENCHANTED, "that is enchanted");
        g.labelled("Control", Quality.YOU_CONTROL, "you control");
        g.labelled("Control", Quality.OPPONENT_CONTROLS, "an opponent controls");
        g.labelled("Control", Quality.OPPONENT_CONTROLS, "your opponents control");
        g.labelled("Control", Quality.OPPONENT_CONTROLS, "you don't control");
        g.labelled("Control", Quality.THAT_PLAYER_CONTROLS, "that player controls");
        g.rule("Bound", "or less", "or greater");

        g.rule("Permanents",
            "<BarePermanents>",
            "<BarePermanents> named <Name>",
            "<Color> and/or <Color> <PermanentsHead>"
        );
        g.rule("BarePermanents",
            "<PermanentsHead>",
            "<PermanentAdjectives> <PermanentsHead>",
            "<NonAdjective> , <NonAdjective> <PermanentsHead>"
        );
        // cannot be a noun, so a comma after it does not end the description
        g.rule("NonAdjective", "<is:NonColor>", "<is:NonSubType>", "<is:NonPermanentType>");
        g.rule("Name", "<NameWord>", "<Name> <NameWord>");
        g.rule("Amount", "<Count>", "<Number>");
        g.rule("PermanentsHead", "permanents", "tokens", "<PermanentTypes>", "<SubTypes>");
    }
}
