package magic.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.AttachAction;
import magic.model.action.ChangeCountersAction;
import magic.model.action.PlayCardFromStackAction;
import magic.model.action.RemoveFromPlayAction;
import magic.model.event.MagicEvent;
import magic.model.stack.MagicCardOnStack;
import magic.model.target.MagicTarget;
import magic.model.trigger.AtUpkeepTrigger;
import magic.model.trigger.MagicPermanentTrigger;
import magic.test.TestGameBuilder;
import magic.utility.DeckUtils;

/**
 * Two games have the same state id if and only if all that is in them is the same, see CanonicalGame. If different games have
 * the same id then the AI takes one for the other. If the same game has different ids it does not find what it knows about it.
 */
public class StateIdOracleTest {

    /** Different in each game, so that also those of the same game made twice are not the same. */
    private static long nextId = 5000;

    private MagicGame game;
    private MagicPlayer player;
    private MagicPlayer opponent;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    /** Makes the game that is one of the two. */
    private interface Maker {
        void make(boolean isFirst);
    }

    private void newGame() {
        game = TestGameBuilder.createDuel().nextGame();
        player = game.getPlayer(0);
        opponent = game.getPlayer(1);
    }

    private void check(final boolean isSame, final boolean isSameId, final Maker maker) {
        final CanonicalGame[] games = new CanonicalGame[2];
        final long[] ids = new long[2];
        for (int i = 0; i < 2; i++) {
            newGame();
            maker.make(i == 0);
            games[i] = new CanonicalGame(game);
            ids[i] = game.getStateId();
        }
        if (isSame) {
            assertEquals("", games[0].getDifference(games[1]));
        }
        assertEquals("is the same", isSame, games[0].equals(games[1]));
        assertEquals("has the same id", isSameId, ids[0] == ids[1]);
    }

    private void checkSame(final Maker maker) {
        check(true, true, maker);
    }

    private void checkDifferent(final Maker maker) {
        check(false, false, maker);
    }

    private static MagicPermanent put(final String name, final MagicPlayer owner, final MagicPlayer controller) {
        final MagicCard card = new MagicCard(CardDefinitions.getCard(name), owner, nextId++);
        final MagicPermanent permanent = new MagicPermanent(nextId++, card, controller);
        final MagicGame game = owner.getGame();
        game.doAction(new PlayCardFromStackAction(new MagicCardOnStack(card, controller, MagicPayedCost.NOT_SPELL)) {
            @Override
            protected MagicPermanent createPermanent(final MagicGame aGame) {
                return permanent;
            }
        });
        game.getEvents().clear();
        game.update();
        return permanent;
    }

    private MagicPermanent put(final String name) {
        return put(name, player, player);
    }

    private void cast(final String name, final MagicTarget target) {
        final MagicCard card = new MagicCard(CardDefinitions.getCard(name), player, nextId++);
        final MagicCardOnStack spell = new MagicCardOnStack(card, player, MagicPayedCost.NO_COST);
        spell.setChoiceResults(new Object[] {target});
        game.getStack().add(spell);
    }

    @Test
    public void sameGameWithOtherIds() {
        checkSame(isFirst -> {
            put("Hill Giant");
            cast("Lightning Bolt", put("Glorious Anthem"));
        });
    }

    @Test
    public void copyOfGame() {
        checkSame(isFirst -> {
            put("Hill Giant");
            cast("Lightning Bolt", put("Bitterblossom"));
            game.addTrigger(put("Forest"), AtUpkeepTrigger.Suspend);
            game = isFirst ? game : new MagicGame(game, player);
        });
    }

    @Test
    public void otherLife() {
        checkDifferent(isFirst -> player.setLife(isFirst ? 3 : 4));
    }

    @Test
    public void targetInAnotherState() {
        checkDifferent(isFirst -> {
            final MagicPermanent giant = put("Hill Giant");
            final MagicPermanent tapped = put("Hill Giant");
            tapped.setState(MagicPermanentState.Tapped);
            cast("Lightning Bolt", isFirst ? giant : tapped);
        });
    }

    /** The same happens for both, but the AI remembers an option by its place, so it has to know which one it is. */
    @Test
    public void oneTargetOfTwoEqual() {
        checkDifferent(isFirst -> {
            final MagicPermanent giant = put("Hill Giant");
            final MagicPermanent equal = put("Hill Giant");
            cast("Lightning Bolt", isFirst ? giant : equal);
        });
    }

