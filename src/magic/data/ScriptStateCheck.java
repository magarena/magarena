package magic.data;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.codehaus.groovy.ast.ASTNode;
import org.codehaus.groovy.ast.ClassCodeVisitorSupport;
import org.codehaus.groovy.ast.ClassHelper;
import org.codehaus.groovy.ast.ClassNode;
import org.codehaus.groovy.ast.CodeVisitorSupport;
import org.codehaus.groovy.ast.FieldNode;
import org.codehaus.groovy.ast.MethodNode;
import org.codehaus.groovy.ast.Parameter;
import org.codehaus.groovy.ast.Variable;
import org.codehaus.groovy.ast.expr.BinaryExpression;
import org.codehaus.groovy.ast.expr.CastExpression;
import org.codehaus.groovy.ast.expr.ClosureExpression;
import org.codehaus.groovy.ast.expr.ConstructorCallExpression;
import org.codehaus.groovy.ast.expr.DeclarationExpression;
import org.codehaus.groovy.ast.expr.Expression;
import org.codehaus.groovy.ast.expr.MethodCallExpression;
import org.codehaus.groovy.ast.expr.PostfixExpression;
import org.codehaus.groovy.ast.expr.PrefixExpression;
import org.codehaus.groovy.ast.expr.StaticMethodCallExpression;
import org.codehaus.groovy.ast.expr.TupleExpression;
import org.codehaus.groovy.ast.expr.VariableExpression;
import org.codehaus.groovy.ast.stmt.BlockStatement;
import org.codehaus.groovy.ast.stmt.ExpressionStatement;
import org.codehaus.groovy.ast.stmt.ReturnStatement;
import org.codehaus.groovy.ast.stmt.Statement;
import org.codehaus.groovy.classgen.GeneratorContext;
import org.codehaus.groovy.control.CompilePhase;
import org.codehaus.groovy.control.SourceUnit;
import org.codehaus.groovy.control.customizers.CompilationCustomizer;
import org.codehaus.groovy.control.messages.SyntaxErrorMessage;
import org.codehaus.groovy.syntax.SyntaxException;
import org.codehaus.groovy.syntax.Types;
import org.codehaus.groovy.transform.stc.StaticTypesMarker;

import magic.model.MagicCardDefinition;
import magic.model.event.MagicEvent;
import magic.model.mstatic.MagicStatic;
import magic.model.trigger.MagicTrigger;

/**
 * Checks the triggers and statics that a card script makes during the game, when the script is compiled.
 *
 * They are shared by all copies of the game that the AI makes, and are part of the state id. So they can only keep
 * plain values, as an object is of one copy of the game. These are in their id, see ValueHash, but what is given to the
 * constructor is only in it if the constructor stores it. What is made at the top of the script is made once, when the
 * card is loaded, and can be used freely.
 *
 * The actions, choices and filters of an event that is made during the game are also part of the state id. An event has
 * its values in the open, in its ref, so what it is given can always be made once.
 *
 * A closure can not be used as an abstract class. Groovy generates a class for that, which all closures used as the same
 * type share, and it can generate more than one. So its hash code is not of the closure, and not always the same.
 *
 * The kept values need a declared type, as one without is seen as an object.
 */
class ScriptStateCheck extends CompilationCustomizer {

    private static final ClassNode STATIC = ClassHelper.make(MagicStatic.class);
    private static final ClassNode TRIGGER = ClassHelper.make(MagicTrigger.class);
    private static final ClassNode EVENT = ClassHelper.make(MagicEvent.class);
    private static final ClassNode CARD_DEFINITION = ClassHelper.make(MagicCardDefinition.class);

    ScriptStateCheck() {
        super(CompilePhase.INSTRUCTION_SELECTION);
    }

    @Override
    public void call(final SourceUnit source, final GeneratorContext context, final ClassNode classNode) {
        final MethodNode run = classNode.isScript() ? classNode.getDeclaredMethod("run", Parameter.EMPTY_ARRAY) : null;
        if (run != null) {
            final ScriptVisitor visitor = new ScriptVisitor(source);
            visitor.visitMethod(run);
            visitor.checkUnchanged();
        }
    }

    private static boolean isPlainValue(final ClassNode type) {
        return ClassHelper.isPrimitiveType(ClassHelper.getUnwrapper(type)) ||
            type.equals(ClassHelper.STRING_TYPE) ||
            type.equals(ClassHelper.GSTRING_TYPE) ||
            type.isEnum() ||
            type.equals(CARD_DEFINITION);
    }

    private static final class ScriptVisitor extends ClassCodeVisitorSupport {

        private final SourceUnit source;
        private final Set<Variable> madeOnce = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Map<Variable, List<Expression>> assigned = new IdentityHashMap<>();
        private final Set<Variable> changed = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Map<Variable, ConstructorCallExpression> kept = new IdentityHashMap<>();
        private final Set<ClassNode> visited = new HashSet<>();

        // of closures and methods, 0 is the top of the script
        private int depth;

        ScriptVisitor(final SourceUnit source) {
            this.source = source;
        }

        @Override
        protected SourceUnit getSourceUnit() {
            return source;
        }

