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

    private static String trigger(final String captured, final String member) {
        return "def make = { final MagicPlayer player ->\n" +
            captured +
            "    return new AtUpkeepTrigger() {\n" +
            member +
            "        @Override\n" +
            "        public MagicEvent executeTrigger(final MagicGame game, final MagicPermanent permanent, final MagicPlayer upkeepPlayer) {\n" +
            "            return kept == upkeepPlayer ? MagicEvent.NONE : MagicEvent.NONE;\n" +
            "        }\n" +
            "    }\n" +
            "}\n" +
            "[]\n";
    }

    private static final String STATIC_WITH_COLOR = "def make = { final MagicColor color ->\n" +
        "    return new MagicStatic(MagicLayer.ModPT, MagicTargetFilterFactory.creature(color, Control.You)) {}\n" +
        "}\n" +
        "[]\n";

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
    public void plainValueIsKept() {
        accepts(trigger("    final int kept = player.getIndex();\n", ""));
    }

    @Test
    public void objectIsRejected() {
        rejects(trigger("    final MagicPlayer kept = player;\n", ""), "keeps the MagicPlayer \"kept\"");
        rejects(trigger("    final kept = player;\n", ""), "keeps the Object \"kept\"");
    }

    @Test
    public void ownIdIsRejected() {
        rejects(trigger("    final int kept = player.getIndex();\n", "        @Override\n        public int hashCode() { return kept; }\n"), "has its own hashCode()");
    }

    @Test
    public void valueGivenToConstructorIsRejected() {
        rejects(STATIC_WITH_COLOR, "is given \"color\" as it is made");
    }

    @Test
    public void valueThatChangesIsRejected() {
        rejects(trigger("    int kept = 1;\n    kept = 2;\n", ""), "keeps \"kept\", which changes");
        rejects(trigger("    int kept = 1;\n    kept++;\n", ""), "keeps \"kept\", which changes");
        rejects(trigger("    final int kept = 1;\n", "        int count = 0;\n"), "has the field \"count\"");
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
    public void madeOnceThatChangesIsRejected() {
        rejects("def kept = null\ndef change = { kept = 1 }\n" + trigger("", ""), "keeps \"kept\", which changes");
    }

    @Test
    public void madeOnceIsAccepted() {
        accepts("def kept = new MagicTargetChoice(\"target creature\")\n" + trigger("", "").replace("kept == upkeepPlayer", "kept == null"));
        accepts("def made = new MagicStatic(MagicLayer.ModPT) {}\n[]\n");
    }

    private static final String COST = "{ final MagicSource source, final MagicPlayer player -> return new MagicPayLifeEvent(source, player, 3) }";

    @Test
    public void closureAsAbstractClassIsRejected() {
        final String message = "A closure is used as MagicMayChoice.Cost";
        rejects("def choice = new MagicMayChoice(\"Pay?\", " + COST + ", MagicChoice.NONE)\n[]\n", message);
        rejects("def cost = " + COST + "\ndef make = { new MagicMayChoice(\"Pay?\", cost, MagicChoice.NONE) }\n[]\n", message);
        rejects("def choice = MagicMayChoice.satisfied(" + COST + ")\n[]\n", message);
        rejects("def cost = " + COST + " as MagicMayChoice.Cost\n[]\n", message);
        rejects("final MagicMayChoice.Cost cost = " + COST + "\n[]\n", message);
        rejects("MagicMayChoice.Cost cost = null\ncost = " + COST + "\n[]\n", message);
        // by Groovy
        rejects("[new Object() { MagicMayChoice.Cost get() { return " + COST + " } }]\n", "Cannot return value of type groovy.lang.Closure");
    }

    @Test
    public void abstractClassOrInterfaceIsAccepted() {
        accepts("def cost = new MagicMayChoice.Cost() { public MagicEvent getEvent(final MagicSource source, final MagicPlayer player) { return MagicEvent.NONE; } }\n" +
            "def choice = new MagicMayChoice(\"Pay?\", cost, MagicChoice.NONE)\n[]\n");
        accepts("final MagicEventAction act = " + ACTION + "\n[]\n");
        accepts("def act = " + ACTION + " as MagicEventAction\n[]\n");
    }
}
