package magic.model;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.LongSupplier;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.choice.MagicBuilderManaCost;
import magic.model.event.MagicActivationPriority;
import magic.model.event.MagicEvent;
import magic.model.event.MagicPermanentActivation;
import magic.model.mstatic.MagicStatic;
import magic.model.phase.MagicMainPhase;
import magic.model.phase.MagicPhase;
import magic.model.phase.MagicStep;
import magic.model.stack.MagicAbilityOnStack;
import magic.model.trigger.AtUpkeepTrigger;
import magic.model.trigger.EntersBattlefieldTrigger;
import magic.model.trigger.MagicPermanentTriggerMap;
import magic.test.TestGameBuilder;

/**
 * Each field of the game, its players, permanents and cards is part of the state id, or has a reason not to be. It
 * is changed to see if the id changes, so that a new field can not be forgotten.
 */
public class StateIdFieldsTest {

    private static final Map<Class<?>, Map<String, String>> REASONS = new HashMap<>();

    private static void not(final Class<?> type, final String reason, final String... names) {
        for (final String name : names) {
            REASONS.computeIfAbsent(type, it -> new HashMap<>()).put(name, reason);
        }
    }

    static {
        not(MagicGame.class, "same for the whole game", "duel", "gameplay", "scorePlayer", "startTurn", "startTimeMilli");
        not(MagicGame.class, "not part of the rules", "logBook", "logMessageBuilder", "disableLog", "isConceded");
        not(MagicGame.class, "is how it is undone", "actions", "delayedActions", "undoPoints");
        not(MagicGame.class, "is how the AI searches",
            "score", "mainPhaseCount", "skipTurnTill", "artificial", "immediate", "fastMana", "fastTarget", "fastBlocker",
            "fastGameplay", "hintTiming", "hintPriority", "hintTarget");
        not(MagicGame.class, "is the id", "keys", "stateId");
        not(MagicGame.class, "only gives new ids", "time");
        not(MagicGame.class, "the game is over", "losingPlayer");
        not(MagicGame.class, "is in triggers when updated", "additionalTriggers");

        not(MagicPlayer.class, "same for the whole game", "playerConfig", "index", "startingLife", "currGame");
        not(MagicPlayer.class, "is the id", "keys");

        not(MagicPermanent.class, "is the id", "id", "stateId");
        not(MagicPermanent.class, "is in the player that has it", "firstController");
        not(MagicPermanent.class, "is in the other one, that has this", "equippedCreature", "enchantedPermanent", "blockedCreature");
        not(MagicPermanent.class, "is how the AI searches", "score", "fixedScore");
        not(MagicPermanent.class, "only while it is updated", "appliedStatics", "abilitiesLostFrom");
        not(MagicPermanent.class, "only for the order on screen", "blockedName");

        not(MagicCard.class, "is the id", "id");
        not(MagicCard.class, "is in the player that has it", "owner");
    }

    private MagicGame game;
    private MagicPermanent bears;
    private MagicPermanent other;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void makeGame() {
        game = TestGameBuilder.createDuel().nextGame();
        final MagicPlayer player = game.getPlayer(0);
        bears = TestGameBuilder.createPermanent(player, "Grizzly Bears");
        other = TestGameBuilder.createPermanent(player, "Air Elemental");
        game.update();
    }

    @Test
    public void game() {
        check(game, MagicGame.class, () -> game.getStateId());
    }

    @Test
    public void player() {
        check(game.getPlayer(0), MagicPlayer.class, () -> game.getPlayer(0).getStateId());
    }

    @Test
    public void permanent() {
        check(bears, MagicPermanent.class, () -> {
            set(bears, "stateId", 0L);
            return bears.getStateId();
        });
    }

    @Test
    public void card() {
        check(bears.getCard(), MagicCard.class, () -> bears.getCard().getStateId());
    }

    private void check(final Object object, final Class<?> type, final LongSupplier id) {
        final Map<String, String> reasons = REASONS.get(type);
        final Set<String> missing = new TreeSet<>();
        final Set<String> unneeded = new TreeSet<>(reasons.keySet());
        for (final Field field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            final String name = field.getName();
            if (reasons.containsKey(name)) {
                unneeded.remove(name);
                continue;
            }
            final long before = id.getAsLong();
            final Runnable restore = change(object, field);
            if (before == id.getAsLong()) {
                missing.add(name);
            }
            restore.run();
            assertEquals(name + " is not put back", before, id.getAsLong());
        }
        assertEquals("not in the id and has no reason", Collections.emptySet(), missing);
        assertEquals("has a reason but no longer exists", Collections.emptySet(), unneeded);
    }

