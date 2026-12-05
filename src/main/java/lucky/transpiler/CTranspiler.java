package lucky.transpiler;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lucky.ast.Program;
import lucky.ast.expression.*;
import lucky.ast.statement.*;

/** Generates C11 from a Lucky AST. Variables become numbered slots with runtime checks, so the C program reports the same errors as the interpreter. */
public class CTranspiler implements Transpiler {
    @Override
    public String targetName() {
        return "C";
    }

    @Override
    public String generate(Program program) {
        Emitter emitter = new Emitter();
        emitter.statements(program.statements(), 1);
        return emitter.result();
    }

    private static class Emitter {
        private final Map<String, Integer> slots = new LinkedHashMap<>();
        private final StringBuilder body = new StringBuilder();

        private int slot(String name) { return slots.computeIfAbsent(name, key -> slots.size()); }

        private void statements(List<Statement> statements, int indent) {
            for (Statement statement : statements) statement(statement, indent);
        }

        private void line(int indent, String text) {
            body.append("    ".repeat(indent)).append(text).append('\n');
        }

        private void statement(Statement statement, int indent) {
            if (statement instanceof Declaration declaration) {
                line(indent, "lucky_declare(" + slot(declaration.name()) + ", " + expression(declaration.initializer()) + ");");
            } else if (statement instanceof Assignment assignment) {
                line(indent, "lucky_assign(" + slot(assignment.name()) + ", " + expression(assignment.value()) + ");");
            } else if (statement instanceof Bark bark) {
                line(indent, "printf(\"%\" PRId32 \"\\n\", " + expression(bark.value()) + ");");
            } else if (statement instanceof IfStatement conditional) {
                line(indent, "if (" + condition(conditional.condition()) + ") {");
                statements(conditional.body(), indent + 1);
                line(indent, "}");
            } else if (statement instanceof Wap loop) {
                line(indent, "while (" + condition(loop.condition()) + ") {");
                statements(loop.body(), indent + 1);
                line(indent, "}");
            } else throw new IllegalArgumentException("Unknown statement: " + statement);
        }

        private String expression(Expression expression) {
            if (expression instanceof NumberExpression number) {
                // In C, -2147483648 is minus applied to 2147483648, which does not fit in int.
                return number.value() == Integer.MIN_VALUE ? "INT32_MIN" : Integer.toString(number.value());
            }
            if (expression instanceof VariableExpression variable) return "lucky_get(" + slot(variable.name()) + ")";
            if (expression instanceof MultiplyExpression multiplication) return "lucky_mul(" + expression(multiplication.left()) + ", " + expression(multiplication.right()) + ")";
            if (expression instanceof BinaryExpression binary) {
                String operation = switch (binary.operator()) {
                    case PLUS -> "lucky_add";
                    case MINUS -> "lucky_sub";
                    default -> throw new IllegalArgumentException("Expected arithmetic expression");
                };
                return operation + "(" + expression(binary.left()) + ", " + expression(binary.right()) + ")";
            }
            throw new IllegalArgumentException("Unknown expression: " + expression);
        }

        private String condition(Expression expression) {
            if (!(expression instanceof BinaryExpression binary)) throw new IllegalArgumentException("Expected comparison");
            String operator = switch (binary.operator()) {
                case LESS -> "<";
                case GREATER -> ">";
                case EQUAL_EQUAL -> "==";
                default -> throw new IllegalArgumentException("Expected comparison");
            };
            return expression(binary.left()) + " " + operator + " " + expression(binary.right());
        }

        private String result() {
            return """
                #include <stdint.h>
                #include <inttypes.h>
                #include <stdio.h>
                #include <stdlib.h>

                """
                // C does not allow arrays of size 0.
                + "#define LUCKY_VARIABLES " + Math.max(1, slots.size()) + "\n" + """
                static int32_t lucky_values[LUCKY_VARIABLES];
                static int lucky_defined[LUCKY_VARIABLES];

                void lucky_fail(const char *message) { fprintf(stderr, "Error: %s\\n", message); exit(1); }
                int32_t lucky_checked(int64_t value) {
                    if (value < INT32_MIN || value > INT32_MAX) lucky_fail("Integer overflow");
                    return (int32_t)value;
                }
                int32_t lucky_add(int32_t a, int32_t b) { return lucky_checked((int64_t)a + b); }
                int32_t lucky_sub(int32_t a, int32_t b) { return lucky_checked((int64_t)a - b); }
                int32_t lucky_mul(int32_t a, int32_t b) { return lucky_checked((int64_t)a * b); }
                int32_t lucky_get(int index) {
                    if (!lucky_defined[index]) lucky_fail("Undefined variable");
                    return lucky_values[index];
                }
                void lucky_declare(int index, int32_t value) {
                    if (lucky_defined[index]) lucky_fail("Variable already declared");
                    lucky_values[index] = value;
                    lucky_defined[index] = 1;
                }
                void lucky_assign(int index, int32_t value) {
                    if (!lucky_defined[index]) lucky_fail("Undefined variable");
                    lucky_values[index] = value;
                }

                int main(void) {
                """ + body + "    return 0;\n}\n";
        }
    }
}