    /** It matters if both have the same target. */
    @Test
    public void twoTargetsOfTwoEqual() {
        checkDifferent(isFirst -> {
            final MagicPermanent giant = put("Hill Giant");
            final MagicPermanent equal = put("Hill Giant");
            cast("Lightning Bolt", giant);
            cast("Lightning Bolt", isFirst ? giant : equal);
        });
    }

    @Test
    public void twoTargetsOfTwoEqualCards() {
        checkDifferent(isFirst -> {
            TestGameBuilder.addToGraveyard(player, "Hill Giant", 2);
            final MagicCard giant = player.getGraveyard().get(0);
            final MagicCard equal = player.getGraveyard().get(1);
            cast("Raise Dead", giant);
            cast("Raise Dead", isFirst ? giant : equal);
        });
    }

    @Test
    public void twoTargetsOfTwoEqualThatAreGone() {
        checkDifferent(isFirst -> {
            final MagicPermanent giant = put("Hill Giant");
            final MagicPermanent equal = put("Hill Giant");
            cast("Lightning Bolt", giant);
            cast("Lightning Bolt", isFirst ? giant : equal);
            game.doAction(new RemoveFromPlayAction(giant, MagicLocationType.Graveyard));
            game.doAction(new RemoveFromPlayAction(equal, MagicLocationType.Graveyard));
        });
    }

    /** The seed is made from the permanents, with only their places it is the same for each game with as many. */
    @Test
    public void scrambleverseDependsOnPermanents() {
        final Set<String> controllers = new TreeSet<>();
        for (int life = 1; life <= 20; life++) {
            newGame();
            for (int i = 0; i < 5; i++) {
                put("Hill Giant").setDamage(i == 0 ? life : 0);
            }
            cast("Scrambleverse", MagicPermanent.NONE);
            game.getStack().getFirst().resolve(game);
            game.update();
            game.update();
            controllers.add(player.getPermanents().size() + " " + opponent.getPermanents().size());
        }
        assertTrue("always " + controllers, controllers.size() > 1);
    }

    /** It returns to the hand of its owner. */
    @Test
    public void ownerOfCreature() {
        checkDifferent(isFirst -> put("Grizzly Bears", isFirst ? player : opponent, player));
    }

    /** Player controls it with Confiscate, without that it returns to the one that controlled it first. */
    @Test
    public void firstControllerOfCreature() {
        checkDifferent(isFirst -> {
            final MagicPermanent bears = put("Grizzly Bears", opponent, isFirst ? opponent : player);
            game.doAction(new AttachAction(put("Confiscate"), bears));
            // the first update finds that the controller is another one, the second one moves it
            game.update();
            game.update();
            assertTrue(player.getPermanents().contains(bears));
        });
    }

    /** As for oneTargetOfTwoEqual. */
    @Test
    public void whichOfTwoEqualIsTapped() {
        checkDifferent(isFirst -> {
            final MagicPermanent first = put("Forest");
            final MagicPermanent second = put("Forest");
            (isFirst ? first : second).setState(MagicPermanentState.Tapped);
        });
    }

    @Test
    public void triggersThatWereThereBefore() {
        checkSame(isFirst -> {
            final MagicPermanent gone = put("Hill Giant");
            final MagicPermanentTrigger before = isFirst ? game.addTrigger(gone, AtUpkeepTrigger.Suspend) : null;
            for (final String name : new String[] {"Grizzly Bears", "Air Elemental", "Llanowar Elves", "Ornithopter", "Bonesplitter"}) {
                game.addTrigger(put(name), AtUpkeepTrigger.Suspend);
            }
            if (isFirst) {
                game.removeTrigger(before);
            }
        });
    }

    /** Its id was already used before the counters changed. */
    @Test
    public void countersOfWhatIsGone() {
        checkDifferent(isFirst -> {
            final MagicPermanent gone = put("Hill Giant");
            gone.getStateId();
            game.doAction(new ChangeCountersAction(player, gone, MagicCounterType.PlusOne, isFirst ? 4 : 5));
            game.doAction(new RemoveFromPlayAction(gone, MagicLocationType.Exile));
            cast("Lightning Bolt", gone);
        });
    }

