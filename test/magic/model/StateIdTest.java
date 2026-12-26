package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.AddStaticAction;
import magic.model.action.AddTriggerAction;
import magic.model.action.BecomesAction;
import magic.model.action.ChangeTurnPTAction;
import magic.model.action.DetainAction;
import magic.model.action.GainAbilityAction;
import magic.model.action.GainControlAction;
import magic.model.action.GoadAction;
import magic.model.action.LoseAbilityAction;
import magic.model.action.MagicAction;
import magic.model.action.MagicPermanentAction;
import magic.model.action.MagicPlayMod;
import magic.model.action.PlayCardFromStackAction;
import magic.model.choice.MagicChoice;
import magic.model.choice.MagicFromCardFilterChoice;
import magic.model.choice.MagicFromCardListChoice;
import magic.model.choice.MagicKickerChoice;
import magic.model.choice.MagicMayChoice;
import magic.model.choice.MagicOrChoice;
import magic.model.choice.MagicPayManaCostChoice;
import magic.model.choice.MagicTargetChoice;
import magic.model.event.MagicActivation;
import magic.model.event.MagicCoinFlipEvent;
import magic.model.event.MagicEvent;
import magic.model.event.MagicEventAction;
import magic.model.event.MagicPermanentActivation;
import magic.model.event.MagicUniquenessEvent;
import magic.model.event.PermanentSpecParser;
import magic.model.mstatic.MagicLayer;
import magic.model.mstatic.MagicPermanentStatic;
import magic.model.mstatic.MagicStatic;
import magic.model.stack.MagicCardOnStack;
import magic.model.stack.MagicItemOnStack;
import magic.model.target.MagicDamageTargetPicker;
import magic.model.target.MagicEquipTargetPicker;
import magic.model.target.MagicLegendaryCopiesFilter;
import magic.model.target.MagicPTTargetFilter;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilterFactory;
import magic.model.target.MagicTargetFilterFactory.Control;
import magic.model.target.MagicTargetNone;
import magic.model.target.MagicTargetType;
import magic.model.target.Operator;
import magic.model.trigger.AtEndOfTurnTrigger;
import magic.model.trigger.AtUpkeepTrigger;
import magic.model.trigger.AtYourUpkeepTrigger;
import magic.model.trigger.MagicPermanentTrigger;
import magic.model.trigger.MagicPermanentTriggerMap;
import magic.model.trigger.MagicTrigger;
import magic.model.trigger.MagicTriggerType;
import magic.model.trigger.PreventDamageTrigger;
import magic.test.TestGameBuilder;

/** The AI finds states it has seen before by their id, so equal states need equal ids and others do not. */
public class StateIdTest {

    private static final String[] MODS = {
        "It is a black Zombie in addition to its other colors and types",
        "It's a Zombie in addition to its other creature types",
        "It's a Spirit in addition to its other types",
        "It's an artifact in addition to its other types",
        "It is black and is a Nightmare in addition to its other creature types",
    };

    private static final String[] KINDS = {
        "Forest",
        "Island",
        "colorless Forest land",
        "black creature",
        "white creature",
        "black Zombie creature",
        "black Spirit creature",
        "black Zombie artifact creature",
    };

    private MagicGame game;
    private MagicPermanent permanent;
    private long nextId = 3000;

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void newGame() {
        game = TestGameBuilder.createDuel().nextGame();
        permanent = put("Mountain");
    }

    private MagicPermanent put(final String name) {
        final MagicPlayer player = game.getPlayer(0);
        final MagicCard card = new MagicCard(CardDefinitions.getCard(name), player, nextId++);
        final MagicPermanent made = new MagicPermanent(nextId++, card, player);
        game.doAction(new PlayCardFromStackAction(new MagicCardOnStack(card, player, MagicPayedCost.NOT_SPELL)) {
            @Override
            protected MagicPermanent createPermanent(final MagicGame aGame) {
                return made;
            }
        });
        game.getEvents().clear();
        game.update();
        return made;
    }

    private long idAfter(final MagicPermanentAction action) {
        final MagicGame copy = new MagicGame(game, game.getPlayer(0));
        action.doAction(permanent.map(copy));
        copy.update();
        checkOnlyValues(copy);
        return copy.getStateId();
    }

