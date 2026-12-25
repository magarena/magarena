package magic.grammar;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAbilityStore;
import magic.model.MagicSubType;
import magic.model.RuleMatch;

/**
 * Grammar for keyword abilities, such as "Cycling {2}", or a list of them, such as "Flying, haste".
 * <p>
 * Every keyword is labelled with its ability, and the names of its captures are those
 * of the arguments of that ability. As in {@link TriggerGrammar}, every sentence must
 * have exactly one derivation.
 */
public final class KeywordGrammar {

    private static final String START = "Keywords";

    /** Keywords that are nothing but their name, which is also the name of the ability. */
    private static final Set<MagicAbility> NAME_ONLY = EnumSet.of(
        MagicAbility.Ascend, MagicAbility.BattleCry, MagicAbility.Cascade, MagicAbility.Changeling,
        MagicAbility.Conspire, MagicAbility.Deathtouch, MagicAbility.Defender, MagicAbility.Dethrone,
        MagicAbility.Devoid, MagicAbility.DoubleStrike, MagicAbility.Evolve, MagicAbility.Exalted,
        MagicAbility.Exploit, MagicAbility.Extort, MagicAbility.Fear, MagicAbility.FirstStrike,
        MagicAbility.Flanking, MagicAbility.Flash, MagicAbility.Flying, MagicAbility.Forestwalk,
        MagicAbility.Haste, MagicAbility.Haunt, MagicAbility.Hexproof, MagicAbility.Horsemanship,
        MagicAbility.Indestructible, MagicAbility.Infect, MagicAbility.Ingest, MagicAbility.Intimidate,
        MagicAbility.Islandwalk, MagicAbility.LegendaryLandwalk, MagicAbility.Lifelink, MagicAbility.LivingWeapon,
        MagicAbility.Melee, MagicAbility.Mentor, MagicAbility.Mountainwalk,
        MagicAbility.Myriad, MagicAbility.NonbasicLandwalk, MagicAbility.Partner, MagicAbility.Persist,
        MagicAbility.Plainswalk, MagicAbility.Prowess, MagicAbility.Reach, MagicAbility.Retrace,
        MagicAbility.Shadow, MagicAbility.Shroud, MagicAbility.Skulk, MagicAbility.Soulbond,
        MagicAbility.SplitSecond, MagicAbility.Storm, MagicAbility.Swampwalk, MagicAbility.TotemArmor,
        MagicAbility.Trample, MagicAbility.Undaunted, MagicAbility.Undying, MagicAbility.Unleash,
        MagicAbility.Vigilance, MagicAbility.Wither,
        MagicAbility.ProtectionFromBlack, MagicAbility.ProtectionFromBlue, MagicAbility.ProtectionFromGreen,
        MagicAbility.ProtectionFromRed, MagicAbility.ProtectionFromWhite, MagicAbility.ProtectionFromAllColors,
        MagicAbility.ProtectionFromColoredSpells, MagicAbility.ProtectionFromEverything
    );

    /** Keywords followed by a number. */
    private static final Set<MagicAbility> WITH_NUMBER = EnumSet.of(
        MagicAbility.Afflict, MagicAbility.Annihilator, MagicAbility.Bloodthirst, MagicAbility.Bushido,
        MagicAbility.Crew, MagicAbility.Devour, MagicAbility.Fabricate, MagicAbility.Fading, MagicAbility.Graft,
        MagicAbility.Modular, MagicAbility.Poisonous, MagicAbility.Rampage, MagicAbility.Renown,
        MagicAbility.Soulshift, MagicAbility.Vanishing
    );

    /** Keywords followed by an amount of mana, which can not be any other cost. */
    private static final Set<MagicAbility> WITH_MANA = EnumSet.of(
        MagicAbility.Bestow, MagicAbility.CumulativeUpkeep, MagicAbility.Dash, MagicAbility.Embalm,
        MagicAbility.Emerge, MagicAbility.Evoke, MagicAbility.Madness, MagicAbility.Miracle,
        MagicAbility.Multikicker, MagicAbility.Ninjutsu, MagicAbility.Replicate, MagicAbility.Scavenge,
        MagicAbility.Surge, MagicAbility.Transmute, MagicAbility.Unearth
    );

