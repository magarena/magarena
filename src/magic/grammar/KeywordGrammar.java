package magic.grammar;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import magic.model.MagicAbility;
import magic.model.MagicSubType;

/**
 * Grammar for keyword abilities, such as "Cycling {2}", or a list of them, such as "Flying, haste".
 * <p>
 * Every keyword is labelled with its ability, and the names of its captures are those
 * of the arguments of that ability.
 */
final class KeywordGrammar {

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
        MagicAbility.ProtectionFromAllColors,
        MagicAbility.ProtectionFromColoredSpells, MagicAbility.ProtectionFromEverything
    );

    static final Set<MagicAbility> PROTECTION_FROM_COLOR = EnumSet.of(
        MagicAbility.ProtectionFromBlack, MagicAbility.ProtectionFromBlue, MagicAbility.ProtectionFromGreen,
        MagicAbility.ProtectionFromRed, MagicAbility.ProtectionFromWhite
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

    private KeywordGrammar() {}

    /** Adds "Keywords". */
    static void addTo(final Grammar g) {
        g.rule("Keywords",
            "<list:List>", "<list:List> .",
            "<only:WithMana>", "<only:WithMana> .",
            "<only:Unlisted>", "<only:Unlisted> ."
        );
        g.rule("List", "<last:Listed>", "<list:List> , <last:Listed>");
        listed(g);
        withCost(g);
        withDescription(g);
    }

    /** Keywords that can be part of a list. */
    private static void listed(final Grammar g) {
        for (final MagicAbility ability : NAME_ONLY) {
            g.labelled("Listed", ability, name(ability));
        }
        for (final MagicAbility ability : PROTECTION_FROM_COLOR) {
            g.labelled("Listed", ability, name(ability));
        }
        g.labelled("Listed", MagicAbility.JumpStart, "jump-start");
        g.labelled("Listed", MagicAbility.Snowlandwalk, "snow landwalk");
        g.labelled("Listed", MagicAbility.Snowswampwalk, "snow swampwalk");
        g.labelled("Listed", MagicAbility.Snowforestwalk, "snow forestwalk");
        g.labelled("Listed", MagicAbility.ProtectionFromMonoColored, "protection from monocolored");
        g.labelled("Listed", MagicAbility.ProtectionFromMultiColored, "protection from multicolored");
        g.labelled("Listed", MagicAbility.ProtectionFromPermanent, "protection from <wordrun:ProtectedFrom>");
        g.rule("ProtectedFrom", "<BarePermanents>", "<BarePermanents> <Control>", "snow", "arcane");
        for (final MagicAbility ability : WITH_NUMBER) {
            g.labelled("Listed", ability, name(ability) + " <number:Number>");
        }
    }

    /** Keywords that stand by themselves, as what follows them may have a comma. */
    private static void withCost(final Grammar g) {
        for (final MagicAbility ability : WITH_MANA) {
            g.labelled("WithMana", ability, name(ability) + " <manacost:Mana>");
        }
        // costs that are more than just mana come after a dash
        for (final MagicAbility ability : WITH_COST) {
            g.labelled("WithMana", ability, name(ability) + " <cost:Mana>");
            g.labelled("Unlisted", ability, name(ability) + " \u2014 <cost:Cost>");
        }
        for (final MagicAbility ability : WITH_COSTS) {
            g.labelled("WithMana", ability, name(ability) + " <cost:Mana>");
            g.labelled("Unlisted", ability, name(ability) + " \u2014 <cost:Costs>");
        }
        g.labelled("WithMana", MagicAbility.Megamorph, "megamorph <cost:Mana>");
        g.labelled("WithMana", MagicAbility.Outlast, "outlast <cost:Mana>");
        g.labelled("Unlisted", MagicAbility.EquipCond, "equip <cost:Mana> to a <wordrun:BarePermanent>");
        g.labelled("Unlisted", MagicAbility.LevelUp, "level up <manacost:Mana> <number:Number>");
        g.labelled("WithMana", MagicAbility.Awaken, "awaken <number:Number> \u2014 <cost:Mana>");
        g.labelled("WithMana", MagicAbility.Reinforce, "reinforce <number:Number> \u2014 <manacost:Mana>");
        g.labelled("WithMana", MagicAbility.Suspend, "suspend <number:Number> \u2014 <manacost:Mana>");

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
        g.labelled("Unlisted", MagicAbility.Affinity, "affinity for <wordrun:BarePermanents>");
        g.labelled("Unlisted", MagicAbility.Champion, "champion <An> <any:Championed>");
        g.rule("Championed", "creature", "<SubType>", "<SubType> or <SubType>");
        g.labelled("Unlisted", MagicAbility.Enchant, "enchant <wordrun:Enchanted>");
        g.rule("Enchanted", "<Permanent>", "creature with another aura attached to it");

        // the effect is a sentence of its own, see EffectBuilder
        g.terminal("TributeEffect", Terminal.tail(s -> true, "draw a card.", "SN gains haste until end of turn."));
        g.labelled("Unlisted", MagicAbility.Tribute, "tribute <number:Number> effect <effect:TributeEffect>");
    }

    /** For example "first strike" for FirstStrike. */
    private static String name(final MagicAbility ability) {
        return ability.name().replaceAll("(?<=[a-z])(?=[A-Z])", " ").toLowerCase(Locale.ENGLISH);
    }
}