    private static MagicPermanentTriggerMap triggers(final MagicGame copy) {
        try {
            final Field field = MagicGame.class.getDeclaredField("triggers");
            field.setAccessible(true);
            return (MagicPermanentTriggerMap)field.get(copy);
        } catch (final ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }

    /** Something of a game that is kept would not be in the id, and could be out of date as the game is copied. */
    private static void checkOnlyValues(final MagicGame copy) {
        final List<Object> made = new ArrayList<>();
        for (final MagicLayer layer : MagicLayer.values()) {
            for (final MagicPermanentStatic mpstatic : copy.getStatics(layer)) {
                made.add(mpstatic.getStatic());
            }
        }
        for (final MagicTriggerType type : MagicTriggerType.values()) {
            for (final MagicPermanentTrigger mptrigger : triggers(copy).get(type)) {
                made.add(mptrigger.getTrigger());
            }
        }
        for (final Object obj : made) {
            for (Class<?> cls = obj.getClass(); cls != Object.class; cls = cls.getSuperclass()) {
                for (final Field field : cls.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers())) {
                        final Class<?> type = field.getType();
                        assertFalse(obj.getClass() + " keeps " + field,
                            MagicObject.class.isAssignableFrom(type) ||
                            MagicAction.class.isAssignableFrom(type) ||
                            type == MagicGame.class
                        );
                    }
                }
            }
        }
    }

    private static MagicPermanentAction become(final String kind, final boolean isAddition) {
        final PermanentSpecParser spec = new PermanentSpecParser(kind, isAddition);
        return perm -> perm.getGame().doAction(spec.getAction(perm));
    }

    private void check(final String text, final MagicPermanentAction action, final Set<Long> ids) {
        final long id = idAfter(action);
        assertEquals(text, id, idAfter(action));
        assertTrue(text + " has the id of another change", ids.add(id));
    }

    @Test
    public void whatPermanentIsInAddition() {
        final Set<Long> ids = new HashSet<>();
        for (final String text : MODS) {
            check(text, perm -> {
                for (final MagicPermanentAction mod : MagicPlayMod.build(text)) {
                    mod.doAction(perm);
                }
            }, ids);
        }
    }

    @Test
    public void whatPermanentBecomes() {
        final Set<Long> ids = new HashSet<>();
        for (final String kind : KINDS) {
            check(kind, become(kind, false), ids);
        }
        check("in addition", become("black Zombie creature", true), ids);
    }

    @Test
    public void whatPowerAndToughnessBecome() {
        final Set<Long> ids = new HashSet<>();
        for (final int[] pt : new int[][]{{2, 2}, {2, 3}, {3, 2}}) {
            for (final boolean duration : new boolean[]{MagicStatic.UntilEOT, MagicStatic.Forever}) {
                check(pt[0] + "/" + pt[1] + " " + duration, perm -> perm.getGame().doAction(new BecomesAction(
                    perm, pt, EnumSet.of(MagicSubType.Zombie), EnumSet.of(MagicType.Creature), duration
                )), ids);
            }
        }
    }

    private long idOnStack(final int kicker, final MagicTarget target) {
        final MagicPayedCost cost = new MagicPayedCost();
        cost.setKicker(kicker);
        cost.set(target);
        final MagicPlayer player = game.getPlayer(0);
        final MagicCard card = new MagicCard(CardDefinitions.getCard("Lightning Bolt"), player, 2000);
        game.getStack().push(new MagicCardOnStack(card, player, cost));
        final MagicGame copy = new MagicGame(game, player);
        game.getStack().pop();
        return copy.getStateId();
    }

    @Test
    public void spellWithPayedCost() {
        final Set<Long> ids = new HashSet<>();
        for (final int kicker : new int[]{0, 1, 2}) {
            for (final MagicTarget target : new MagicTarget[]{permanent, game.getPlayer(0), game.getPlayer(1)}) {
                final long id = idOnStack(kicker, target);
                final String text = "kicker " + kicker + " target " + target;
                assertEquals(text, id, idOnStack(kicker, target));
                assertTrue(text + " has the id of another cost", ids.add(id));
            }
        }
    }

    @Test
    public void whatEffectsAdd() {
        final Set<Long> ids = new HashSet<>();
        for (final boolean duration : new boolean[]{MagicStatic.UntilEOT, MagicStatic.Forever}) {
            for (final MagicAbility ability : new MagicAbility[]{MagicAbility.Flying, MagicAbility.Haste}) {
                check("gain " + ability, perm -> perm.getGame().doAction(new GainAbilityAction(perm, ability, duration)), ids);
                check("lose " + ability, perm -> perm.getGame().doAction(new LoseAbilityAction(perm, ability, duration)), ids);
            }
            for (final MagicColor color : new MagicColor[]{MagicColor.Blue, MagicColor.Green}) {
                check("color " + color, perm -> perm.getGame().doAction(new AddStaticAction(perm, MagicStatic.BecomesColor(color, duration))), ids);
            }
        }
        for (final int[] pt : new int[][]{{1, 2}, {2, 1}}) {
            check("is " + pt[0] + "/" + pt[1], perm -> perm.getGame().doAction(new AddStaticAction(perm, MagicStatic.SetPT(pt[0], pt[1], MagicStatic.UntilEOT))), ids);
            check("toughness " + pt[0], perm -> perm.getGame().doAction(new AddStaticAction(perm, MagicStatic.SetToughness(pt[0], MagicStatic.Forever))), ids);
            check("lands " + pt[0], perm -> perm.getGame().doAction(new AddStaticAction(MagicStatic.AdditionalLands(0, pt[0]))), ids);
        }
        check("control", perm -> perm.getGame().doAction(new GainControlAction(perm.getGame().getPlayer(1), perm)), ids);
        for (final int[] pt : new int[][]{{1, 2}, {2, 1}}) {
            check("+" + pt[0] + "/+" + pt[1], perm -> perm.getGame().doAction(new ChangeTurnPTAction(perm, pt[0], pt[1])), ids);
        }
    }

    /** Adds an event that waits, whose id is of what it needs. */
    private void checkWaiting(final String text, final Function<MagicPermanent, MagicEvent> event, final Set<Long> ids) {
        check(text, perm -> perm.getGame().addEvent(event.apply(perm)), ids);
    }

    private static MagicEvent waiting(final MagicPermanent perm, final MagicChoice choice, final MagicCopyable ref) {
        return new MagicEvent(perm, perm.getController(), choice, ref, MagicEventAction.NONE, "");
    }

    @Test
    public void waitingEvents() {
        final MagicEventAction action = (aGame, event) -> {};
        final Set<Long> ids = new HashSet<>();
        checkWaiting("no permanents", perm -> waiting(perm, MagicChoice.NONE, new MagicPermanentList()), ids);
        checkWaiting("a permanent", perm -> waiting(perm, MagicChoice.NONE, new MagicPermanentList(perm)), ids);
        for (final String name : new String[]{"Forest", "Island"}) {
            checkWaiting("card " + name, perm -> waiting(perm, MagicChoice.NONE, new MagicCardList(Arrays.asList(
                new MagicCard(CardDefinitions.getCard(name), perm.getController(), 1002)
            ))), ids);
            checkWaiting("legend rule " + name, perm -> new MagicUniquenessEvent(perm, new MagicLegendaryCopiesFilter(name)), ids);
            checkWaiting("choose " + name, perm -> waiting(perm, new MagicTargetChoice(
                MagicTargetFilterFactory.cardName(name).from(MagicTargetType.Graveyard), "a card"
            ), MagicPayedCost.NOT_SPELL), ids);
        }
        checkWaiting("choose from hand", perm -> waiting(perm, new MagicTargetChoice(
            MagicTargetFilterFactory.cardName("Forest").from(MagicTargetType.Hand), "a card"
        ), MagicPayedCost.NOT_SPELL), ids);
        for (final int toughness : new int[]{1, 2}) {
            checkWaiting("choose toughness " + toughness, perm -> waiting(perm, new MagicTargetChoice(
                MagicPTTargetFilter.Toughness(MagicTargetFilterFactory.CREATURE_YOU_CONTROL, Operator.EQUAL, toughness), "a creature"
            ), MagicPayedCost.NOT_SPELL), ids);
        }
        checkWaiting("win", perm -> new MagicCoinFlipEvent(waiting(perm, MagicChoice.NONE, MagicPayedCost.NOT_SPELL), action, MagicEventAction.NONE), ids);
        checkWaiting("lose", perm -> new MagicCoinFlipEvent(waiting(perm, MagicChoice.NONE, MagicPayedCost.NOT_SPELL), MagicEventAction.NONE, action), ids);
    }

    @Test
    public void filtersMadeFromOthers() {
        final List<Supplier<Object>> filters = Arrays.asList(
            () -> MagicTargetFilterFactory.card(MagicType.Artifact),
            () -> MagicTargetFilterFactory.card(MagicType.Artifact).cmcLT(3),
            () -> MagicTargetFilterFactory.card(MagicType.Artifact).cmcLT(4),
            () -> MagicTargetFilterFactory.card(MagicType.Artifact).cmcLEQ(3),
            () -> MagicTargetFilterFactory.card(MagicType.Creature).cmcLT(3),
            () -> MagicTargetFilterFactory.card(MagicType.Creature).cmcLT(3).from(MagicTargetType.Hand),
            () -> MagicTargetFilterFactory.card(MagicType.Creature).cmcLT(3).from(MagicTargetType.Graveyard),
            () -> MagicTargetFilterFactory.permanent(MagicType.Creature, Control.Any),
            () -> MagicTargetFilterFactory.permanent(MagicType.Creature, Control.You),
            () -> MagicTargetFilterFactory.permanent(MagicType.Creature, Control.You).cmcLEQ(3),
            () -> MagicTargetFilterFactory.permanent(MagicType.Artifact, Control.You).cmcLEQ(3),
            () -> MagicTargetFilterFactory.permanent(MagicType.Artifact, Control.You).cmcLEQ(3).andAttacking(),
            () -> MagicTargetFilterFactory.creature(MagicCounterType.PlusOne, Control.You),
            () -> MagicTargetFilterFactory.creature(MagicCounterType.MinusOne, Control.You),
            () -> MagicTargetFilterFactory.spell(MagicType.Artifact).cmcLEQ(3),
            () -> MagicTargetFilterFactory.spell(MagicType.Creature).cmcLEQ(3)
        );
        final Set<Integer> ids = new HashSet<>();
        for (int i = 0; i < filters.size(); i++) {
            final int id = filters.get(i).get().hashCode();
            assertEquals("filter " + i, id, filters.get(i).get().hashCode());
            assertTrue("filter " + i + " has the id of another one", ids.add(id));
        }
    }

    @Test
    public void choicesMadeDuringGame() {
        final List<MagicCard> forest = Arrays.asList(new MagicCard(CardDefinitions.getCard("Forest"), game.getPlayer(0), 4000));
        final List<MagicCard> island = Arrays.asList(new MagicCard(CardDefinitions.getCard("Island"), game.getPlayer(0), 4001));
        final List<Supplier<MagicChoice>> choices = Arrays.asList(
            () -> new MagicPayManaCostChoice(MagicManaCost.create("{1}")),
            () -> new MagicPayManaCostChoice(MagicManaCost.create("{2}")),
            () -> new MagicKickerChoice(MagicManaCost.create("{1}"), "kicker"),
            () -> new MagicKickerChoice(MagicManaCost.create("{2}"), "kicker"),
            () -> new MagicKickerChoice(MagicTargetChoice.NEG_TARGET_CREATURE, MagicManaCost.create("{2}"), "kicker"),
            () -> MagicMayChoice.Pay("{1}"),
            () -> MagicMayChoice.Pay("{2}"),
            () -> MagicMayChoice.Pay("{2}", MagicTargetChoice.NEG_TARGET_CREATURE),
            () -> MagicMayChoice.PayLife(1),
            () -> MagicMayChoice.PayLife(2),
            () -> new MagicMayChoice("Pay?", MagicTargetChoice.NEG_TARGET_CREATURE),
            () -> new MagicMayChoice("Pay?", MagicTargetChoice.POS_TARGET_CREATURE),
            () -> new MagicOrChoice("Pay?", MagicTargetChoice.NEG_TARGET_CREATURE),
            () -> new MagicOrChoice("Pay?", MagicTargetChoice.POS_TARGET_CREATURE),
            () -> new MagicFromCardFilterChoice(MagicTargetFilterFactory.card(MagicType.Artifact), 1, true, "to exile"),
            () -> new MagicFromCardFilterChoice(MagicTargetFilterFactory.card(MagicType.Creature), 1, true, "to exile"),
            () -> new MagicFromCardListChoice(forest, 1),
            () -> new MagicFromCardListChoice(island, 1),
            () -> new MagicFromCardListChoice(island, forest, 1),
            () -> new MagicMayChoice("Pay?", new MagicFromCardListChoice(forest, 1)),
            () -> new MagicMayChoice("Pay?", new MagicFromCardListChoice(island, 1))
        );
        final Set<Integer> ids = new HashSet<>();
        for (int i = 0; i < choices.size(); i++) {
            final int id = choices.get(i).get().hashCode();
            assertEquals("choice " + i, id, choices.get(i).get().hashCode());
            assertTrue("choice " + i + " has the id of another one", ids.add(id));
        }
    }

    @Test
    public void abilityAsItIsUsed() {
        final MagicPermanent guildmage = put("Azorius Guildmage");
        for (final MagicActivation<MagicPermanent> activation : guildmage.getActivations()) {
            assertEquals(activation.getEvent(guildmage).getStateId(), activation.getEvent(guildmage).getStateId());
        }
    }

    /** It is on the stack as it chooses, and one that has itself does not have an id. */
    @Test
    public void abilityIsNotItsOwnTarget() {
        final MagicPermanent guildmage = put("Azorius Guildmage");
        final MagicPermanentActivation counter = (MagicPermanentActivation)new ArrayList<>(guildmage.getActivations()).stream()
            .filter(it -> ((MagicPermanentActivation)it).getPermanentEvent(guildmage, MagicPayedCost.NO_COST).getDescription().contains("activated"))
            .findFirst().get();
        for (int i = 0; i < 2; i++) {
            final MagicItemOnStack earlier = game.getStack().isEmpty() ? null : game.getStack().peek();
            game.addEvent(counter.getEvent(guildmage));
            game.executeNextEvent();
            final List<Object[]> options = game.getNextEvent().getArtificialChoiceResults(game);
            assertEquals(1, options.size());
            assertEquals(earlier == null ? MagicTargetNone.getInstance() : earlier, options.get(0)[0]);
            game.executeNextEvent(options.get(0));
        }
    }

    /** Changing one as it is used would change the state id, and what is picked in other copies of the game. */
    @Test
    public void pickersDoNotChange() {
        final MagicPermanent elf = put("Llanowar Elves");
        final MagicPermanent swine = put("Argothian Swine");
        final MagicEvent event = waiting(elf, MagicChoice.NONE, MagicPayedCost.NOT_SPELL);

        // gives trample, which the swine has
        final MagicPermanent hammer = put("Loxodon Warhammer");
        final MagicEquipTargetPicker equip = new MagicEquipTargetPicker(hammer);
        final int equipHash = equip.hashCode();
        assertEquals(equipHash, new MagicEquipTargetPicker(hammer).hashCode());
        assertEquals(Arrays.asList(elf), new ArrayList<>(equip.pickTargets(game, event, Arrays.asList(swine, elf))));
        assertEquals(Arrays.asList(elf), new ArrayList<>(equip.pickTargets(game, event, Arrays.asList(elf, swine))));
        assertEquals(equipHash, equip.hashCode());

        final MagicDamageTargetPicker damage = new MagicDamageTargetPicker(MagicAmountFactory.SN_Power);
        final int damageHash = damage.hashCode();
        damage.pickTargets(game, event, Arrays.asList(game.getPlayer(0), game.getPlayer(1)));
        assertEquals(damageHash, damage.hashCode());
    }

    @Test
    public void triggersMadeDuringGame() {
        final Set<Long> ids = new HashSet<>();
        for (final int index : new int[]{0, 1}) {
            final List<Function<MagicPlayer, MagicTrigger<?>>> triggers = Arrays.asList(
                player -> AtUpkeepTrigger.YouDraw(permanent, player),
                player -> AtYourUpkeepTrigger.PayOrLose(permanent, player, "{1}"),
                player -> AtYourUpkeepTrigger.PayOrLose(permanent, player, "{2}"),
                player -> AtEndOfTurnTrigger.ExileAtYourEnd(player),
                player -> PreventDamageTrigger.PreventDamageDealtToYou(player),
                player -> PreventDamageTrigger.PreventCombatDamageDealtToYou(player)
            );
            for (int i = 0; i < triggers.size(); i++) {
                final Function<MagicPlayer, MagicTrigger<?>> trigger = triggers.get(i);
                check("trigger " + i + " of player " + index, perm -> perm.getGame().doAction(
                    new AddTriggerAction(perm, trigger.apply(perm.getGame().getPlayer(index)))
                ), ids);
            }
            check("detain by " + index, perm -> perm.getGame().doAction(new DetainAction(perm.getGame().getPlayer(index), perm)), ids);
            check("goad by " + index, perm -> perm.getGame().doAction(new GoadAction(perm.getGame().getPlayer(index), perm)), ids);
        }
    }
}