    /** What dies together has the power from before, the id has to be made of that power and not of a new one. */
    @Test
    public void powerOfWhatDiesTogether() {
        newGame();
        final MagicPermanent goyf = put("Tarmogoyf");
        final MagicPermanent giant = put("Hill Giant");
        assertEquals(0, goyf.getPower());
        final long before = goyf.getContentId();
        game.doAction(RemoveFromPlayAction.NoUpdate(giant, MagicLocationType.Graveyard));
        assertEquals(0, goyf.getPower());
        assertEquals(before, goyf.getContentId());
        game.doAction(RemoveFromPlayAction.NoUpdate(goyf, MagicLocationType.Graveyard));
        game.update();
        assertEquals(0, goyf.getPower());
        assertEquals(before, goyf.getContentId());
    }

    @Test
    public void targetIsAttached() {
        checkDifferent(isFirst -> {
            final MagicPermanent attached = put("Bonesplitter");
            final MagicPermanent loose = put("Bonesplitter");
            game.doAction(new AttachAction(attached, put("Hill Giant")));
            cast("Lightning Bolt", isFirst ? attached : loose);
        });
    }

    @Test
    public void targetEnchants() {
        checkDifferent(isFirst -> {
            final MagicPermanent first = put("Pacifism");
            final MagicPermanent second = put("Pacifism");
            game.doAction(new AttachAction(first, put("Hill Giant")));
            game.doAction(new AttachAction(second, put("Grizzly Bears")));
            cast("Lightning Bolt", isFirst ? first : second);
        });
    }

    @Test
    public void targetBlocks() {
        checkDifferent(isFirst -> {
            final MagicPermanent[] blockers = {put("Hill Giant", opponent, opponent), put("Hill Giant", opponent, opponent)};
            final MagicPermanent[] attackers = {put("Grizzly Bears"), put("Craw Wurm")};
            for (int i = 0; i < 2; i++) {
                blockers[i].setBlockedCreature(attackers[i]);
                attackers[i].addBlockingCreature(blockers[i]);
            }
            cast("Lightning Bolt", blockers[isFirst ? 0 : 1]);
        });
    }

    // games of random decks

    private static final String[][] DECKS = {
        {"2012bant", "2012RGfires"}, {"2012BWcontrol", "2012bantGeist"}, {"2012RGfires", "2012BWcontrol"}, {"2012Affinity", "2012bant"}
    };
    private static final int GAMES = 1500;
    private static final int GAMES_NEARBY = 150;
    private static final int MAX_OPTIONS = 6;
    private static final int MAX_STEPS = 5000;

    private final Set<String> problems = new TreeSet<>();
    /** Of games that are near each other, which often are the same after other steps. */
    private final Map<Long, CanonicalGame> gameOfId = new HashMap<>();
    private final Map<CanonicalGame, MagicGame> seen = new HashMap<>();
    private int repeated;

    /**
     * Plays at random, and now and then tries the options in all orders for some steps. So the same game is found after other
     * steps, which other tests do not have. Games have to have the same id if and only if they are the same.
     */
    @Test
    public void gamesOfDecks() {
        for (int i = 0; i < DECKS.length; i++) {
            final Random random = new Random(i);
            MagicRandom.setRNGState(i);
            final MagicDuel duel = TestGameBuilder.createDuel();
            for (int j = 0; j < 2; j++) {
                DeckUtils.loadAndSetPlayerDeck("release/Magarena/decks/prebuilt/" + DECKS[i][j] + ".dec", duel.getPlayer(j));
            }
            int games = 0;
            while (games < GAMES) {
                final MagicGame real = duel.nextGame();
                MagicGame next = new MagicGame(real, real.getPlayer(0));
                for (List<Object[]> options = advance(next);
                    games < GAMES && !next.isFinished() && !options.isEmpty();
                    options = advance(next)) {
                    if (random.nextInt(12) == 0) {
                        games += exploreNearby(next, random);
                    }
                    next = choose(next, options.get(random.nextInt(options.size())));
                }
            }
        }
        assertEquals(Collections.emptySet(), problems);
        assertTrue("found the same game again only " + repeated + " times", repeated > 200);
    }

    /** Like advanceToNextEventWithChoices, but has no options if it does not end, such as for three Oblivion Rings. */
    private static List<Object[]> advance(final MagicGame game) {
        for (int i = 0; i < MAX_STEPS && !game.isFinished(); i++) {
            if (!game.hasNextEvent()) {
                game.executePhase();
                continue;
            }
            final MagicEvent event = game.getNextEvent();
            final List<Object[]> options = event.hasChoice() ?
                event.getArtificialChoiceResults(game) :
                Collections.singletonList(MagicEvent.NO_CHOICE_RESULTS);
            if (options.size() > 1) {
                return options;
            }
            game.executeNextEvent(options.get(0));
        }
        return Collections.emptyList();
    }

