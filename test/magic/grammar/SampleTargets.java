package magic.grammar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import magic.model.MagicAbility;
import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicColor;
import magic.model.MagicCounterType;
import magic.model.MagicGame;
import magic.model.MagicManaCost;
import magic.model.MagicPayedCost;
import magic.model.MagicPermanent;
import magic.model.MagicPermanentState;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.MagicSubType;
import magic.model.MagicType;
import magic.model.event.MagicEvent;
import magic.model.stack.MagicAbilityOnStack;
import magic.model.stack.MagicCardOnStack;
import magic.model.stack.MagicItemOnStack;
import magic.model.stack.MagicTriggerOnStack;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.target.MagicTargetType;
import magic.test.TestGameBuilder;

/**
 * Many different permanents, cards, spells and players to try the filter for a description on.
 * What the description mentions is common among them, so some fit and some only just do not.
 */
final class SampleTargets {

    private static final Pattern NAME = Pattern.compile(" named (.+?)( you control| from .*)?$");
    private static final Pattern COUNTER = Pattern.compile("([^ ]+) counters?\\b");
    private static final Pattern NUMBER = Pattern.compile("(?<![+-])\\b[0-9]+\\b");
    private static final MagicType[] PERMANENT_TYPES = {
        MagicType.Artifact, MagicType.Creature, MagicType.Enchantment, MagicType.Land, MagicType.Planeswalker
    };
    private static final MagicSubType[] SPECIAL_SUBTYPES = {
        MagicSubType.Aura, MagicSubType.Equipment, MagicSubType.Vehicle, MagicSubType.Saga, MagicSubType.Forest, MagicSubType.Swamp
    };
    private static final MagicAbility[] ABILITIES = {
        MagicAbility.Flying, MagicAbility.Reach, MagicAbility.Morph, MagicAbility.Megamorph, MagicAbility.LevelUp,
        MagicAbility.Hexproof, MagicAbility.Trample, MagicAbility.Deathtouch
    };

    private final Random random;
    // null if the description has none
    private final String name;
    private final MagicCounterType counter;
    private final List<Integer> numbers = new ArrayList<>();
    private final boolean isFaceDown;
    private final List<MagicType> types = new ArrayList<>();
    private final List<MagicSubType> subTypes = new ArrayList<>();
    private final List<MagicAbility> abilities = new ArrayList<>();
    private final MagicGame game;
    private final MagicPlayer player;
    private final MagicPermanent source;
    private final List<MagicPermanent> permanents = new ArrayList<>();
    private final List<MagicTarget> cards = new ArrayList<>();
    private final List<MagicTarget> items = new ArrayList<>();
    // by the expected filter
    private final Set<MagicTarget> accepted = new HashSet<>();
    private final Set<MagicTarget> rejected = new HashSet<>();
    private int id = 100;

    SampleTargets(final String description, final int amount, final Random aRandom) {
        random = aRandom;
        final String text = MagicTargetFilterFactory.toSingular(description);
        final Matcher named = NAME.matcher(text);
        name = named.find() ? named.group(1) : null;
        final Matcher counters = COUNTER.matcher(text);
        counter = counters.find() && !counters.group(1).matches("a|more") ? MagicCounterType.getCounterRaw(counters.group(1)) : null;
        final Matcher number = NUMBER.matcher(text);
        while (number.find()) {
            numbers.add(Integer.parseInt(number.group()));
        }
        isFaceDown = text.contains("face-");
        final List<String> words = Arrays.asList(text.replaceAll("\\bnon-?", "").split("[ ,]+"));
        for (final MagicType type : PERMANENT_TYPES) {
            if (words.contains(type.toString().toLowerCase(Locale.ENGLISH))) {
                types.add(type);
            }
        }
        for (final MagicSubType subType : MagicSubType.values()) {
            if (words.contains(subType.toString().toLowerCase(Locale.ENGLISH))) {
                subTypes.add(subType);
            }
        }
        for (final MagicAbility ability : MagicAbility.values()) {
            if (words.contains(ability.name().toLowerCase(Locale.ENGLISH))) {
                abilities.add(ability);
            }
        }
        game = createGame();
        player = game.getPlayer(0);
        // power is neither the least nor the most, to compare it with
        source = new MagicPermanent(id++, new MagicCard(definition(false, MagicType.Artifact, MagicType.Creature), player, id++), player);
        permanents.add(source);
        for (int i = 0; i < amount; i++) {
            permanents.add(permanent(anyPlayer()));
            cards.add(card(true));
        }
        for (int i = 0; i < amount; i++) {
            items.add(item());
        }
        // of all types, to fit any kind of attachment
        final MagicPermanent attached = new MagicPermanent(id++, new MagicCard(definition(false, PERMANENT_TYPES), player, id++), player);
        permanents.add(attached);
        source.setEnchantedPermanent(attached);
        source.setEquippedCreature(attached);
    }

