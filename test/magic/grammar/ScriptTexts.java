package magic.grammar;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.codehaus.groovy.ast.ClassCodeVisitorSupport;
import org.codehaus.groovy.ast.ClassNode;
import org.codehaus.groovy.ast.MethodNode;
import org.codehaus.groovy.ast.ModuleNode;
import org.codehaus.groovy.ast.expr.BinaryExpression;
import org.codehaus.groovy.ast.expr.ClosureExpression;
import org.codehaus.groovy.ast.expr.ConstantExpression;
import org.codehaus.groovy.ast.expr.ConstructorCallExpression;
import org.codehaus.groovy.ast.expr.Expression;
import org.codehaus.groovy.ast.expr.MethodCallExpression;
import org.codehaus.groovy.ast.expr.TupleExpression;
import org.codehaus.groovy.control.CompilationUnit;
import org.codehaus.groovy.control.Phases;
import org.codehaus.groovy.control.SourceUnit;

/** The rules text that the Groovy scripts of cards give to the parser when they are loaded or during a game. */
final class ScriptTexts extends ClassCodeVisitorSupport {

    /** What a text is parsed as, with the calls that do so. The text is their first argument. */
    enum Kind {
        Effect("MagicRuleEventAction.create"),
        Target(
            "new MagicTargetChoice", "MagicTargetChoice.Positive", "MagicTargetChoice.Negative", "MagicTargetChoice.Other",
            "MagicTargetChoice.PosOther", "MagicTargetChoice.NegOther"
        ),
        Filter(
            "MagicTargetFilterFactory.Target", "MagicTargetFilterFactory.Permanent", "MagicTargetFilterFactory.Card",
            "MagicTargetFilterFactory.Player", "MagicTargetFilterFactory.ItemOnStack"
        ),
        Cost("new MagicRegularCostEvent"),
        Costs("MagicRegularCostEvent.build"),
        CostsToCast("MagicRegularCostEvent.buildCast"),
        Condition("MagicConditionParser.build"),
        Restrictions("MagicCondition.build"),
        Amount("MagicAmountParser.build"),
        Ability("MagicAbility.getAbility"),
        Abilities("MagicAbility.getAbilityList"),
        Activation("MagicPermanentActivation.create"),
        CardActivation("MagicCardAbilityActivation.create");

        private final Set<String> calls;

        Kind(final String... aCalls) {
            calls = new HashSet<>(Arrays.asList(aCalls));
        }
    }

    // scripts can use the methods of these by themselves
    private static final List<String> STATIC_IMPORTS = Arrays.asList("MagicTargetChoice.", "MagicTargetFilterFactory.");

    private final Map<Kind, Set<String>> texts = new EnumMap<>(Kind.class);
    private final List<String> unknown = new ArrayList<>();
    private final List<String> duringGame = new ArrayList<>();
    private String script;
    private boolean isDuringGame;

    private ScriptTexts() {
        for (final Kind kind : Kind.values()) {
            texts.put(kind, new TreeSet<>());
        }
    }

    static ScriptTexts load() {
        final ScriptTexts scriptTexts = new ScriptTexts();
        for (final File file : GrammarTesting.SCRIPTS.listFiles((dir, name) -> name.endsWith(".groovy"))) {
            scriptTexts.script = file.getName();
            final CompilationUnit unit = new CompilationUnit();
            unit.addSource(file);
            unit.compile(Phases.CONVERSION);
            for (final ModuleNode module : unit.getAST().getModules()) {
                for (final ClassNode node : module.getClasses()) {
                    scriptTexts.visitClass(node);
                }
            }
        }
        return scriptTexts;
    }

    Set<String> get(final Kind kind) {
        return texts.get(kind);
    }

    /** the calls for which the text is only known during a game */
    List<String> getUnknown() {
        return unknown;
    }

    /** the calls in a method or closure, which read the text each time that it runs */
    List<String> getDuringGame() {
        return duringGame;
    }

    @Override
    public void visitMethod(final MethodNode method) {
        // the script itself is a method that runs when the card is loaded
        isDuringGame = !method.getDeclaringClass().isScript();
        super.visitMethod(method);
        isDuringGame = false;
    }

    @Override
    public void visitClosureExpression(final ClosureExpression closure) {
        final boolean wasDuringGame = isDuringGame;
        isDuringGame = true;
        super.visitClosureExpression(closure);
        isDuringGame = wasDuringGame;
    }

    @Override
    public void visitConstructorCallExpression(final ConstructorCallExpression call) {
        // other arguments are objects instead of text
        final String type = call.getType().getNameWithoutPackage();
        final int size = getArguments(call.getArguments()).size();
        if (size == 1 || !type.equals("MagicTargetChoice")) {
            add("new " + type, call.getArguments());
        } else if (size == 2 && getArguments(call.getArguments()).get(0).getText().startsWith("MagicTargetHint.")) {
            addText(Kind.Target, getArguments(call.getArguments()).get(1));
        }
        super.visitConstructorCallExpression(call);
    }

    @Override
    public void visitMethodCallExpression(final MethodCallExpression call) {
        final String method = call.getMethodAsString();
        if (call.isImplicitThis()) {
            for (final String type : STATIC_IMPORTS) {
                add(type + method, call.getArguments());
            }
        } else {
            add(call.getObjectExpression().getText().replaceFirst("^(magic\\.[a-z.]+)", "") + "." + method, call.getArguments());
        }
        super.visitMethodCallExpression(call);
    }

    private void add(final String call, final Expression arguments) {
        for (final Kind kind : Kind.values()) {
            if (kind.calls.contains(call)) {
                addText(kind, getArguments(arguments).get(0));
            }
        }
    }

    private void addText(final Kind kind, final Expression argument) {
        if (isDuringGame) {
            duringGame.add(script + " " + kind + " " + argument.getText());
        }
        final String text = getText(argument);
        if (text == null) {
            unknown.add(script + " " + kind + " " + argument.getText());
        } else {
            texts.get(kind).add(text);
        }
    }

    private static List<Expression> getArguments(final Expression arguments) {
        return ((TupleExpression)arguments).getExpressions();
    }

    /** Returns null if it is not a constant. */
    private static String getText(final Expression expression) {
        if (expression instanceof ConstantExpression) {
            return String.valueOf(((ConstantExpression)expression).getValue());
        }
        if (expression instanceof BinaryExpression && ((BinaryExpression)expression).getOperation().getText().equals("+")) {
            final String left = getText(((BinaryExpression)expression).getLeftExpression());
            final String right = getText(((BinaryExpression)expression).getRightExpression());
            return left == null || right == null ? null : left + right;
        }
        return null;
    }

    @Override
    protected SourceUnit getSourceUnit() {
        return null;
    }
}
