package magic.grammar;

import java.util.List;

import magic.exception.ScriptParseException;
import magic.model.MagicAbilityStore;

/**
 * Grammar for "[permanents] get +N/+N and have [abilities]", which may only be true
 * "as long as" or "unless" there is some condition.
 * <p>
 * This only describes the sentence, {@link StaticBuilder} decides what it means.
 * As in {@link TriggerGrammar}, every sentence must have exactly one derivation.
 * <p>
 * An ability in quotes is a sentence of its own that is parsed separately.
 */
public final class StaticGrammar {

    private static final String START = "Static";

    private static final Grammar GRAMMAR = create();
    private static final EarleyParser PARSER = new EarleyParser(GRAMMAR, START);

    private StaticGrammar() {}

    /**
     * Returns the only way to read the text, or null if there is none.
     * Throws ScriptParseException if there is more than one way.
     */
    public static Match match(final String text) {
        final List<ParseTree> trees = parse(text);
        if (trees.size() > 1) {
            throw new ScriptParseException("ambiguous static ability \"" + text + "\"\n  " + trees.get(0) + "\n  " + trees.get(1));
        }
        return trees.isEmpty() ? null : new Match(trees.get(0));
    }

    static List<ParseTree> parse(final String text) {
        return PARSER.parse(text);
    }

    static Grammar getGrammar() {
        return GRAMMAR;
    }

    public static final class Match {
        private final ParseTree tree;

        private Match(final ParseTree aTree) {
            tree = aTree;
        }

        /** Throws ScriptParseException if it has a part that is not supported. */
        public void addAbility(final MagicAbilityStore store) {
            StaticBuilder.build(tree.child("sentence"), store);
        }
    }

    private static Grammar create() {
        final Grammar g = new Grammar();
        CommonRules.addTo(g);
        ConditionGrammar.addTo(g);
        affected(g);
        abilities(g);
        addCountedTo(g);
        amounts(g);

        g.rule(START, "<sentence:Sentence>", "<sentence:Sentence> .");
        g.labelled("Sentence", StaticBuilder.Kind.Always, "<affected:Affected> <effect:Effect>");
        g.labelled("Sentence", StaticBuilder.Kind.AsLongAs, "<affected:Affected> <effect:Effect> as long as <condition:Conditions>");
        g.labelled("Sentence", StaticBuilder.Kind.AsLongAs, "as long as <condition:Conditions> , <affected:Affected> <effect:Effect>");
        g.labelled("Sentence", StaticBuilder.Kind.Unless, "<affected:Affected> <effect:Effect> unless <condition:Conditions>");
        g.labelled("Sentence", StaticBuilder.Kind.ForEach, "<affected:Affected> <Get> <pt:PT> for each <amount:Counted>");
        g.labelled("Sentence", StaticBuilder.Kind.WhereX, "<affected:Affected> <Get> <pt:XPT> , where x is <amount:Amounts>");
        g.labelled("Sentence", StaticBuilder.Kind.Paired, "as long as sn is paired with another creature , <Pair> <effect:Effect>");
        g.rule("Pair", "both creatures", "each of those creatures");
        return g.validate();
    }

    private static void affected(final Grammar g) {
        g.rule("Affected", "sn", "it", "<Attached>", "<Group>");

        g.rule("Group",
            "<SomeOfGroup>",
            "all <SomeOfGroup>",
            "other <SomeOfGroup>",
            "each <EachOfGroup>",
            "each other <EachOfGroup>"
        );
        // "you control" may come before or after the other qualifier
        g.rule("SomeOfGroup",
            "<GroupNouns>",
            "<GroupNouns> <Control>",
            "<GroupNouns> <GroupQualifier>",
            "<GroupNouns> <Control> <GroupQualifier>",
            "<GroupNouns> <GroupQualifier> <Control>"
        );
        g.rule("GroupNouns", "<BarePermanents>", "<BarePermanents> and <BarePermanents>", "<SubType> or <SubType> <PermanentTypes>");
        g.rule("GroupQualifier",
            "<PermanentQualifier>",
            "with power or toughness <Number> <Bound>",
            "with power less than sn's power",
            "blocking or blocked by sn"
        );
        g.rule("EachOfGroup", "<Permanent>", "<PermanentCores> <ThatIs>", "<PermanentCores> <Control> <ThatIs>");
        g.rule("ThatIs",
            "that's <An> <SubType>",
            "that's <An> <SubType> or <An> <SubType>",
            "that's <An> <SubType> , <An> <SubType> , or <An> <SubType>"
        );
    }

