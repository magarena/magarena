package magic.model;

import static org.junit.Assert.assertEquals;

import java.util.Collections;
import java.util.List;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import magic.data.CardDefinitions;
import magic.data.GeneralConfig;
import magic.model.action.MagicPermanentAction;
import magic.model.action.MagicPlayMod;
import magic.model.action.ManifestCardAction;
import magic.model.event.MagicEvent;
import magic.model.stack.MagicCardOnStack;
import magic.test.TestGameBuilder;

/** The log says whether a permanent enters the battlefield tapped. */
public class EntersLogTest {

    private MagicGame game;
    private MagicPlayer player;

    @BeforeClass
    public static void load() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    @Before
    public void makeGame() {
        game = TestGameBuilder.createDuel().nextGame();
        player = game.getPlayer(0);
        game.update();
    }

    private MagicCard card(final String name) {
        final MagicCardDefinition definition = CardDefinitions.getCard(name);
        definition.loadAbilities();
        return new MagicCard(definition, player, 1);
    }

    private void check(final MagicEvent event, final String name, final boolean tapped) {
        game.executeEvent(event, MagicEvent.NO_CHOICE_RESULTS);
        checkLog("Put <" + name + "~1> onto the battlefield." + (tapped ? " It enters tapped." : ""));
        assertEquals(tapped, player.getPermanents().first().isTapped());
    }

    private void checkLog(final String expected) {
        game.logMessages();
        final MagicLogBook book = game.getLogBook();
        assertEquals(expected, book.listIterator(book.size() - 1).next().getText());
    }

    private void checkPlay(final String name, final boolean tapped, final List<? extends MagicPermanentAction> modifications) {
        check(new MagicCardOnStack(card(name), player, MagicPayedCost.NOT_SPELL, modifications).getEvent(), name, tapped);
    }

    @Test
    public void entersTapped() {
        checkPlay("Rupture Spire", true, Collections.emptyList());
    }

    @Test
    public void entersUntapped() {
        checkPlay("Forest", false, Collections.emptyList());
    }

    @Test
    public void putTapped() {
        checkPlay("Forest", true, Collections.singletonList(MagicPlayMod.TAPPED));
    }

    @Test
    public void putTappedAndAttacking() {
        checkPlay("Grizzly Bears", true, Collections.singletonList(MagicPlayMod.TAPPED_AND_ATTACKING));
    }

    @Test
    public void tappedByOtherPermanent() {
        TestGameBuilder.createPermanent(player.getOpponent(), "Kismet");
        checkPlay("Grizzly Bears", true, Collections.emptyList());
    }

    /** A manifested card is face down, so it does not have the ability. */
    @Test
    public void manifested() {
        game.doAction(new ManifestCardAction(card("Rupture Spire"), player));
        check(game.getNextEvent(), "Rupture Spire", false);
    }

    @Test
    public void notACopy() {
        final MagicEvent event = new MagicCardOnStack(card("Clone"), player, MagicPayedCost.NOT_SPELL).getEvent();
        event.executeEvent(game, new Object[]{"no", null});
        checkLog("Put <Clone~1> onto the battlefield.");
    }
}