    /** Keywords with a single cost. */
    private static final Set<MagicAbility> WITH_COST = EnumSet.of(
        MagicAbility.Buyback, MagicAbility.Cycling, MagicAbility.Echo, MagicAbility.Entwine, MagicAbility.Kicker
    );

    /** Keywords with one or more costs. */
    private static final Set<MagicAbility> WITH_COSTS = EnumSet.of(
        MagicAbility.Equip, MagicAbility.Eternalize, MagicAbility.Flashback, MagicAbility.Morph
    );

    private static final Grammar GRAMMAR = create();
    private static final EarleyParser PARSER = new EarleyParser(GRAMMAR, START);

    private KeywordGrammar() {}

    /**
     * Returns the only way to read the text, or null if there is none.
     * Throws ScriptParseException if there is more than one way.
     */
    public static Match match(final String text) {
        final List<ParseTree> trees = parse(text);
        if (trees.size() > 1) {
            throw new ScriptParseException("ambiguous keyword \"" + text + "\"\n  " + trees.get(0) + "\n  " + trees.get(1));
        }
        return trees.isEmpty() ? null : new Match(trees.get(0));
    }

    static List<ParseTree> parse(final String text) {
        return PARSER.parse(text);
    }

    static Grammar getGrammar() {
        return GRAMMAR;
    }

    /** All abilities that are covered by the grammar. */
    static Set<MagicAbility> getKeywords() {
        final Set<MagicAbility> keywords = EnumSet.noneOf(MagicAbility.class);
        for (final Production production : GRAMMAR.getReachable(START)) {
            if (production.getLabel() instanceof MagicAbility) {
                keywords.add((MagicAbility)production.getLabel());
            }
        }
        return keywords;
    }

    public static final class Match {
        private final List<ParseTree> keywords = new ArrayList<>();

        private Match(final ParseTree tree) {
            if (tree.child("only") != null) {
                keywords.add(tree.child("only"));
            }
            for (ParseTree list = tree.child("list"); list != null; list = list.child("list")) {
                keywords.add(0, list.child("last"));
            }
        }

        /** the keywords in the same order as in the text */
        List<ParseTree> getKeywords() {
            return keywords;
        }

        public void addAbility(final MagicAbilityStore store) {
            for (final ParseTree keyword : keywords) {
                ((MagicAbility)keyword.getLabel()).addAbility(store, arguments(keyword));
            }
        }

        /** The type is the first part of a word in "Forestcycling", all else is captured by itself. */
        private static RuleMatch arguments(final ParseTree keyword) {
            final String typeCycling = keyword.capture("typecycling");
            return typeCycling == null ? keyword : new RuleMatch() {
                @Override
                public String group() {
                    return keyword.group();
                }
                @Override
                public String group(final String name) {
                    return name.equals("wordrun") ?
                        typeCycling.substring(0, typeCycling.length() - "cycling".length()) :
                        keyword.group(name);
                }
            };
        }
    }

    private static Grammar create() {
        final Grammar g = new Grammar();
        CommonRules.addTo(g);
        ConditionGrammar.addTo(g);
        CostGrammar.addTo(g);

        g.rule(START, "<list:List>", "<list:List> .", "<only:Unlisted>", "<only:Unlisted> .");
        g.rule("List", "<last:Listed>", "<list:List> , <last:Listed>");
        listed(g);
        withCost(g);
        withDescription(g);
        return g.validate();
    }