    private static void abilities(final Grammar g) {
        g.terminal("PT", Terminal.token(s -> s.matches("[+-][0-9]+/[+-][0-9]+"), "+1/+1", "-2/-0", "+0/+3"));
        g.terminal("XPT", Terminal.token(s -> s.matches("[+-][x0]/[+-][x0]"), "+x/+x", "-x/-0"));
        g.terminal("Get", CommonRules.words("get", "gets"));
        g.terminal("Have", CommonRules.words("have", "has"));
        g.terminal("Quoted", Terminal.quoted("\"When SN dies, draw a card.\"", "\"{T}: Draw a card.\""));
        g.terminal("ManaCost", Terminal.token(s -> s.matches("(\\{[0-9a-z/]+\\})+"), "{0}", "{2}"));

        g.rule("Effect", "<Get> <pt:PT>", "<Get> <pt:PT> <Separator> <abilities:Abilities>", "<abilities:Abilities>");
        g.rule("Separator", "and", ",", ", and");
        g.labelled("Abilities", StaticBuilder.HAVE, "<Have> <last:Ability>");
        g.rule("Abilities",
            "<last:Restriction>",
            "<abilities:Abilities> <Separator> <last:Ability>",
            "<abilities:Abilities> <Separator> <Have> <last:Ability>"
        );

        g.rule("Ability",
            "<ability:KeywordAbility>",
            "<ability:Restriction>",
            // these are two abilities
            "<ability:ProtectionFromColor> and <ability2:FromColor>"
        );
        g.labelled("Ability", StaticBuilder.QUOTED, "<ability:Quoted>");
        g.rule("KeywordAbility",
            "<Keyword>", "first strike", "double strike", "nonbasic landwalk",
            "annihilator <Number>", "afflict <Number>", "poisonous <Number>", "equip <ManaCost>",
            "<ProtectionFromColor>",
            "protection from all colors", "protection from multicolored", "protection from <BarePermanents>"
        );
        g.rule("ProtectionFromColor", "protection <FromColor>");
        g.rule("FromColor", "from <Color>");

        // also things that must or can be done, all of which stand without "have"
        g.rule("Restriction",
            "can't attack", "can't block", "can't attack or block", "can't block <SomeOfGroup>",
            "can't be blocked", "can't be blocked by <Blockers>", "can't be blocked except by <Blockers>",
            "can block only creatures with flying",
            "can attack as though <ItOrThey> didn't have defender",
            "can block creatures with shadow as though they didn't have shadow",
            "attack each combat if able", "attacks each combat if able",
            "doesn't untap during your untap step",
            "doesn't untap during its controller's untap step",
            "don't untap during their controllers' untap steps",
            "can't activate abilities",
            "its activated abilities can't be activated"
        );
        g.terminal("ItOrThey", CommonRules.words("it", "they"));
        g.rule("Blockers", "<SomeOfGroup>", "<SubTypes> or <SubTypes>", "artifact creatures and/or <Color> creatures");
    }

    /** Adds "Counted", what comes after "for each". Needs {@link ConditionGrammar#addTo}. */
    static void addCountedTo(final Grammar g) {
        g.rule("Counted",
            "<Permanent>",
            "other <Permanent>",
            "<BarePermanent> on the battlefield",
            "other <BarePermanent> on the battlefield",
            "<PermanentCores> on the battlefield named <Name>",
            "other <PermanentCores> on the battlefield named <Name>",
            "<SubType> attached to <Self>",
            "<CounterType> counter on <Self>",
            "<Card> in <CardZone>",
            "basic land type among lands you control"
        );
        g.rule("CardZone", "your hand", "your graveyard", "all graveyards", "your opponents' graveyards");
    }

    private static void amounts(final Grammar g) {
        g.rule("Amounts",
            "the number of <SomeOfGroup>",
            "the number of <SomeOfGroup> on the battlefield",
            "the number of <Cards> in <CardZone>",
            "the number of <SpellType> and <SpellType> cards in <CardZone>",
            "your life total"
        );
    }
}
