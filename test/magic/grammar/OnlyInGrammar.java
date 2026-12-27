package magic.grammar;

import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import magic.data.CardProperty;
import magic.model.MagicCardDefinition;
import magic.utility.FileIO;

/**
 * Rules text that the regex can not read, so that there is nothing to compare it with. Any other text of a card script has
 * to mean the same to both. Most of these cards had Groovy code before, which was compared by hand with
 * what {@link ObjectGraphPrinter} prints for their text. That does not show whether the game uses all of it.
 */
final class OnlyInGrammar {

    static final List<String> CARDS = Arrays.asList(
        "Academy_Drake",
        "Aether_Figment",
        "Anvil_of_Bogardan",
        "Arctic_Merfolk",
        "Ardent_Soldier",
        "Avatar_of_Fury",
        "Avatar_of_Will",
        "Baloth_Gorger",
        "Barbed_Back_Wurm",
        "Benalish_Lancer",
        "Bounty_Hunter",
        "Bravado",
        "Commune_with_Dinosaurs",
        "Cursed_Rack",
        "Deadeye_Quartermaster",
        "Duskwalker",
        "Emrakul_s_Influence",
        "Eye_of_Ugin",
        "Faerie_Squadron",
        "Forgotten_Harvest",
        "Forsaken_City",
        "Gnat_Miser",
        "Goblin_Cratermaker",
        "Golem_Skin_Gauntlets",
        "Goreclaw__Terror_of_Qal_Sisma",
        "Graceful_Adept",
        "Granulate",
        "Grunn__the_Lonely_King",
        "Halimar_Tidecaller",
        "Hidden_Spider",
        "Hour_of_Devastation",
        "Jhoira_s_Familiar",
        "Jin_Gitaxias__Core_Augur",
        "Kavu_Aggressor",
        "Kavu_Titan",
        "Krosan_Drover",
        "Kumena_s_Speaker",
        "Kwende__Pride_of_Femeref",
        "Lathliss__Dragon_Queen",
        "Lavinia_of_the_Tenth",
        "Lena__Selfless_Champion",
        "Liliana_Vess",
        "Llanowar_Elite",
        "Locust_Miser",
        "M_rton_Stromgald",
        "Midnight_Oil",
        "Minamo_Scrollkeeper",
        "Mine_Layer",
        "Nezahal__Primal_Tide",
        "Orc_General",
        "Pallid_Mycoderm",
        "Phyrexian_Scuta",
        "Pincer_Spider",
        "Pouncing_Kavu",
        "Pouncing_Wurm",
        "Price_of_Knowledge",
        "Prison_Barricade",
        "Radiant_Purge",
        "Ravaging_Riftwurm",
        "Reliquary_Tower",
        "Reparations",
        "Rise_of_the_Dark_Realms",
        "Rolling_Earthquake",
        "Sanctum_Spirit",
        "Shield_Mare",
        "Sidar_Kondo_of_Jamuraa",
        "Spellbook",
        "Spirit_Mirror",
        "Tanglesap",
        "Tempest_Djinn",
        "The_Eldest_Reborn",
        "Thought_Devourer",
        "Thought_Eater",
        "Thought_Nibbler",
        "Thought_Vessel",
        "Thran_Temporal_Gateway",
        "Tishana__Voice_of_Thunder",
        "Trusted_Advisor",
        "Untamed_Kavu",
        "Unyaro_Griffin",
        "Urborg_Skeleton",
        "Valakut__the_Molten_Pinnacle",
        "Vampirism",
        "Venser_s_Journal",
        "Vile_Manifestation",
        "Vodalian_Serpent",
        "Wandering_Fumarole",
        "Warden_of_Evos_Isle",
        "Wellgabber_Apothecary"
    );

    private static final String SEPARATOR = "\\s*;\\s*";

    private static Set<String> texts;

    private OnlyInGrammar() {}

    /** All abilities and effects of these cards that the regex can not read. */
    static synchronized Set<String> getTexts() {
        if (texts == null) {
            // the regex loads the scripts of tokens
            System.setProperty("magarena.dir", "release");
            texts = new TreeSet<>();
            for (final String card : CARDS) {
                texts.addAll(getTexts(card));
            }
        }
        return texts;
    }

    static Set<String> getTexts(final String card) {
        final Properties script = FileIO.toProp(new File(GrammarTesting.SCRIPTS, card + ".txt"));
        final Set<String> unread = new TreeSet<>();
        for (final String ability : script.getProperty("ability", "").split(SEPARATOR)) {
            if (!ability.isEmpty() && !isRead(() -> CardProperty.LOAD_ABILITY.setProperty(new MagicCardDefinition(), ability))) {
                unread.add(ability);
            }
        }
        final String effect = script.getProperty("effect");
        if (effect != null && !isRead(() -> RulesText.REGEX.effect(effect))) {
            unread.add(effect);
        }
        return unread;
    }

    private static boolean isRead(final Runnable reader) {
        return GrammarTesting.with(RulesText.REGEX, () -> {
            try {
                reader.run();
                return true;
            } catch (final RuntimeException ex) {
                return false;
            }
        });
    }

    /** What is left of the abilities or effect of a card, or null if that is nothing. */
    static String removeFrom(final String property) {
        if (property == null || getTexts().contains(property)) {
            return null;
        }
        final String left = Arrays.stream(property.split(SEPARATOR))
            .filter(text -> !getTexts().contains(text))
            .collect(Collectors.joining(";"));
        return left.isEmpty() ? null : left;
    }
}
