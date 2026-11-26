package lucky.optimizer;

import java.util.List;
import lucky.ast.Program;
import lucky.ast.expression.*;
import lucky.ast.statement.*;

/** Replaces arithmetic on integer literals with its result when it fits in an int. */
public class ConstantFolder {
    public Program optimize(Program program) {
        return new Program(optimizeStatements(program.statements()));
    }

    private List<Statement> optimizeStatements(List<Statement> statements) {
        return statements.stream().map(this::optimizeStatement).toList();
    }

    private Statement optimizeStatement(Statement statement) {
        if (statement instanceof Declaration declaration) return new Declaration(declaration.name(), optimizeExpression(declaration.initializer()));
        if (statement instanceof Assignment assignment) return new Assignment(assignment.name(), optimizeExpression(assignment.value()));
        if (statement instanceof Bark bark) return new Bark(optimizeExpression(bark.value()));
        if (statement instanceof IfStatement conditional) return new IfStatement(optimizeExpression(conditional.condition()), optimizeStatements(conditional.body()));
        if (statement instanceof Wap loop) return new Wap(optimizeExpression(loop.condition()), optimizeStatements(loop.body()));
        throw new IllegalArgumentException("Unknown statement: " + statement);
    }

    private Expression optimizeExpression(Expression expression) {
        if (expression instanceof MultiplyExpression multiplication) {
            Expression left = optimizeExpression(multiplication.left());
            Expression right = optimizeExpression(multiplication.right());
            if (left instanceof NumberExpression a && right instanceof NumberExpression b) {
                try { return new NumberExpression(Math.multiplyExact(a.value(), b.value())); }
                catch (ArithmeticException ignored) { /* Keep overflow observable at execution. */ }
            }
            return new MultiplyExpression(left, right);
        }
        if (expression instanceof BinaryExpression binary) {
            Expression left = optimizeExpression(binary.left());
            Expression right = optimizeExpression(binary.right());
            if (left instanceof NumberExpression a && right instanceof NumberExpression b) {
                try {
                    return switch (binary.operator()) {
                        case PLUS -> new NumberExpression(Math.addExact(a.value(), b.value()));
                        case MINUS -> new NumberExpression(Math.subtractExact(a.value(), b.value()));
                        default -> new BinaryExpression(left, binary.operator(), right);
                    };
                } catch (ArithmeticException ignored) { /* Keep overflow observable at execution. */ }
            }
            return new BinaryExpression(left, binary.operator(), right);
        }
        if (expression instanceof NumberExpression || expression instanceof VariableExpression) return expression;
        throw new IllegalArgumentException("Unknown expression: " + expression);
    }
}