    /** The type or target that only one of the filters accepts, or null if there is none. */
    String diff(final MagicTargetFilter<?> expected, final MagicTargetFilter<?> actual) {
        for (final MagicTargetType type : MagicTargetType.values()) {
            if (expected.acceptType(type) != actual.acceptType(type)) {
                return type + ": " + expected.acceptType(type);
            }
        }
        if (expected.isStatic() != actual.isStatic()) {
            return "isStatic: " + expected.isStatic();
        }
        for (final MagicPlayer turnPlayer : game.getPlayers()) {
            game.setTurnPlayer(turnPlayer);
            for (final MagicTarget target : targets(expected)) {
                final boolean isAccepted = accepts(expected, target);
                (isAccepted ? accepted : rejected).add(target);
                if (isAccepted != accepts(actual, target)) {
                    return "should be " + isAccepted + " for " + describe(target);
                }
            }
        }
        return null;
    }

    int countAccepted() {
        return accepted.size();
    }

    int countRejected() {
        return rejected.size();
    }

    @SuppressWarnings("unchecked")
    private boolean accepts(final MagicTargetFilter<?> filter, final MagicTarget target) {
        return ((MagicTargetFilter<MagicTarget>)filter).accept(source, player, target);
    }

    private List<MagicTarget> targets(final MagicTargetFilter<?> filter) {
        final List<MagicTarget> targets = new ArrayList<>();
        for (final MagicTargetType type : MagicTargetType.values()) {
            if (filter.acceptType(type)) {
                switch (type) {
                    case Permanent:
                        targets.addAll(permanents);
                        break;
                    case Player:
                        targets.addAll(Arrays.asList(game.getPlayers()));
                        break;
                    case Stack:
                        targets.addAll(items);
                        break;
                    default:
                        targets.addAll(cards);
                        break;
                }
            }
        }
        return targets;
    }

    private String describe(final MagicTarget target) {
        if (target.isPlayer()) {
            return "player";
        }
        final StringBuilder sb = new StringBuilder(target.getClass().getSimpleName());
        for (final MagicColor color : MagicColor.values()) {
            sb.append(target.hasColor(color) ? " " + color : "");
        }
        for (final MagicType type : MagicType.values()) {
            sb.append(target.hasType(type) ? " " + type : "");
        }
        for (final MagicSubType subType : MagicSubType.values()) {
            sb.append(target.hasSubType(subType) ? " " + subType : "");
        }
        if (target.isPermanent()) {
            final MagicPermanent permanent = (MagicPermanent)target;
            sb.append(' ').append(permanent.getPower()).append('/').append(permanent.getToughness());
            for (final MagicPermanentState state : MagicPermanentState.values()) {
                sb.append(permanent.hasState(state) ? " " + state : "");
            }
            sb.append(permanent.isController(player) ? " yours" : "").append(permanent == source ? " source" : "");
        }
        return sb.toString();
    }

    /** One at a time, as MagicGame.create may return the game that another thread has just created. */
    private static synchronized MagicGame createGame() {
        return TestGameBuilder.createDuel().nextGame();
    }

    private boolean chance(final int percent) {
        return random.nextInt(100) < percent;
    }

    /** often close to one that the description mentions */
    private int anyNumber() {
        return numbers.isEmpty() || chance(30)
            ? random.nextInt(8)
            : Math.max(0, numbers.get(random.nextInt(numbers.size())) + (chance(50) ? 0 : random.nextInt(3) - 1));
    }

    private MagicPlayer anyPlayer() {
        return game.getPlayer(random.nextInt(2));
    }

    private MagicCard card(final boolean canBeSpell) {
        final MagicType type = canBeSpell && chance(40)
            ? chance(50) ? MagicType.Instant : MagicType.Sorcery
            : chance(50) ? MagicType.Creature : anyPermanentType();
        final boolean isPermanent = type != MagicType.Instant && type != MagicType.Sorcery;
        final MagicCardDefinition card = isPermanent && chance(25)
            ? definition(true, type, anyPermanentType())
            : definition(true, type);
        return !canBeSpell && chance(30) ? MagicCard.createTokenCard(card, anyPlayer()) : new MagicCard(card, anyPlayer(), id++);
    }