    /** Keywords that can be part of a list. */
    private static void listed(final Grammar g) {
        for (final MagicAbility ability : NAME_ONLY) {
            g.labelled("Listed", ability, name(ability));
        }
        g.labelled("Listed", MagicAbility.JumpStart, "jump-start");
        g.labelled("Listed", MagicAbility.Snowlandwalk, "snow landwalk");
        g.labelled("Listed", MagicAbility.Snowswampwalk, "snow swampwalk");
        g.labelled("Listed", MagicAbility.Snowforestwalk, "snow forestwalk");
        g.labelled("Listed", MagicAbility.ProtectionFromMonoColored, "protection from monocolored");
        g.labelled("Listed", MagicAbility.ProtectionFromMultiColored, "protection from multicolored");
        g.labelled("Listed", MagicAbility.ProtectionFromPermanent, "protection from <wordrun:ProtectedFrom>");
        g.rule("ProtectedFrom", "<BarePermanents>", "snow", "arcane");
        for (final MagicAbility ability : WITH_NUMBER) {
            g.labelled("Listed", ability, name(ability) + " <number:Number>");
        }
    }

    /** Keywords that stand by themselves, as what follows them may have a comma. */
    private static void withCost(final Grammar g) {
        for (final MagicAbility ability : WITH_MANA) {
            g.labelled("Unlisted", ability, name(ability) + " <manacost:Mana>");
        }
        // costs that are more than just mana come after a dash
        for (final MagicAbility ability : WITH_COST) {
            g.labelled("Unlisted", ability, name(ability) + " <cost:Mana>");
            g.labelled("Unlisted", ability, name(ability) + " \u2014 <cost:Cost>");
        }
        for (final MagicAbility ability : WITH_COSTS) {
            g.labelled("Unlisted", ability, name(ability) + " <cost:Mana>");
            g.labelled("Unlisted", ability, name(ability) + " \u2014 <cost:Costs>");
        }
        g.labelled("Unlisted", MagicAbility.Megamorph, "megamorph <cost:Mana>");
        g.labelled("Unlisted", MagicAbility.Outlast, "outlast <cost:Mana>");
        g.labelled("Unlisted", MagicAbility.EquipCond, "equip <cost:Mana> to a <wordrun:BarePermanent>");
        g.labelled("Unlisted", MagicAbility.LevelUp, "level up <manacost:Mana> <number:Number>");
        g.labelled("Unlisted", MagicAbility.Awaken, "awaken <number:Number> \u2014 <cost:Mana>");
        g.labelled("Unlisted", MagicAbility.Reinforce, "reinforce <number:Number> \u2014 <manacost:Mana>");
        g.labelled("Unlisted", MagicAbility.Suspend, "suspend <number:Number> \u2014 <manacost:Mana>");

        final List<String> typeCycling = new ArrayList<>();
        for (final MagicSubType subType : MagicSubType.values()) {
            typeCycling.add(subType + "cycling");
        }
        g.terminal("SubTypeCycling", Terminal.words(typeCycling));
        g.rule("TypeCycling", "<SubTypeCycling>", "basic landcycling");
        g.labelled("Unlisted", MagicAbility.TypeCycling, "<typecycling:TypeCycling> <cost:Mana>");
        g.labelled("Unlisted", MagicAbility.TypeCycling, "<typecycling:TypeCycling> \u2014 <cost:Cost>");
    }

    private static void withDescription(final Grammar g) {
        g.labelled("Unlisted", MagicAbility.Affinity, "affinity for <wordrun:BarePermanents>");
        g.labelled("Unlisted", MagicAbility.Champion, "champion <An> <any:Championed>");
        g.rule("Championed", "creature", "<SubType>", "<SubType> or <SubType>");
        g.labelled("Unlisted", MagicAbility.Enchant, "enchant <wordrun:Enchanted>");
        g.rule("Enchanted", "<Permanent>", "creature with another aura attached to it");

        // effects are not part of the grammar yet
        g.terminal("Effect", Terminal.tail(s -> true, "draw a card.", "SN gains haste until end of turn."));
        g.labelled("Unlisted", MagicAbility.Tribute, "tribute <number:Number> effect <effect:Effect>");
    }

    /** For example "first strike" for FirstStrike. */
    private static String name(final MagicAbility ability) {
        return ability.name().replaceAll("(?<=[a-z])(?=[A-Z])", " ").toLowerCase(Locale.ENGLISH);
    }
}
