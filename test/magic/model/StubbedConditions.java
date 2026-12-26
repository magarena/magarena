package magic.model;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import groovy.lang.GroovyShell;
import magic.data.CardDefinitions;
import magic.model.choice.MagicMayChoice;
import magic.model.condition.MagicCondition;
import magic.model.event.MagicEventAction;
import magic.model.event.MagicSourceEvent;
import magic.model.trigger.MagicTrigger;
import org.codehaus.groovy.ast.ClassCodeExpressionTransformer;
import org.codehaus.groovy.ast.ClassHelper;
import org.codehaus.groovy.ast.ClassNode;
import org.codehaus.groovy.ast.MethodNode;
import org.codehaus.groovy.ast.expr.ArgumentListExpression;
import org.codehaus.groovy.ast.expr.BinaryExpression;
import org.codehaus.groovy.ast.expr.BooleanExpression;
import org.codehaus.groovy.ast.expr.ClassExpression;
import org.codehaus.groovy.ast.expr.Expression;
import org.codehaus.groovy.ast.expr.MethodCallExpression;
import org.codehaus.groovy.ast.expr.TernaryExpression;
import org.codehaus.groovy.ast.expr.VariableExpression;
import org.codehaus.groovy.ast.stmt.EmptyStatement;
import org.codehaus.groovy.ast.stmt.IfStatement;
import org.codehaus.groovy.classgen.GeneratorContext;
import org.codehaus.groovy.control.CompilePhase;
import org.codehaus.groovy.control.CompilerConfiguration;
import org.codehaus.groovy.control.SourceUnit;
import org.codehaus.groovy.control.customizers.CompilationCustomizer;
import org.codehaus.groovy.syntax.Token;
import org.codehaus.groovy.syntax.Types;

/**
 * Makes the conditions of one trigger true, so that its effect can be checked without a game in which they are.
 * Other triggers, also of the same card, are as they always are.
 * <ul>
 * <li>Rules text: "if" is always true and the effect is the one without its condition and cost.</li>
 * <li>Groovy: "condition ? effect : MagicEvent.NONE" and an "if" without "else", in executeTrigger and executeEvent.</li>
 * </ul>
 */
public final class StubbedConditions extends CompilationCustomizer {

    private static final int MAX_DEPTH = 8;
    private static final String NO_EFFECT = "MagicEvent.NONE";

    private static Object stubbed;

    private StubbedConditions() {
        super(CompilePhase.CONVERSION);
    }

