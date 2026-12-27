package magic.grammar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import magic.data.EnglishPlural;
import magic.model.MagicColor;
import magic.model.MagicCounterType;
import magic.model.MagicSubType;

/** Words and descriptions of permanents and cards that are used by more than one kind of sentence. */
final class CommonRules {

    private CommonRules() {}

    /** follows "has" or "with" */
    static final String BASE_PT = "base power and toughness <pt2:BasePT>";

    /** The type is an argument that {@link #counterType} reads. */
    static final String COUNTER = "<word1:CounterType> counter";
    static final String COUNTERS = COUNTER + "s";

    static final String NUMBER = "[0-9]+";

    static void addTo(final Grammar g) {
        vocabulary(g);
        verbs(g);
        powerAndToughness(g);
        keywords(g);
        references(g);
        permanents(g);
        cards(g);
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

    private static List<String> suffixed(final List<String> words, final String suffix) {
        final List<String> names = new ArrayList<>();
        for (final String word : words) {
            names.add(word + suffix);
        }
        return names;
    }

    private static List<String> plurals(final List<String> singulars) {
        return singulars.stream().map(EnglishPlural::plural).collect(Collectors.toList());
    }

    /** What power and toughness are ("BasePT"), and how they change. */
    private static void powerAndToughness(final Grammar g) {
        g.terminal("BasePT", Terminal.token(Terminal.matching(NUMBER + "/" + NUMBER), "1/1", "2/2", "0/1", "5/5"));
        // for static abilities, which treat numbers and X differently
        g.terminal("PT", Terminal.token(Terminal.matching(change("[+-]", "[+-]", NUMBER)), "+1/+1", "-2/-0", "+0/+3"));
        g.terminal("XPT", Terminal.token(Terminal.matching(change("[+-]", "[+-]", "[x0]")), "+x/+x", "-x/-0"));
        // for effects, which treat increases, decreases, and one of each differently
        final String either = "[0-9x]+";
        g.terminal("Increase", Terminal.token(Terminal.matching(change("\\+", "\\+", either)), "+1/+1", "+3/+0", "+x/+x", "+x/+0"));
        g.terminal("Decrease", Terminal.token(Terminal.matching(change("-", "-", either)), "-1/-1", "-2/-0", "-x/-x"));
        g.terminal("Mixed", Terminal.token(
            Terminal.matching(change("\\+", "-", either) + "|" + change("-", "\\+", either)), "+2/-2", "-1/+1", "+x/-x"
        ));
    }

    private static String change(final String powerSign, final String toughnessSign, final String amount) {
        return powerSign + amount + "/" + toughnessSign + amount;
    }

    /** One or several counters: "a +1/+1 counter" or "two +1/+1 counters", where amounts is the rule for how many. */
    static String[] counters(final String before, final String amounts, final String counter, final String after) {
        return new String[]{
            before + " <amount:An> " + counter + " " + after,
            before + " <amount:" + amounts + "> " + counter + "s " + after
        };
    }

    /** At least that many counters: "a +1/+1 counter" or "two or more +1/+1 counters". */
    static String[] countersAtLeast(final String before, final String after) {
        return new String[]{
            before + " <An> " + COUNTER + " " + after,
            before + " <amount:Amount> or more " + COUNTERS + " " + after
        };
    }

    static MagicCounterType counterType(final ParseTree tree) {
        return MagicCounterType.getCounterRaw(tree.capture("word1"));
    }

    /** Either form of each verb, such as "Draw" for "draw" and "draws". */
    private static void verbs(final Grammar g) {
        for (final String verb : new String[]{
            "become", "create", "deal", "discard", "draw", "enter", "fight", "gain", "get", "lose", "put", "reveal", "sacrifice", "take", "win"
        }) {
            g.terminal(verbName(verb), words(verb, verb + "s"));
        }
    }

    private static String verbName(final String verb) {
        return verb.substring(0, 1).toUpperCase(Locale.ENGLISH) + verb.substring(1);
    }

    static String eitherForm(final String verb) {
        return "<" + verbName(verb) + ">";
    }

    private static void vocabulary(final Grammar g) {
        final List<String> types = Arrays.asList("artifact", "creature", "enchantment", "land", "planeswalker");
        g.terminal("An", words("a", "an"));
        g.terminal("Color", Terminal.words(colors("")));
        g.terminal("NonColor", Terminal.words(colors("non")));
        g.terminal("SubType", Terminal.words(subTypes()));
        final List<String> creatureTypes = new ArrayList<>();
        for (final MagicSubType subType : MagicSubType.ALL_CREATURES) {
            creatureTypes.add(subType.toString());
        }
        g.terminal("CreatureType", Terminal.words(creatureTypes));
        g.terminal("SubTypes", Terminal.words(plurals(subTypes())));
        // not "Merfolk", which is the same for several
        final List<String> singular = subTypes();
        singular.removeAll(plurals(subTypes()));
        g.terminal("SingularSubType", Terminal.words(singular));
        g.terminal("NonSubType", Terminal.words(prefixed("non-", subTypes())));
        g.terminal("PermanentType", Terminal.words(types));
        g.terminal("PermanentTypes", Terminal.words(plurals(types)));
        g.terminal("NonPermanentType", Terminal.words(prefixed("non", types)));
        g.terminal("SpellType", words("instant", "sorcery"));
        // what "that creature" and "that creature's" can be about
        final List<String> permanents = Arrays.asList("creature", "permanent", "artifact", "land", "enchantment");
        g.terminal("PermanentThing", Terminal.words(permanents));
        g.terminal("PermanentThingsOwn", Terminal.words(suffixed(permanents, "'s")));
        final List<String> things = new ArrayList<>(permanents);
        things.add("spell");
        g.terminal("Thing", Terminal.words(things));
        g.terminal("ThingsOwn", Terminal.words(suffixed(things, "'s")));
        g.terminal("Quality", words("legendary", "snow", "multicolored", "colorless"));
        final List<String> statuses = new ArrayList<>(Arrays.asList("basic", "nonbasic", "nonlegendary", "nonsnow"));
        g.terminal("CardStatus", Terminal.words(statuses));
        statuses.addAll(Arrays.asList("nontoken", "face-down", "face-up", "equipped", "enchanted", "tapped", "untapped", "attacking", "nonattacking",
            "blocking", "blocked", "unblocked", "monocolored", "historic"));
        g.terminal("Status", Terminal.words(statuses));
        g.terminal("Number", Terminal.token(Terminal.matching(NUMBER), "0", "3", "20"));
        g.terminal("Count", words("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
            "eleven", "twelve", "thirteen", "fourteen", "fifteen", "twenty"));
        g.terminal("CounterType", Terminal.token(
            Terminal.matching(change("[+-]", "[+-]", NUMBER) + "|[a-z]+"), "+1/+1", "-1/-1", "ice", "loyalty"
        ));
        g.terminal("Pronoun", words("it", "him", "her"));
        // proper names keep their capitals, which tells them apart from the rest of the sentence
        g.terminal("NameWord", Terminal.cased(
            Terminal.matching("[A-Z].*|of|the"), "Biovisionary", "Eight-and-a-Half-Tails", "Kookus"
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

    private static void keywords(final Grammar g) {
        final Map<Boolean, List<String>> names = KeywordGrammar.byName().keySet().stream()
            // has a rule of its own for cards, as it must be payable
            .filter(name -> !name.equals("scavenge"))
            .collect(Collectors.partitioningBy(name -> name.contains(" ")));
        g.terminal("KeywordWord", Terminal.words(names.get(false)));
        g.rule("Keyword", "<KeywordWord>");
        g.rule("Keyword", names.get(true).toArray(new String[0]));

        g.labelled("HasKeyword", Quality.WITH, "<keyword:Keyword>");
        g.rule("HasKeywords", "<is:HasKeyword>");
        g.labelled("HasKeywords", Quality.EITHER, "<is:HasKeyword> or <or:HasKeyword>");
        list(g, "HasKeywords", "HasKeyword", "or");
        g.rule("KeywordQualifier", "with <is:HasKeywords>");
        g.labelled("KeywordQualifier", Quality.WITHOUT, "without <not:HasKeywords>");
    }

    /**
     * What is mentioned before, for which {@link ReferenceResolver} finds out what it is. Text can also name it as SN or RN,
     * which do not have a label as there is nothing to find out.
     */
    private static void references(final Grammar g) {
        g.rule("SN", "sn");
        g.labelled("SN", Reference.Source, "this <Thing>");
        g.rule("SNs", "sn's");
        g.labelled("SNs", Reference.Source, "this <ThingsOwn>");

        g.rule("ThatPlayer", "rn");
        thatPlayer(g, "ThatPlayer");
        g.rule("ThatPermanent", "rn");
        g.labelled("ThatPermanent", Reference.Permanent, "that <PermanentThing>");
        g.rule("ThatPlayerOrPermanent", "rn");
        thatPlayer(g, "ThatPlayerOrPermanent");
        g.labelled("ThatPlayerOrPermanent", Reference.Permanent, "that <PermanentThing>");
        g.rule("ThatSpell", "rn");
        g.labelled("ThatSpell", Reference.Spell, "that spell");
        g.labelled("ThatSpell", Reference.Spell, "that ability");
        g.labelled("ThatSpell", Reference.Spell, "that spell or ability");

        g.rule("ThatPermanents", "rn's");
        g.labelled("ThatPermanents", Reference.Permanent, "that <PermanentThingsOwn>");
        // what has a controller
        g.rule("ThatThings", "rn's");
        thatThings(g, "ThatThings");
        thatThings(g, "ThatTargets");
        g.rule("ThatPayer", "rn");
        g.labelled("ThatPayer", Reference.Payer, "that player");
        // in a sentence that is about it from the start
        g.rule("SameThing", "rn");
        g.labelled("SameThing", Reference.Same, "that <Thing>");
    }

    private static void thatPlayer(final Grammar g, final String name) {
        g.labelled(name, Reference.Player, "that player");
        g.labelled(name, Reference.Player, "that opponent");
    }

    private static void thatThings(final Grammar g, final String name) {
        g.labelled(name, Reference.Permanent, "that <PermanentThingsOwn>");
        g.labelled(name, Reference.Spell, "that spell's");
        g.labelled(name, Reference.Spell, "that ability's");
        g.labelled(name, Reference.Spell, "that spell or ability's");
    }

    private static void permanents(final Grammar g) {
        g.rule("OtherPermanent", "<Attached>", "<APermanent>");
        g.rule("SinglePermanent", "<SN>", "<OtherPermanent>");
        g.rule("Attached", "equipped creature", "enchanted <PermanentNoun>", "enchanted wall", "enchanted mountain");
        // "other" by itself is always other than SN
        g.rule("Excepted", "<SN>", "<Attached>");
        g.rule("APermanent", "<An> <Permanent>", "another <Permanent>");
        described(g, "");
        described(g, "s");

        g.labelled("PermanentQualifier", Quality.ENCHANTED, "that is enchanted");
        // only for several, as with one the comma in "if equipped creature is nonblack, ..." ends the condition
        g.rule("PermanentCores", "<is:NonAdjective> , <and:NonAdjective> <head:PermanentHeads>");
        g.rule("EitherPermanents", "<is:EitherColor> <head:PermanentHeads>");
        g.labelled("EitherColor", Quality.EITHER, "<is:Color> and/or <or:Color>");
        // in "Elf or Soldier creatures" only the last word shows that there are several
        g.labelled("EitherPermanents", Quality.EITHER, "<is:SingularCore> or <or:PermanentCores>");
        g.rule("SingularCore", "<head:SingularHead>");
        g.rule("SingularHead", "<subtype:SingularSubType>");
        for (final String counters : countersAtLeast("with", "on them")) {
            g.labelled("PermanentQualifiers", Quality.COUNTERS, counters);
        }

        g.rule("PermanentAdjectives", "<is:PermanentAdjective>", "<others:PermanentAdjectives> <is:PermanentAdjective>");
        g.rule("PermanentAdjective", "<subtype:SubType>", "<is:PermanentType>", "<is:NotNoun>");
        // adjectives that cannot be a noun as well
        g.rule("NotNoun", "<is:Color>", "<is:NonAdjective>", "<is:Quality>", "<is:Status>");
        g.labelled("NotNoun", Quality.EITHER, "<is:Color> or <or:Color>");
        g.labelled("NotNoun", Quality.EITHER, "<is:AttackingWord> or <or:BlockingWord>");
        g.terminal("AttackingWord", words("attacking"));
        g.terminal("BlockingWord", words("blocking"));
        g.labelled("Control", Quality.YOU_CONTROL, "you control");
        g.labelled("Control", Quality.OPPONENT_CONTROLS, "an opponent controls");
        g.labelled("Control", Quality.OPPONENT_CONTROLS, "your opponents control");
        g.labelled("Control", Quality.OPPONENT_CONTROLS, "you don't control");
        g.labelled("Control", Quality.THAT_PLAYER_CONTROLS, "that player controls");
        g.rule("Bound", "or less", "or greater");

        // cannot be a noun, so a comma after it does not end the description
        g.rule("NonAdjective", "<is:NonColor>", "<is:NonSubType>", "<is:NonPermanentType>");
        g.rule("Name", "<NameWord>", "<Name> <NameWord>");
        g.rule("Amount", "<Count>", "<Number>");
    }

    /**
     * Adds the rules for one permanent, or those for several, which are the same with an "s" at the end of the name:
     * "Permanent" is anything that can be said about it, "BarePermanent" is without who controls it,
     * "ControlledPermanent" is with it, "EitherPermanent" is without what comes after the noun,
     * and "PermanentCore" is without "or" as well.
     */
    private static void described(final Grammar g, final String s) {
        final String nouns = "EitherPermanent" + s;
        final String qualifier = "PermanentQualifier" + s;
        g.rule("Permanent" + s, "<is:BarePermanent" + s + ">", "<is:ControlledPermanent" + s + ">");
        bare(g, "BarePermanent" + s, nouns, qualifier);
        controlled(g, "ControlledPermanent" + s, nouns, qualifier);

        // the only place where nouns are joined, so "Wolf or Werewolf" is always two whole descriptions
        final String core = "PermanentCore" + s;
        g.rule(nouns, "<is:" + core + ">");
        g.labelled(nouns, Quality.EITHER, "<is:" + core + "> or <or:" + core + ">");
        final String head = "<head:PermanentHead" + s + ">";
        g.rule(core, head, "<adjectives:PermanentAdjectives> " + head);
        g.rule("PermanentHead" + s, "<noun:PermanentNoun" + s + ">", "<subtype:SubType" + s + ">", "token" + s);
        g.rule("PermanentNoun" + s, "permanent" + s, "<is:PermanentType" + s + ">");

        g.labelled(qualifier, Quality.POWER, "with power <number:Number> <bound:Bound>");
        g.labelled(qualifier, Quality.TOUGHNESS, "with toughness <number:Number> <bound:Bound>");
        g.labelled(qualifier, Quality.MANA_COST, "with converted mana cost <number:Number> <bound:Bound>");
        g.rule(qualifier, "<is:KeywordQualifier>");
        for (final String counters : countersAtLeast("with", "on it")) {
            g.labelled(qualifier, Quality.COUNTERS, counters);
        }
        g.labelled(qualifier, Quality.NAMED, "named <name:Name>");
    }

    private static void cards(final Grammar g) {
        // what can be said about a spell as well
        g.rule("SpellAdjectives", "<is:SpellAdjective>", "<others:SpellAdjectives> <is:SpellAdjective>");
        g.rule("SpellAdjective", "<is:SpellQuality>");
        g.rule("SpellAdjective", "<is:CardStatus>", "<is:NonAdjective> , <and:NonAdjective>");
        g.labelled("SpellAdjective", Quality.EITHER, "<is:SpellQuality> or <or:SpellQuality>");
        list(g, "SpellAdjective", "SpellQuality", "or");
        g.rule("SpellQuality",
            "<is:Color>", "<is:NonColor>", "<is:SubType>", "<is:NonSubType>",
            "<is:PermanentType>", "<is:NonPermanentType>", "<is:SpellType>", "<is:Quality>", "historic"
        );
        g.terminal("PermanentWord", words("permanent"));

        describedCards(g, "");
        describedCards(g, "s");
        for (final String and : new String[]{"and", "and/or"}) {
            g.labelled("AdjectiveOfCards", Quality.EITHER, "<is:SpellQuality> " + and + " <or:SpellQuality>");
        }
        g.labelled("CardOrSpellQualifier", Quality.MANA_COST, "with converted mana cost <number:Number>");
        g.labelled("CardOrSpellQualifier", Quality.MANA_COST, "with converted mana cost <number:Number> <bound:Bound>");
        g.rule("CardOrSpellQualifier", "<is:KeywordQualifier>");
        g.rule("QualifierOfCard", "<is:CardOrSpellQualifier>");
        g.labelled("QualifierOfCard", Quality.POWER, "with power <number:Number> <bound:Bound>");
        g.labelled("QualifierOfCard", Quality.SCAVENGE, "with scavenge");
        g.labelled("QualifierOfCard", Quality.BASIC_LAND_TYPE, "with a basic land type");
        g.labelled("QualifierOfCard", Quality.NAMED, "named <name:Name>");

        g.rule("AGraveyard", "your graveyard", "a graveyard", "an opponent's graveyard");
        g.rule("Graveyards", "your graveyard", "all graveyards", "your opponents' graveyards");
    }

    /** Adds the rules for one card, or for several: "Card" is any of them, and "CertainCard" is one with some quality. */
    private static void describedCards(final Grammar g, final String s) {
        final String head = "<head:CardWord" + s + ">";
        final String adjectives = "<adjectives:AdjectivesOfCard" + s + "> ";
        g.terminal("CardWord" + s, words("card" + s));
        g.rule("Card" + s, head, "<is:CertainCard" + s + ">");
        g.rule("CertainCard" + s, adjectives + head, head + " <has:QualifierOfCard>", adjectives + head + " <has:QualifierOfCard>");
        g.rule("AdjectivesOfCard" + s, "<is:AdjectiveOfCard" + s + ">", "<others:AdjectivesOfCard" + s + "> <is:AdjectiveOfCard" + s + ">");
        g.rule("AdjectiveOfCard" + s, "<is:SpellAdjective>", "<is:PermanentWord>");
    }

    /** Adds the nouns with or without a qualifier. */
    static void bare(final Grammar g, final String name, final String nouns, final String qualifier) {
        g.rule(name, "<is:" + nouns + ">", "<is:" + nouns + "> <has:" + qualifier + ">");
    }

    /** Likewise for those of a player, which may be said before or after the qualifier. */
    static void controlled(final Grammar g, final String name, final String nouns, final String qualifier) {
        g.rule(name,
            "<is:" + nouns + "> <who:Control>",
            "<is:" + nouns + "> <who:Control> <has:" + qualifier + ">",
            "<is:" + nouns + "> <has:" + qualifier + "> <who:Control>"
        );
    }
}
