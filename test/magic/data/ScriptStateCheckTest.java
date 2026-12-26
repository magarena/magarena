package magic.data;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.codehaus.groovy.control.MultipleCompilationErrorsException;
import org.junit.BeforeClass;
import org.junit.Test;

public class ScriptStateCheckTest {

    @BeforeClass
    public static void setUp() {
        System.setProperty("magarena.dir", "release");
        GeneralConfig.getInstance().load();
    }

    private static String trigger(final String captured, final String id) {
        return "def make = { final MagicPlayer player ->\n" +
            captured +
            "    return new AtUpkeepTrigger() {\n" +
            id +
            "        @Override\n" +
            "        public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPlayer upkeepPlayer) {\n" +
            "            return kept == upkeepPlayer ? MagicEvent.NONE : MagicEvent.NONE;\n" +
            "        }\n" +
            "    }\n" +
            "}\n" +
            "[]\n";
    }

    private static String id(final String kept) {
        return "        @Override\n        public int hashCode() { return stateHash(" + kept + "); }\n";
    }

    private static String color(final String id) {
        return "def make = { final MagicColor color ->\n" +
            "    return new MagicStatic(MagicLayer.ModPT, MagicTargetFilterFactory.creature(color, Control.You)) {\n" +
            id +
            "    }\n" +
            "}\n" +
            "[]\n";
    }

    private static void accepts(final String script) {
        CardDefinitions.shell.parse(script);
    }

    private static void rejects(final String script, final String message) {
        try {
            CardDefinitions.shell.parse(script);
        } catch (final MultipleCompilationErrorsException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().contains(message));
            return;
        }
        fail("accepted, expected: " + message);
    }

    @Test
    public void plainValueInId() {
        accepts(trigger("    final int kept = player.getIndex();\n", id("kept")));
        accepts(color("        @Override\n        public long getStateId() { return stateId(color.getMask()); }\n"));
    }

    @Test
    public void objectIsRejected() {
        rejects(trigger("    final MagicPlayer kept = player;\n", id("kept.getIndex()")), "keeps the MagicPlayer \"kept\"");
        rejects(trigger("    final MagicPlayer kept = player;\n", ""), "keeps the MagicPlayer \"kept\"");
        rejects(trigger("    final kept = player;\n", id("kept.hashCode()")), "keeps the Object \"kept\"");
    }

    @Test
    public void valueNotInIdIsRejected() {
        rejects(trigger("    final int kept = player.getIndex();\n", id("1")), "uses \"kept\", which is not in its hashCode()");
        rejects(color("        @Override\n        public long getStateId() { return stateId(1); }\n"), "uses \"color\", which is not in its getStateId()");
    }

    @Test
    public void noIdIsRejected() {
        rejects(trigger("    final int kept = player.getIndex();\n", ""), "without hashCode()");
        rejects(color(""), "without getStateId()");
    }

    private static String event(final String top, final String local, final String action) {
        return top +
            "def make = { final MagicPermanent permanent ->\n" +
            local +
            "    return new MagicEvent(permanent, " + action + ", \"\")\n" +
            "}\n" +
            "[]\n";
    }

    private static final String ACTION = "{ final MagicGame game, final MagicEvent event -> }";

    @Test
    public void actionMadeForEventIsRejected() {
        final String message = "MagicEvent is given a closure that is made each time";
        accepts(event("def act = " + ACTION + "\n", "", "act"));
        rejects(event("", "", ACTION), message);
        rejects(event("", "    final act = " + ACTION + "\n", "act"), message);
        rejects(event("", "    MagicEventAction act = MagicEventAction.NONE\n    act = " + ACTION + "\n", "act"), message);
        rejects(event("def get = { final int x -> return " + ACTION + " }\n", "", "get(1)"), message);
        rejects(event("def get = { final int x -> " + ACTION + " }\n", "", "get(1)"), message);
    }

    @Test
    public void filterMadeForEventIsRejected() {
        final String filter = "new MagicPermanentFilterImpl() { public boolean accept(final MagicSource source, final MagicPlayer player, final MagicPermanent target) { return true; } }";
        final String choice = "new MagicTargetChoice(" + filter + ", \"a permanent\")";
        final String message = "MagicEvent is given a MagicPermanentFilterImpl that is made each time";
        accepts(event("def choice = " + choice + "\n", "", "choice, MagicEventAction.NONE"));
        rejects(event("", "", choice + ", MagicEventAction.NONE"), message);
        rejects(event("", "    final choice = " + choice + "\n", "choice, MagicEventAction.NONE"), message);
    }

    @Test
    public void closureUsedAtOnceIsAccepted() {
        accepts(event("", "", "new MagicFromCardListChoice(permanent.getController().getHand().findAll({ it.getConvertedCost() > 1 }), 1, true), MagicEventAction.NONE"));
    }

    @Test
    public void madeOnceIsAccepted() {
        accepts("def kept = new MagicTargetChoice(\"target creature\")\n" + trigger("", id("1")).replace("kept == upkeepPlayer", "kept == null"));
        accepts("def made = new MagicStatic(MagicLayer.ModPT) {}\n[]\n");
    }
}