    /** Has to be before the scripts are loaded. */
    static void addToScripts() {
        try {
            final CompilerConfiguration config = (CompilerConfiguration)getField(GroovyShell.class, "config").get(getShell());
            if (config.getCompilationCustomizers().stream().noneMatch(StubbedConditions.class::isInstance)) {
                config.addCompilationCustomizers(new StubbedConditions());
            }
        } catch (final ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    /** What the scripts are loaded with. */
    static GroovyShell getShell() {
        try {
            return (GroovyShell)getField(CardDefinitions.class, "shell").get(null);
        } catch (final ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    /** Is called by the scripts. */
    public static boolean isStubbed(final Object trigger) {
        return trigger == stubbed;
    }

    static void during(final MagicTrigger<?> trigger, final Runnable check) {
        final List<Runnable> undo = new ArrayList<>();
        try {
            for (Class<?> type = trigger.getClass(); type != Object.class; type = type.getSuperclass()) {
                for (final Field field : type.getDeclaredFields()) {
                    if (field.getType() == MagicCondition.class && !Modifier.isStatic(field.getModifiers())) {
                        replace(trigger, field, MagicCondition.NONE, undo);
                    }
                }
            }
            final List<MagicSourceEvent> effects = new ArrayList<>();
            addEffects(trigger, effects, Collections.newSetFromMap(new IdentityHashMap<>()), 0);
            final Field condition = getField(MagicSourceEvent.class, "ifCond");
            for (final MagicSourceEvent effect : effects) {
                if (condition.get(effect) != MagicCondition.NONE) {
                    replace(effect, condition, MagicCondition.NONE, undo);
                    replace(effect, getField(MagicSourceEvent.class, "action"), unlessNo(effect.getAction()), undo);
                }
            }
            stubbed = trigger;
            check.run();
        } catch (final ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        } finally {
            stubbed = null;
            undo.forEach(Runnable::run);
        }
    }

    /** The effect is only asked for, and has only chosen its target, if the player does it. */
    private static MagicEventAction unlessNo(final MagicEventAction action) {
        return (game, event) -> {
            if (!(event.getChoice() instanceof MagicMayChoice) || event.isYes()) {
                action.executeEvent(game, event);
            }
        };
    }

    private static void replace(
        final Object object, final Field field, final Object value, final List<Runnable> undo
    ) throws ReflectiveOperationException {
        field.setAccessible(true);
        final Object earlier = field.get(object);
        field.set(object, value);
        undo.add(() -> {
            try {
                field.set(object, earlier);
            } catch (final ReflectiveOperationException ex) {
                throw new AssertionError(ex);
            }
        });
    }

    private static void addEffects(final Object object, final List<MagicSourceEvent> effects, final Set<Object> seen, final int depth) {
        if (object == null || depth > MAX_DEPTH || !seen.add(object)) {
            return;
        }
        if (object instanceof MagicSourceEvent) {
            effects.add((MagicSourceEvent)object);
        } else if (object instanceof Object[]) {
            for (int i = 0; i < Array.getLength(object); i++) {
                addEffects(Array.get(object, i), effects, seen, depth + 1);
            }
        } else if (object.getClass().getName().startsWith("magic.") && !(object instanceof MagicCardDefinition) && !(object instanceof Enum)) {
            for (Class<?> type = object.getClass(); type != Object.class; type = type.getSuperclass()) {
                for (final Field field : type.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers()) && !field.getType().isPrimitive()) {
                        try {
                            field.setAccessible(true);
                            addEffects(field.get(object), effects, seen, depth + 1);
                        } catch (final ReflectiveOperationException ex) {
                            throw new AssertionError(ex);
                        }
                    }
                }
            }
        }
    }

    private static Field getField(final Class<?> type, final String name) throws ReflectiveOperationException {
        final Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    @Override
    public void call(final SourceUnit source, final GeneratorContext context, final ClassNode type) {
        final ClassCodeExpressionTransformer transformer = new ClassCodeExpressionTransformer() {
            @Override
            protected SourceUnit getSourceUnit() {
                return source;
            }

            @Override
            public Expression transform(final Expression expression) {
                if (expression instanceof TernaryExpression) {
                    final TernaryExpression choice = (TernaryExpression)expression;
                    if (choice.getFalseExpression().getText().equals(NO_EFFECT)) {
                        return new TernaryExpression(
                            orStubbed(choice.getBooleanExpression()), transform(choice.getTrueExpression()), choice.getFalseExpression()
                        );
                    }
                }
                return expression;
            }

            @Override
            public void visitIfElse(final IfStatement statement) {
                super.visitIfElse(statement);
                final boolean isWithoutElse = statement.getElseBlock() == null || statement.getElseBlock() instanceof EmptyStatement;
                // the player still chooses, and "if (not possible) return" is about when there is no effect
                if (isWithoutElse && !statement.getBooleanExpression().getText().contains("event.is") &&
                    !statement.getIfBlock().getText().contains("return " + NO_EFFECT)) {
                    statement.setBooleanExpression(orStubbed(statement.getBooleanExpression()));
                }
            }
        };
        for (final MethodNode method : type.getMethods()) {
            if (Arrays.asList("executeTrigger", "executeEvent").contains(method.getName()) && method.getCode() != null) {
                transformer.visitMethod(method);
            }
        }
    }

    private static BooleanExpression orStubbed(final BooleanExpression condition) {
        final Expression isStubbed = new MethodCallExpression(
            new ClassExpression(ClassHelper.make(StubbedConditions.class)), "isStubbed", new ArgumentListExpression(new VariableExpression("this"))
        );
        final BooleanExpression result = new BooleanExpression(
            new BinaryExpression(isStubbed, Token.newSymbol(Types.LOGICAL_OR, -1, -1), condition)
        );
        result.setSourcePosition(condition);
        return result;
    }
}