    private static MagicGame choose(final MagicGame from, final Object[] option) {
        final MagicGame copy = new MagicGame(from, from.getScorePlayer());
        copy.executeNextEvent(copy.map(option));
        return copy;
    }

    /** @return the number of games */
    private int exploreNearby(final MagicGame first, final Random random) {
        gameOfId.clear();
        seen.clear();
        final Deque<MagicGame> waiting = new ArrayDeque<>();
        waiting.add(first);
        int games = 0;
        for (; games < GAMES_NEARBY && !waiting.isEmpty(); games++) {
            final MagicGame from = waiting.remove();
            final List<Object[]> options = advance(from);
            if (options.isEmpty() && !from.isFinished()) {
                continue;
            }
            if (compare(from, options, random) && !from.isFinished()) {
                options.stream().limit(MAX_OPTIONS).forEach(option -> waiting.add(choose(from, option)));
            }
        }
        return games;
    }

    /** With all games before. False if it is the same as one of these. */
    private boolean compare(final MagicGame found, final List<Object[]> options, final Random random) {
        final CanonicalGame canonical = new CanonicalGame(found);
        if (!canonical.isRemembering()) {
            final String difference = canonical.getDifference(new CanonicalGame(withOtherIds(found, random)));
            if (!difference.isEmpty()) {
                problems.add("is not the same with other ids: " + difference);
            }
        }
        final CanonicalGame sameId = gameOfId.putIfAbsent(found.getStateId(), canonical);
        if (sameId != null && !sameId.equals(canonical)) {
            problems.add("different but has the same id: " + sameId.getDifference(canonical));
        }
        final MagicGame same = seen.putIfAbsent(canonical, found);
        if (same == null) {
            return true;
        }
        repeated++;
        if (same.getStateId() != found.getStateId()) {
            problems.add("same but has another id: " + same.getIdString() + " and " + found.getIdString());
        }
        final int before = same.isFinished() ? 0 : same.getNextEvent().getArtificialChoiceResults(same).size();
        if (!same.isFinished() && before != options.size()) {
            problems.add("same but has " + before + " and " + options.size() + " options for " + found.getNextEvent());
        }
        return false;
    }

    /** A copy in which the ids of permanents and those of cards are given to other ones, those of the same card stay in order. */
    private static MagicGame withOtherIds(final MagicGame original, final Random random) {
        final MagicGame copy = new MagicGame(original, original.getScorePlayer());
        final List<MagicPermanent> permanents = new ArrayList<>();
        final List<MagicCard> cards = new ArrayList<>();
        for (final MagicPlayer each : copy.getPlayers()) {
            permanents.addAll(each.getPermanents());
            cards.addAll(each.getPrivateHand());
            cards.addAll(each.getLibrary());
            cards.addAll(each.getGraveyard());
            cards.addAll(each.getExile());
        }
        permanents.stream().map(MagicPermanent::getCard).filter(card -> card.getId() >= 0).forEach(cards::add);
        final List<Long> ids = permanents.stream().map(MagicPermanent::getId).collect(Collectors.toList());
        Collections.shuffle(ids, random);
        for (final MagicPlayer each : copy.getPlayers()) {
            each.getPermanents().stream().collect(Collectors.groupingBy(MagicPermanent::getRealCardDefinition)).values().forEach(equal -> {
                final List<Long> some = ids.subList(0, equal.size());
                final List<Long> sorted = some.stream().sorted().collect(Collectors.toList());
                some.clear();
                for (int i = 0; i < equal.size(); i++) {
                    set(MagicPermanent.class, equal.get(i), "id", sorted.get(i));
                }
            });
        }
        final List<Long> cardIds = cards.stream().map(MagicCard::getId).collect(Collectors.toList());
        Collections.shuffle(cardIds, random);
        for (int i = 0; i < cardIds.size(); i++) {
            set(MagicCard.class, cards.get(i), "id", cardIds.get(i));
        }
        // are sorted by id
        for (final MagicPlayer each : copy.getPlayers()) {
            final List<MagicPermanent> all = new ArrayList<>(each.getPermanents());
            each.getPermanents().clear();
            each.getPermanents().addAll(all);
        }
        return copy;
    }

    private static void set(final Class<?> type, final Object object, final String name, final long value) {
        try {
            final Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            field.setLong(object, value);
        } catch (final ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }
}
