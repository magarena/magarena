package magic.grammar;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import magic.data.EnglishToInt;
import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicCard;
import magic.model.MagicColor;
import magic.model.MagicCounterType;
import magic.model.MagicPermanent;
import magic.model.MagicPermanentState;
import magic.model.MagicSource;
import magic.model.MagicSubType;
import magic.model.MagicType;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.DetectedPrefixes;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilterFactory;

/**
 * Labels for what a phrase says about a target. A phrase without one is true if all of its captured
 * parts are, and a single word is looked up with {@link #ofWord}.
 */
enum Quality {
    /** at least one of the parts */
    EITHER(TargetBuilder::either),

    YOU_CONTROL((source, player, target) -> target.getController() == player),
    OPPONENT_CONTROLS((source, player, target) -> target.getOpponent() == player),
    /** only for an effect that is replaced by one for each player, see MagicEventFactory.getVersions */
    THAT_PLAYER_CONTROLS(tree -> {
        throw new ScriptParseException("not known who \"" + tree.getText() + "\" is about");
    }),
    DEFENDING_PLAYER_CONTROLS(Description.ofPermanent(p -> p.getController() == p.getGame().getDefendingPlayer())),
    YOU_OWN((source, player, target) -> ((MagicPermanent)target).isOwner(player)),
    YOU_OWN_OR_CONTROL(YOU_OWN.description.or(YOU_CONTROL.description)),
    YOU_OWN_AND_CONTROL(YOU_OWN.description.and(YOU_CONTROL.description)),

    SOURCE((source, player, target) -> source == target),
    BLOCKING_SOURCE((source, player, target) -> ((MagicPermanent)target).getBlockedCreature() == source),
    BLOCKED_BY_SOURCE((source, player, target) -> ((MagicPermanent)target).getBlockingCreatures().contains(source)),
    BLOCKING_OR_BLOCKED_BY_SOURCE(BLOCKING_SOURCE.description.or(BLOCKED_BY_SOURCE.description)),
    SHARES_COLOR((source, player, target) -> target.shareColor(source)),
    MORE_POWER((source, player, target) -> power(target) > power(source)),
    LESS_POWER((source, player, target) -> power(target) < power(source)),
    NOT_MORE_POWER((source, player, target) -> power(target) <= power(source)),

    ATTACKING_OR_BLOCKING(Description.ofPermanent(p -> p.isAttacking() || p.isBlocking())),
    ATTACHED_TO_CREATURE(Description.ofPermanent(p -> p.getEnchantedPermanent().isCreature())),
    ENCHANTED(Description.ofPermanent(MagicPermanent::isEnchanted)),
    NOT_ENCHANTED(ENCHANTED.description.not()),
    EQUIPPED(Description.ofPermanent(MagicPermanent::isEquipped)),
    DAMAGED(Description.ofPermanent(p -> p.hasState(MagicPermanentState.WasDealtDamage))),
    ANOTHER_AURA((source, player, target) ->
        ((MagicPermanent)target).getAuraPermanents().size() > (source.isPermanent() && source.hasSubType(MagicSubType.Aura) ? 1 : 0)
    ),
    ANY_COUNTER(Description.ofPermanent(MagicPermanent::hasCounters)),
    COUNTERS(tree -> {
        final MagicCounterType counter = MagicCounterType.getCounterRaw(tree.capture("counter"));
        final int amount = EnglishToInt.convert(tree.capture("amount"));
        return Description.of(target -> target.getCounters(counter) >= amount);
    }),

    SIZE(tree -> {
        final String[] size = tree.getText().split("/");
        final int power = Integer.parseInt(size[0]);
        final int toughness = Integer.parseInt(size[1]);
        return Description.ofPermanent(p -> p.getPower() == power && p.getToughness() == toughness);
    }),
    POWER(tree -> compared(tree, Quality::power)),
    TOUGHNESS(tree -> compared(tree, target -> ((MagicPermanent)target).getToughness())),
    POWER_OR_TOUGHNESS(tree -> POWER.describe(tree).or(TOUGHNESS.describe(tree))),
    MANA_COST(tree -> compared(tree, Quality::manaCost)),
    COLORED(Description.of(target -> MagicColor.numColors(sourceOf(target)) > 0)),

    WITH(Quality::withKeywords),
    WITHOUT(tree -> withKeywords(tree).not()),
    LEVEL_UP(with(MagicAbility.LevelUp)),
    MORPH(with(MagicAbility.Morph).or(with(MagicAbility.Megamorph))),
    /** cards that can be used from the graveyard only if the cost of it can be paid */
    SCAVENGE((source, player, target) ->
        MagicTargetFilterFactory.PAYABLE_CREATURE_CARD_FROM_GRAVEYARD.accept(source, player, (MagicCard)target)
    ),
    NAMED(tree -> {
        final String name = tree.capture("name");
        return Description.of(target -> target.getName().equalsIgnoreCase(name));
    }),
    NOT_NAMED(tree -> NAMED.describe(tree).not()),
    BASIC_LAND_TYPE(Description.of(target -> MagicSubType.ALL_BASIC_LANDS.stream().anyMatch(target::hasSubType))),