    /** Gives the field another value, or what it has another content. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private Runnable change(final Object object, final Field field) {
        final Object old = get(object, field);
        final Class<?> type = field.getType();
        final Object changed;
        if (type == int.class) {
            changed = (Integer)old + 1;
        } else if (type == boolean.class) {
            changed = !(Boolean)old;
        } else if (type == MagicPlayer.class) {
            changed = old == game.getPlayer(1) ? game.getPlayer(0) : game.getPlayer(1);
        } else if (type == MagicPermanent.class) {
            changed = other;
        } else if (type == MagicCard.class) {
            changed = other.getCard();
        } else if (type == MagicCardDefinition.class) {
            changed = other.getCardDefinition();
        } else if (type == MagicPowerToughness.class) {
            changed = new MagicPowerToughness(7, 7);
        } else if (type == MagicPhase.class) {
            changed = getOtherPhase((MagicPhase)old);
        } else if (type == MagicStep.class) {
            changed = old == MagicStep.Resolve ? MagicStep.Begin : MagicStep.Resolve;
        } else if (type == MagicPayedCost.class) {
            changed = new MagicPayedCost();
            ((MagicPayedCost)changed).setKicker(1);
        } else if (type == MagicBuilderManaCost.class) {
            changed = new MagicBuilderManaCost();
            MagicManaCost.create("{2}").addTo((MagicBuilderManaCost)changed);
        } else if (type == MagicActivationPriority.class) {
            changed = new MagicActivationPriority();
            set(changed, "priority", 3);
        } else if (type == MagicPlayer[].class) {
            game.getPlayer(0).setLife(3);
            return () -> game.getPlayer(0).setLife(20);
        } else if (field.getName().equals("cachedAbilityFlags")) {
            changed = FixedSet.noneOf(MagicAbility.class).with(MagicAbility.Flying);
        } else if (field.getName().equals("cachedSubTypeFlags")) {
            changed = FixedSet.noneOf(MagicSubType.class).with(MagicSubType.Goblin);
        } else if (old instanceof Map && field.getName().equals("counters")) {
            ((Map)old).put(MagicCounterType.PlusOne, 5);
            return () -> ((Map)old).remove(MagicCounterType.PlusOne);
        } else if (type == MagicPermanentTriggerMap.class) {
            changed = new MagicPermanentTriggerMap();
        } else if (old != null) {
            return add(object, old, field);
        } else {
            throw new AssertionError("no other value for " + field);
        }
        set(object, field.getName(), changed);
        return () -> set(object, field.getName(), old);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Runnable add(final Object object, final Object old, final Field field) {
        final Object added;
        switch (field.getName()) {
            case "hand": case "library": case "graveyard": case "exile": case "exiledCards": case "exiledUntilEndOfTurn":
                added = other.getCard();
                break;
            case "permanents":
                final MagicPermanent removed = other;
                ((Collection)old).remove(removed);
                return () -> ((Collection)old).add(removed);
            case "equipmentPermanents": case "auraPermanents": case "blockingCreatures":
                added = other;
                break;
            case "cachedActivations":
                added = getLoaded("Prodigal Sorcerer").getActivations().iterator().next();
                break;
            case "cachedManaActivations":
                added = getLoaded("Llanowar Elves").getManaActivations().iterator().next();
                break;
            case "cachedTriggers":
                added = AtUpkeepTrigger.Suspend;
                break;
            case "etbTriggers":
                added = EntersBattlefieldTrigger.ChoosePlayer;
                break;
            case "events":
                added = new MagicEvent(bears, (aGame, event) -> {}, "");
                break;
            case "stack": case "pendingStack":
                added = new MagicAbilityOnStack(
                    (MagicPermanentActivation)getLoaded("Prodigal Sorcerer").getActivations().iterator().next(),
                    bears, MagicPayedCost.NO_COST
                );
                break;
            case "statics":
                final MagicStatic mstatic = MagicStatic.genPTStatic(1, 1);
                game.addStatic(bears, mstatic);
                return () -> game.removeStatic(bears, mstatic);
            default:
                throw new AssertionError("no other value for " + field);
        }
        if (old instanceof FixedList list) {
            set(object, field.getName(), list.with(added));
            return () -> set(object, field.getName(), old);
        }
        ((Collection)old).add(added);
        return () -> ((Collection)old).remove(added);
    }

    private static MagicCardDefinition getLoaded(final String name) {
        final MagicCardDefinition cdef = CardDefinitions.getCard(name);
        cdef.loadAbilities();
        return cdef;
    }

    private static MagicPhase getOtherPhase(final MagicPhase phase) {
        return phase == MagicMainPhase.getFirstInstance() ?
            MagicMainPhase.getSecondInstance() :
            MagicMainPhase.getFirstInstance();
    }

    private static Object get(final Object object, final Field field) {
        try {
            field.setAccessible(true);
            return field.get(object);
        } catch (final ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    private static void set(final Object object, final String name, final Object value) {
        try {
            final Field field = object.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(object, value);
        } catch (final ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }
}
