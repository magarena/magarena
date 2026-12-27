package magic.grammar;

import static magic.grammar.GrammarTesting.assertNone;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import org.junit.BeforeClass;
import org.junit.Test;

import magic.model.event.MagicSourceEvent;

public class MessageBuilderTest {

    /** Text that is about "you", or has a verb that does not go with its subject. */
    private static final Pattern WRONG = Pattern.compile(
        "\\b[Yy]ou(r|'re)?\\b" +
        "|PN('s)? PN" +
        "|\\bmay\\$? (PN|creates|discards|draws|gains|loses|puts|reveals|sacrifices|searches|shuffles)\\b" +
        "|PN (control|create|discard|do|draw|gain|get|have|lose|own|pay|put|reveal|sacrifice|search|shuffle|win)\\b" +
        "|If PN (does|doesn't|can't), (discard|draw|put|reveal|search|shuffle)" +
        "|[*~]"
    );

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
    }

    private static void assertMessage(final String text, final String message) {
        assertEquals(message, EffectBuilder.build(text).getText());
    }

    @Test
    public void everyEffectIsAboutThePlayer() {
        final Set<String> messages = new TreeSet<>();
        for (final String text : GrammarTesting.loadEffects()) {
            // some are only a part of an effect
            final MagicSourceEvent effect = GrammarTesting.buildOrNull(() -> EffectBuilder.build(text));
            if (effect != null) {
                messages.add(effect.getText());
            }
        }
        final List<String> wrong = new ArrayList<>();
        for (final String message : messages) {
            // abilities in quotes are as on the card
            if (WRONG.matcher(message.replaceAll("\"[^\"]*\"", "")).find()) {
                wrong.add(message);
            }
        }
        assertNone("wrong", wrong);
        assertTrue("only " + messages.size(), messages.size() > 3000);
    }

    @Test
    public void playerIsNamed() {
        assertMessage("Draw a card.", "PN draws a card.");
        assertMessage("You gain 3 life.", "PN gains 3 life.");
        assertMessage("SN deals 2 damage to you.", "SN deals 2 damage to PN.");
        assertMessage("Return target permanent you both own and control to your hand.",
            "Return target permanent PN both owns and controls$ to PN's hand.");
        assertMessage("Search your library for a basic land card, put it onto the battlefield, then shuffle your library.",
            "PN searches his or her library for a basic land card, PN puts it onto the battlefield, then PN shuffles his or her library.");
    }

    @Test
    public void verbGoesWithMay() {
        assertMessage("You may create a 1/1 green Insect creature token.", "PN may$ create a 1/1 green Insect creature token.");
        assertMessage("You may draw a card. If you do, discard a card.", "PN may$ draw a card. If PN does, PN discards a card.");
        assertMessage("You may sacrifice SN. If you do, draw a card.", "PN may$ sacrifice SN. If PN does, PN draws a card.");
        assertMessage("You may have target opponent sacrifice a creature.", "PN may$ have target opponent$ sacrifice a creature.");
        assertMessage("Sacrifice SN unless you pay {2}.", "PN may$ pay {2}. If PN doesn't, PN sacrifices SN.");
    }

    @Test
    public void verbOfOtherPlayerStays() {
        assertMessage("Target player draws a card.", "Target player$ draws a card.");
        assertMessage("Each player discards a card.", "Each player discards a card.");
    }

    @Test
    public void riderHasTextOfTarget() {
        assertMessage("Tap target creature.~*That creature* gains flying until end of turn.",
            "Tap target creature$. That creature gains flying until end of turn.");
        assertMessage("Destroy target creature.~You gain 1 life.", "Destroy target creature$. PN gains 1 life.");
    }

    @Test
    public void triggerAndSourceAreNamed() {
        assertMessage("Destroy that creature.", "Destroy RN.");
        assertMessage("This creature deals 1 damage to that player.", "SN deals 1 damage to RN.");
    }

    @Test
    public void quotedAbilityIsAsOnTheCard() {
        assertMessage("You get an emblem with \"At the beginning of your draw step, draw two additional cards.\"",
            "PN gets an emblem with \"At the beginning of your draw step, draw two additional cards.\"");
    }
}