        @Override
        public void visitDeclarationExpression(final DeclarationExpression expression) {
            if (depth == 0 && !expression.isMultipleAssignmentDeclaration()) {
                madeOnce.add(expression.getVariableExpression());
            }
            super.visitDeclarationExpression(expression);
        }

        // also for declarations
        @Override
        public void visitBinaryExpression(final BinaryExpression expression) {
            if (expression.getOperation().isA(Types.ASSIGNMENT_OPERATOR) && expression.getLeftExpression() instanceof VariableExpression variable) {
                assigned.computeIfAbsent(
                    variable.getAccessedVariable(),
                    key -> new ArrayList<>()
                ).add(expression.getRightExpression());
                checkClosure(expression.getRightExpression(), variable.getOriginType());
            }
            super.visitBinaryExpression(expression);
        }

        @Override
        public void visitPostfixExpression(final PostfixExpression expression) {
            addChanged(expression.getExpression());
            super.visitPostfixExpression(expression);
        }

        @Override
        public void visitPrefixExpression(final PrefixExpression expression) {
            addChanged(expression.getExpression());
            super.visitPrefixExpression(expression);
        }

        private void addChanged(final Expression expression) {
            if (expression instanceof VariableExpression variable) {
                changed.add(variable.getAccessedVariable());
            }
        }

        @Override
        public void visitClosureExpression(final ClosureExpression expression) {
            depth++;
            super.visitClosureExpression(expression);
            depth--;
        }

        @Override
        public void visitConstructorCallExpression(final ConstructorCallExpression call) {
            final ClassNode type = call.getType();
            if (call.isUsingAnonymousInnerClass() && visited.add(type)) {
                if (type.isDerivedFrom(STATIC) || type.isDerivedFrom(TRIGGER)) {
                    check(call, type);
                }
                depth++;
                type.visitContents(this);
                depth--;
            }
            if (depth > 0 && type.isDerivedFrom(EVENT)) {
                call.getArguments().visit(new EventVisitor(call));
            }
            checkArguments(call.getNodeMetaData(StaticTypesMarker.DIRECT_METHOD_CALL_TARGET), call.getArguments());
            super.visitConstructorCallExpression(call);
        }

        @Override
        public void visitMethodCallExpression(final MethodCallExpression call) {
            checkArguments(call.getNodeMetaData(StaticTypesMarker.DIRECT_METHOD_CALL_TARGET), call.getArguments());
            super.visitMethodCallExpression(call);
        }

        @Override
        public void visitStaticMethodCallExpression(final StaticMethodCallExpression call) {
            checkArguments(call.getNodeMetaData(StaticTypesMarker.DIRECT_METHOD_CALL_TARGET), call.getArguments());
            super.visitStaticMethodCallExpression(call);
        }

        @Override
        public void visitCastExpression(final CastExpression expression) {
            checkClosure(expression.getExpression(), expression.getType());
            super.visitCastExpression(expression);
        }

        private void checkArguments(final Object target, final Expression arguments) {
            if (target instanceof MethodNode method && arguments instanceof TupleExpression tuple) {
                final Parameter[] parameters = method.getParameters();
                final List<Expression> values = tuple.getExpressions();
                for (int i = 0; i < values.size() && parameters.length > 0; i++) {
                    // the last one can be repeated
                    final ClassNode type = parameters[Math.min(i, parameters.length - 1)].getType();
                    checkClosure(values.get(i), i >= parameters.length - 1 && type.isArray() ? type.getComponentType() : type);
                }
            }
        }

        private void checkClosure(final Expression value, final ClassNode type) {
            if (!type.isInterface() && Modifier.isAbstract(type.getModifiers()) && !type.equals(ClassHelper.CLOSURE_TYPE) && isClosure(value)) {
                final String name = type.getNameWithoutPackage().replace('$', '.');
                error(value, "A closure is used as " + name + ", which does not have the same hash code each time. " +
                    "Use new " + name + "() { ... } instead.");
            }
        }

        private boolean isClosure(final Expression value) {
            // the type is not known where a variable is used in another closure or class
            if (value instanceof VariableExpression variable &&
                assigned.getOrDefault(variable.getAccessedVariable(), Collections.emptyList()).stream().anyMatch(ClosureExpression.class::isInstance)) {
                return true;
            }
            return value instanceof ClosureExpression ||
                value.getNodeMetaData(StaticTypesMarker.INFERRED_TYPE) instanceof ClassNode inferred && inferred.equals(ClassHelper.CLOSURE_TYPE) ||
                value.getType().equals(ClassHelper.CLOSURE_TYPE);
        }

        /** Finds what is made each time for an event, also if it is by way of a variable or of a closure that returns it. */
        private final class EventVisitor extends CodeVisitorSupport {

            private final ConstructorCallExpression event;
            private final Set<Variable> followed = Collections.newSetFromMap(new IdentityHashMap<>());

            EventVisitor(final ConstructorCallExpression event) {
                this.event = event;
            }

            private void madeEachTime(final String what) {
                error(event, event.getType().getNameWithoutPackage() + " is given a " + what + " that is made each time. " +
                    "Make it at the top of the script, and give the event the values it needs.");
            }

