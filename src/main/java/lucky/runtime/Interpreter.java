package lucky.runtime;

import lucky.ast.Program;
import lucky.ast.expression.*;
import lucky.ast.statement.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Executes a Lucky syntax tree and emits output and trace events. */
public class Interpreter {
    private final Map<String, Integer> variables = new LinkedHashMap<>();
    private final Consumer<String> output;
    private final Consumer<String> trace;
    private int step;

    public Interpreter(Consumer<String> output, Consumer<String> trace) {
        this.output = output;
        this.trace = trace;
    }

    public void execute(Program program) {
        for (Statement statement : program.statements()) executeStatement(statement);
    }

    private void executeStatement(Statement statement) {
        if (statement instanceof Declaration declaration) {

            if (variables.containsKey(declaration.name())) throw new IllegalArgumentException("Variable already declared: " + declaration.name());
            int value = evaluate(declaration.initializer());
            variables.put(declaration.name(), value);
            log("declare " + declaration.name() + " = " + value);

        } else if (statement instanceof Assignment assignment) {

            if (!variables.containsKey(assignment.name())) throw new IllegalArgumentException("Undefined variable: " + assignment.name());
            int value = evaluate(assignment.value());
            variables.put(assignment.name(), value);
            log("assign " + assignment.name() + " = " + value);

        } else if (statement instanceof Bark bark) {
            int value = evaluate(bark.value());
            output.accept(Integer.toString(value));
            log("bark " + value);

        } else if (statement instanceof IfStatement conditional) {
            boolean result = evaluateCondition(conditional.condition());
            log("if " + result);

            if (result) conditional.body().forEach(this::executeStatement);

        } else if (statement instanceof Wap loop) {

            boolean shouldRepeat = checkLoopCondition(loop);

            while (shouldRepeat) {
                loop.body().forEach(this::executeStatement);
                shouldRepeat = checkLoopCondition(loop);
            }

        } else throw new IllegalArgumentException("Unknown statement: " + statement);
    }

    /** Evaluates the wap condition and traces it, including the final false check that ends the loop. */
    private boolean checkLoopCondition(Wap loop) {
        boolean result = evaluateCondition(loop.condition());
        log("wap " + result);
        return result;
    }

    private int evaluate(Expression expression) {
        if (expression instanceof NumberExpression number) return number.value();

        if (expression instanceof VariableExpression variable) {
            Integer value = variables.get(variable.name());

            if (value == null) throw new IllegalArgumentException("Undefined variable: " + variable.name());

            return value;

        }

        try {
            if (expression instanceof MultiplyExpression multiply) return Math.multiplyExact(evaluate(multiply.left()), evaluate(multiply.right()));

            if (expression instanceof BinaryExpression binary) {
                int left = evaluate(binary.left());
                int right = evaluate(binary.right());
                return switch (binary.operator()) {
                    case PLUS -> Math.addExact(left, right);
                    case MINUS -> Math.subtractExact(left, right);
                    default -> throw new IllegalArgumentException("Expected arithmetic expression");
                };
            }

        } catch (ArithmeticException e) { throw new IllegalArgumentException("Integer overflow", e); }
        throw new IllegalArgumentException("Unknown expression: " + expression);
    }

    private boolean evaluateCondition(Expression expression) {
        if (!(expression instanceof BinaryExpression binary)) throw new IllegalArgumentException("Expected comparison");

        int left = evaluate(binary.left());
        int right = evaluate(binary.right());

        return switch (binary.operator()) {
            case LESS -> left < right;
            case GREATER -> left > right;
            case EQUAL_EQUAL -> left == right;
            default -> throw new IllegalArgumentException("Expected comparison");
        };
    }

    private void log(String event) { trace.accept("Step " + (++step) + ": " + event + " | State: " + variables); }
}