    X_IN_COST(Description.of(target -> target.getCardDefinition().hasX())),
    YOUR_TURN((source, player, target) -> player.getGame().getTurnPlayer() == player),
    TARGETS_YOU((source, player, target) -> targetOf(target) == player),
    TARGETS_PLAYER(Description.of(target -> targetOf(target).isPlayer())),
    TARGETS_PERMANENT(tree -> {
        final Description permanent = TargetBuilder.describe(tree.child("target"));
        return (source, player, target) -> targetOf(target).isPermanent() && permanent.fits(source, player, targetOf(target));
    });

    // meaning of words that are not a color, type or subtype
    private static final Map<String, Description> WORDS = new TreeMap<>();

    static {
        WORDS.put("card", Description.of(target -> true));
        WORDS.put("spell", Description.of(MagicTarget::isSpell));
        WORDS.put("permanent", Description.of(target ->
            target instanceof MagicCard ? ((MagicCard)target).isPermanentCard() : target.isPermanent()
        ));
        WORDS.put("token", Description.of(MagicTarget::isToken));
        WORDS.put("tapped", Description.ofPermanent(MagicPermanent::isTapped));
        WORDS.put("untapped", Description.ofPermanent(MagicPermanent::isUntapped));
        WORDS.put("attacking", Description.ofPermanent(MagicPermanent::isAttacking));
        WORDS.put("blocking", Description.ofPermanent(MagicPermanent::isBlocking));
        WORDS.put("blocked", Description.ofPermanent(MagicPermanent::isBlocked));
        // only an attacking creature can be unblocked
        WORDS.put("unblocked", Description.ofPermanent(p -> p.isAttacking() && !p.isBlocked()));
        WORDS.put("enchanted", ENCHANTED.description);
        WORDS.put("equipped", EQUIPPED.description);
        WORDS.put("face-down", Description.ofPermanent(MagicPermanent::isFaceDown));
        WORDS.put("face-up", Description.ofPermanent(p -> !p.isFaceDown()));
        WORDS.put("colorless", Description.of(target -> MagicColor.isColorless(sourceOf(target))));
        WORDS.put("monocolored", Description.of(target -> MagicColor.isMono(sourceOf(target))));
        WORDS.put("multicolored", Description.of(target -> MagicColor.isMulti(sourceOf(target))));
        WORDS.put("historic", Description.of(target ->
            target.hasType(MagicType.Legendary) || target.hasType(MagicType.Artifact) || target.hasSubType(MagicSubType.Saga)
        ));
    }

    private final Function<ParseTree, Description> meaning;
    // null if it depends on the text
    private final Description description;

    Quality(final Function<ParseTree, Description> aMeaning) {
        meaning = aMeaning;
        description = null;
    }

    Quality(final Description aDescription) {
        meaning = tree -> aDescription;
        description = aDescription;
    }

    Description describe(final ParseTree tree) {
        return meaning.apply(tree);
    }

    /** For a word such as "black", "nonland", "Goblin" or "tapped". */
    static Description ofWord(final String text) {
        final String word = text.toLowerCase(Locale.ENGLISH);
        if (WORDS.containsKey(word)) {
            return WORDS.get(word);
        }
        if (word.startsWith("non")) {
            return ofWord(word.replaceFirst("^non-?", "")).not();
        }
        final DetectedPrefixes detected = DetectedPrefixes.parseFrom(word);
        if (detected.color != null) {
            return Description.of(target -> target.hasColor(detected.color));
        } else if (detected.type != null) {
            return Description.of(target -> target.hasType(detected.type));
        } else if (detected.subType != null) {
            return Description.of(target -> target.hasSubType(detected.subType));
        }
        throw new ScriptParseException("unknown description \"" + text + "\"");
    }

    private static Description compared(final ParseTree tree, final ToIntFunction<MagicTarget> value) {
        final int number = Integer.parseInt(tree.capture("number"));
        final String bound = tree.capture("bound");
        if (bound == null) {
            return Description.of(target -> value.applyAsInt(target) == number);
        }
        return bound.equalsIgnoreCase("or less")
            ? Description.of(target -> value.applyAsInt(target) <= number)
            : Description.of(target -> value.applyAsInt(target) >= number);
    }

    private static Description with(final MagicAbility ability) {
        return Description.of(target -> target.hasAbility(ability));
    }

    /** at least one of the captured keywords */
    private static Description withKeywords(final ParseTree tree) {
        final Set<String> keywords = new TreeSet<>(tree.captures().values());
        return keywords.stream().map(keyword -> with(getKeyword(keyword))).reduce(Description::or).get();
    }

    static MagicAbility getKeyword(final String keyword) {
        return Arrays.stream(MagicAbility.values())
            .filter(ability -> ability.name().equalsIgnoreCase(keyword))
            .findFirst()
            .orElseThrow(() -> new ScriptParseException("unknown keyword \"" + keyword + "\""));
    }

    private static int power(final Object object) {
        return object instanceof MagicCard ? ((MagicCard)object).getPower() : ((MagicPermanent)object).getPower();
    }

    private static int manaCost(final MagicTarget target) {
        if (target instanceof MagicItemOnStack) {
            return ((MagicItemOnStack)target).getConvertedCost();
        }
        return target instanceof MagicCard ? ((MagicCard)target).getConvertedCost() : ((MagicPermanent)target).getConvertedCost();
    }

    private static MagicTarget targetOf(final MagicTarget item) {
        return ((MagicItemOnStack)item).getTarget();
    }

    private static MagicSource sourceOf(final MagicTarget target) {
        return target instanceof MagicItemOnStack ? ((MagicItemOnStack)target).getSource() : (MagicSource)target;
    }
}
