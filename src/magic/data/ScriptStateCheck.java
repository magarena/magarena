package magic.data;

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
import org.codehaus.groovy.ast.MethodNode;
import org.codehaus.groovy.ast.Parameter;
import org.codehaus.groovy.ast.Variable;
import org.codehaus.groovy.ast.expr.BinaryExpression;
import org.codehaus.groovy.ast.expr.ClosureExpression;
import org.codehaus.groovy.ast.expr.ConstructorCallExpression;
import org.codehaus.groovy.ast.expr.DeclarationExpression;
import org.codehaus.groovy.ast.expr.Expression;
import org.codehaus.groovy.ast.expr.MethodCallExpression;
import org.codehaus.groovy.ast.expr.PropertyExpression;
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

import magic.model.MagicCardDefinition;
import magic.model.event.MagicEvent;
import magic.model.mstatic.MagicStatic;
import magic.model.trigger.MagicTrigger;

/**
 * Checks the triggers and statics that a card script makes during the game, when the script is compiled.
 *
 * They are shared by all copies of the game that the AI makes, and are part of the state id. So they can only keep
 * plain values, as an object is of one copy of the game, and all of these have to be in their id. What is made at the
 * top of the script is made once, when the card is loaded, and can be used freely.
 *
 * The actions, choices and filters of an event that is made during the game are also part of the state id. An event has
 * its values in the open, in its ref, so what it is given can always be made once.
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
            new ScriptVisitor(source).visitMethod(run);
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
            if (expression.getOperation().isA(Types.ASSIGNMENT_OPERATOR) && expression.getLeftExpression() instanceof VariableExpression) {
                assigned.computeIfAbsent(
                    ((VariableExpression)expression.getLeftExpression()).getAccessedVariable(),
                    key -> new ArrayList<>()
                ).add(expression.getRightExpression());
            }
            super.visitBinaryExpression(expression);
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
                if (depth > 0 && (type.isDerivedFrom(STATIC) || type.isDerivedFrom(TRIGGER))) {
                    check(call, type);
                }
                depth++;
                type.visitContents(this);
                depth--;
            }
            if (depth > 0 && type.isDerivedFrom(EVENT)) {
                call.getArguments().visit(new EventVisitor(call));
            }
            super.visitConstructorCallExpression(call);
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
                if (call.getObjectExpression() instanceof VariableExpression) {
                    final Variable variable = ((VariableExpression)call.getObjectExpression()).getAccessedVariable();
                    if (variable != null && "call".equals(call.getMethodAsString()) && followed.add(variable)) {
                        for (final Expression value : assigned.getOrDefault(variable, Collections.emptyList())) {
                            if (value instanceof ClosureExpression) {
                                visitReturned(((ClosureExpression)value).getCode());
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
                if (code instanceof BlockStatement && !((BlockStatement)code).isEmpty()) {
                    final List<Statement> statements = ((BlockStatement)code).getStatements();
                    final Statement last = statements.get(statements.size() - 1);
                    if (last instanceof ExpressionStatement) {
                        ((ExpressionStatement)last).getExpression().visit(this);
                    }
                }
            }
        }

        private void check(final ConstructorCallExpression call, final ClassNode type) {
            final String kind = type.getSuperClass().getNameWithoutPackage();
            final String idMethod = type.isDerivedFrom(STATIC) ? "getStateId" : "hashCode";
            final MethodNode id = type.getDeclaredMethod(idMethod, Parameter.EMPTY_ARRAY);
            if (id == null) {
                error(call, kind + " is made during the game without " + idMethod + "(). " +
                    "Make it at the top of the script if it is always the same, or override " + idMethod + "().");
            }
            final Set<String> inId = id == null ? Collections.emptySet() : getNames(id);

            // has the arguments of the constructor and, added by the compiler, the variables that are captured
            for (final Expression argument : ((TupleExpression)call.getArguments()).getExpressions()) {
                final boolean isCaptured = argument instanceof VariableExpression &&
                    ((VariableExpression)argument).isUseReferenceDirectly();
                argument.visit(new CodeVisitorSupport() {
                    @Override
                    public void visitVariableExpression(final VariableExpression expression) {
                        final Variable variable = expression.getAccessedVariable();
                        final boolean isLocal = variable instanceof Parameter || variable instanceof VariableExpression;
                        if (!isLocal || expression.isThisExpression() || madeOnce.contains(variable)) {
                            return;
                        }
                        final String name = variable.getName();
                        final ClassNode variableType = variable.getOriginType();
                        if (isCaptured && !isPlainValue(variableType)) {
                            error(call, kind + " keeps the " + variableType.getNameWithoutPackage() + " \"" + name +
                                "\", which can be of another copy of the game. Keep a plain value, such as its id or index.");
                        } else if (id != null && !inId.contains(name)) {
                            error(call, kind + " uses \"" + name + "\", which is not in its " + idMethod + "().");
                        }
                    }
                });
            }
        }

        private static Set<String> getNames(final MethodNode method) {
            final Set<String> names = new HashSet<>();
            method.getCode().visit(new CodeVisitorSupport() {
                @Override
                public void visitVariableExpression(final VariableExpression expression) {
                    names.add(expression.getName());
                }
                @Override
                public void visitPropertyExpression(final PropertyExpression expression) {
                    names.add(expression.getPropertyAsString());
                    super.visitPropertyExpression(expression);
                }
            });
            return names;
        }

        private void error(final ASTNode node, final String message) {
            source.getErrorCollector().addErrorAndContinue(new SyntaxErrorMessage(
                new SyntaxException(message, node.getLineNumber(), node.getColumnNumber()), source
            ));
        }
    }
}