    private MagicType anyPermanentType() {
        return !types.isEmpty() && chance(50) ? types.get(random.nextInt(types.size())) : PERMANENT_TYPES[random.nextInt(PERMANENT_TYPES.length)];
    }

    private MagicCardDefinition definition(final boolean withAnyPower, final MagicType... cardTypes) {
        final MagicCardDefinition card = new MagicCardDefinition();
        card.setName(name != null && chance(50) ? name : "sample");
        final StringBuilder colors = new StringBuilder();
        for (final MagicColor color : MagicColor.values()) {
            colors.append(chance(30) ? color.getSymbol() : "");
        }
        card.setColors(colors.toString());
        for (final MagicType type : new MagicType[]{MagicType.Legendary, MagicType.Snow, MagicType.Basic}) {
            if (chance(30)) {
                card.addType(type);
            }
        }
        for (final MagicType type : cardTypes) {
            if (!card.hasType(type)) {
                card.addType(type);
            }
        }
        for (final MagicSubType subType : subTypes) {
            if (chance(50)) {
                card.addSubType(subType);
            }
        }
        for (final MagicSubType subType : SPECIAL_SUBTYPES) {
            if (chance(12)) {
                card.addSubType(subType);
            }
        }
        for (final MagicAbility ability : abilities) {
            if (chance(50)) {
                card.addAbility(ability);
            }
        }
        for (final MagicAbility ability : ABILITIES) {
            if (chance(12)) {
                card.addAbility(ability);
            }
        }
        card.setCost(MagicManaCost.create((chance(20) ? "{X}" : "") + "{" + anyNumber() + "}"));
        card.setPowerToughness(withAnyPower ? anyNumber() : 3, withAnyPower ? anyNumber() : 3);
        return card;
    }

    private MagicPermanent permanent(final MagicPlayer controller) {
        final MagicPermanent permanent = new MagicPermanent(id++, card(false), controller);
        if (chance(50)) {
            permanent.setState(MagicPermanentState.Tapped);
        }
        if (chance(20)) {
            permanent.setState(MagicPermanentState.WasDealtDamage);
        }
        // what it looks like face-down needs all cards to be loaded
        if (isFaceDown && chance(30)) {
            permanent.setState(MagicPermanentState.FaceDown);
        }
        if (permanent.isCreature()) {
            fight(permanent);
        }
        if (counter != null) {
            permanent.changeCounters(counter, random.nextInt(5));
        }
        if (chance(20)) {
            permanent.changeCounters(chance(50) ? MagicCounterType.PlusOne : MagicCounterType.Charge, 1);
        }
        for (int i = random.nextInt(4); i > 1; i--) {
            permanent.addAura(another());
        }
        if (chance(30) && permanent.isCreature()) {
            permanent.addEquipment(another());
        }
        if (chance(30)) {
            permanent.setEnchantedPermanent(another());
        }
        return permanent;
    }

    private MagicPermanent another() {
        return permanents.isEmpty() ? MagicPermanent.NONE : permanents.get(random.nextInt(permanents.size()));
    }

    private void fight(final MagicPermanent creature) {
        switch (random.nextInt(4)) {
            case 0:
                creature.setState(MagicPermanentState.Attacking);
                break;
            case 1:
                creature.setState(MagicPermanentState.Attacking);
                creature.setState(MagicPermanentState.Blocked);
                creature.addBlockingCreature(chance(50) && source != null ? source : another());
                break;
            case 2:
                creature.setState(MagicPermanentState.Blocking);
                creature.setBlockedCreature(chance(50) && source != null ? source : another());
                break;
            default:
                break;
        }
    }

    private MagicItemOnStack item() {
        final MagicItemOnStack item;
        if (chance(80)) {
            item = new MagicCardOnStack(card(true), anyPlayer(), MagicPayedCost.NOT_SPELL);
        } else {
            final MagicSource from = permanents.get(random.nextInt(permanents.size()));
            final MagicEvent event = new MagicEvent(from, from.getController(), (g, e) -> {}, "");
            item = chance(50) ? new MagicAbilityOnStack(null, event) : new MagicTriggerOnStack(event);
        }
        if (chance(80)) {
            item.setChoiceResults(new Object[]{chance(30) ? anyPlayer() : another()});
        }
        return item;
    }
}