            @Override
            public void visitClosureExpression(final ClosureExpression expression) {
                madeEachTime("closure");
            }

            @Override
            public void visitConstructorCallExpression(final ConstructorCallExpression call) {
                if (call.isUsingAnonymousInnerClass()) {
                    madeEachTime(call.getType().getUnresolvedSuperClass().getNameWithoutPackage());
                } else {
                    super.visitConstructorCallExpression(call);
                }
            }

            @Override
            public void visitVariableExpression(final VariableExpression expression) {
                final Variable variable = expression.getAccessedVariable();
                if (!madeOnce.contains(variable) && followed.add(variable)) {
                    for (final Expression value : assigned.getOrDefault(variable, Collections.emptyList())) {
                        value.visit(this);
                    }
                }
            }

            // closures that are given to a method, such as findAll, are used at once
            @Override
            public void visitMethodCallExpression(final MethodCallExpression call) {
                if (call.getObjectExpression() instanceof VariableExpression object) {
                    final Variable variable = object.getAccessedVariable();
                    if (variable != null && "call".equals(call.getMethodAsString()) && followed.add(variable)) {
                        for (final Expression value : assigned.getOrDefault(variable, Collections.emptyList())) {
                            if (value instanceof ClosureExpression closure) {
                                visitReturned(closure.getCode());
                            }
                        }
                    }
                }
            }

            @Override
            public void visitStaticMethodCallExpression(final StaticMethodCallExpression call) {
                // nothing in it is kept
            }

            private void visitReturned(final Statement code) {
                code.visit(new CodeVisitorSupport() {
                    @Override
                    public void visitReturnStatement(final ReturnStatement statement) {
                        statement.getExpression().visit(EventVisitor.this);
                    }
                    @Override
                    public void visitClosureExpression(final ClosureExpression expression) {
                        // has its own return
                    }
                });
                if (code instanceof BlockStatement block && !block.isEmpty()) {
                    final List<Statement> statements = block.getStatements();
                    final Statement last = statements.get(statements.size() - 1);
                    if (last instanceof ExpressionStatement statement) {
                        statement.getExpression().visit(this);
                    }
                }
            }
        }

        private void check(final ConstructorCallExpression call, final ClassNode type) {
            final String kind = type.getSuperClass().getNameWithoutPackage();
            if (type.getDeclaredMethod("hashCode", Parameter.EMPTY_ARRAY) != null) {
                error(call, kind + " has its own hashCode(), which is made from what it keeps.");
            }

            // has the arguments of the constructor and, added by the compiler, the variables that are captured
            final Set<String> captured = new HashSet<>();
            for (final Expression argument : ((TupleExpression)call.getArguments()).getExpressions()) {
                final boolean isCaptured = argument instanceof VariableExpression &&
                    ((VariableExpression)argument).isUseReferenceDirectly();
                if (isCaptured) {
                    captured.add(((VariableExpression)argument).getName());
                }
                argument.visit(new CodeVisitorSupport() {
                    @Override
                    public void visitVariableExpression(final VariableExpression expression) {
                        final Variable variable = expression.getAccessedVariable();
                        final boolean isLocal = variable instanceof Parameter || variable instanceof VariableExpression;
                        if (!isLocal || expression.isThisExpression()) {
                            return;
                        }
                        if (madeOnce.contains(variable)) {
                            if (isCaptured) {
                                kept.put(variable, call);
                            }
                            return;
                        }
                        final String name = variable.getName();
                        final ClassNode variableType = variable.getOriginType();
                        if (!isCaptured) {
                            error(call, kind + " is given \"" + name + "\" as it is made, which may then not be in its state id. " +
                                "Use the value inside its methods.");
                        } else if (!isPlainValue(variableType)) {
                            error(call, kind + " keeps the " + variableType.getNameWithoutPackage() + " \"" + name +
                                "\", which can be of another copy of the game. Keep a plain value, such as the index of a player or the id of a card. For a permanent give it to the action that adds this.");
                        } else {
                            kept.put(variable, call);
                        }
                    }
                });
            }

            // the compiler adds a field for each captured variable and one for what it is made in
            for (final FieldNode field : type.getFields()) {
                if (!field.isStatic() && !captured.contains(field.getName()) && !field.getName().startsWith("this$")) {
                    error(call, kind + " has the field \"" + field.getName() + "\", which is shared by all copies of the game.");
                }
            }
        }

        /** The state id is made once. */
        private void checkUnchanged() {
            kept.forEach((variable, call) -> {
                if (changed.contains(variable) || assigned.getOrDefault(variable, Collections.emptyList()).size() > 1) {
                    error(call, call.getType().getSuperClass().getNameWithoutPackage() + " keeps \"" + variable.getName() +
                        "\", which changes. Copy it to a variable that does not.");
                }
            });
        }

        private void error(final ASTNode node, final String message) {
            source.getErrorCollector().addErrorAndContinue(new SyntaxErrorMessage(
                new SyntaxException(message, node.getLineNumber(), node.getColumnNumber()), source
            ));
        }
    }
}
