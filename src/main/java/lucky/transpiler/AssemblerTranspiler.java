package lucky.transpiler;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lucky.ast.Program;
import lucky.ast.expression.*;
import lucky.ast.statement.*;
import lucky.lexer.TokenType;

/**
 * Generates x86-64 assembly for Windows directly from a Lucky AST.
 * The output uses GNU assembler Intel syntax. An expression always leaves its value in eax.
 */
public class AssemblerTranspiler implements Transpiler {
    @Override
    public String targetName() {
        return "assembly";
    }

    @Override
    public String generate(Program program) {
        Emitter emitter = new Emitter();
        emitter.statements(program.statements());
        return emitter.result();
    }

    private static class Emitter {
        private final Map<String, Integer> slots = new LinkedHashMap<>();
        private final StringBuilder code = new StringBuilder();
        private int nextLabelId;

        private int slot(String name) { return slots.computeIfAbsent(name, key -> slots.size()); }

        private void line(String instruction) { code.append("    ").append(instruction).append('\n'); }

        private void label(String name) { code.append(name).append(":\n"); }

        private void statements(List<Statement> statements) {
            for (Statement statement : statements) statement(statement);
        }

        private void statement(Statement statement) {
            if (statement instanceof Declaration declaration) {
                int slot = slot(declaration.name());
                line("# num " + declaration.name());
                line("cmp byte ptr [rip + lucky_defined" + slot + "], 0");
                line("jne lucky_redeclared");
                expression(declaration.initializer());
                line("mov dword ptr [rip + lucky_var" + slot + "], eax");
                line("mov byte ptr [rip + lucky_defined" + slot + "], 1");
            } else if (statement instanceof Assignment assignment) {
                line("# " + assignment.name() + " = ...");
                int slot = requireDeclared(assignment.name());
                expression(assignment.value());
                line("mov dword ptr [rip + lucky_var" + slot + "], eax");
            } else if (statement instanceof Bark bark) {
                line("# bark");
                expression(bark.value());
                // Windows x64 calling convention: first argument in rcx, second in rdx.
                line("mov edx, eax");
                line("lea rcx, [rip + lucky_format]");
                line("call printf");
            } else if (statement instanceof IfStatement conditional) {
                int id = nextLabelId++;
                line("# if");
                TokenType operator = compare(conditional.condition());
                line(jumpWhenFalse(operator) + " .Lif_end" + id);
                statements(conditional.body());
                label(".Lif_end" + id);
            } else if (statement instanceof Wap loop) {
                int id = nextLabelId++;
                line("# wap");
                line("jmp .Lwap_check" + id);
                label(".Lwap_body" + id);
                statements(loop.body());
                label(".Lwap_check" + id);
                TokenType operator = compare(loop.condition());
                line(jumpWhenTrue(operator) + " .Lwap_body" + id);
            } else throw new IllegalArgumentException("Unknown statement: " + statement);
        }

        /** Emits the runtime check for a variable that must already exist. */
        private int requireDeclared(String name) {
            int slot = slot(name);
            line("cmp byte ptr [rip + lucky_defined" + slot + "], 0");
            line("je lucky_undefined");
            return slot;
        }

        private void expression(Expression expression) {
            if (expression instanceof NumberExpression number) {
                line("mov eax, " + number.value());
            } else if (expression instanceof VariableExpression variable) {
                int slot = requireDeclared(variable.name());
                line("mov eax, dword ptr [rip + lucky_var" + slot + "]");
            } else if (expression instanceof MultiplyExpression multiplication) {
                operands(multiplication.left(), multiplication.right());
                checked("imul eax, ecx");
            } else if (expression instanceof BinaryExpression binary) {
                String instruction = switch (binary.operator()) {
                    case PLUS -> "add eax, ecx";
                    case MINUS -> "sub eax, ecx";
                    default -> throw new IllegalArgumentException("Expected arithmetic expression");
                };
                operands(binary.left(), binary.right());
                checked(instruction);
            } else throw new IllegalArgumentException("Unknown expression: " + expression);
        }

        /** Leaves the left value in eax and the right value in ecx, using the stack in between. */
        private void operands(Expression left, Expression right) {
            expression(left);
            line("push rax");
            expression(right);
            line("mov ecx, eax");
            line("pop rax");
        }

        /** The CPU sets the overflow flag when a signed 32-bit result does not fit. */
        private void checked(String instruction) {
            line(instruction);
            line("jo lucky_overflow");
        }

        private TokenType compare(Expression expression) {
            if (!(expression instanceof BinaryExpression binary)) throw new IllegalArgumentException("Expected comparison");
            operands(binary.left(), binary.right());
            line("cmp eax, ecx");
            return binary.operator();
        }

        private String jumpWhenTrue(TokenType operator) {
            return switch (operator) {
                case LESS -> "jl";
                case GREATER -> "jg";
                case EQUAL_EQUAL -> "je";
                default -> throw new IllegalArgumentException("Expected comparison");
            };
        }

        private String jumpWhenFalse(TokenType operator) {
            return switch (operator) {
                case LESS -> "jge";
                case GREATER -> "jle";
                case EQUAL_EQUAL -> "jne";
                default -> throw new IllegalArgumentException("Expected comparison");
            };
        }

        /**
         * Builds the whole file. The Windows x64 calling convention needs 32 bytes of shadow space before each call
         * and rsp aligned to 16. An error can jump to lucky_fail from any push depth, so it aligns rsp again.
         */
        private String result() {
            StringBuilder data = new StringBuilder();
            slots.forEach((name, slot) -> data.append("lucky_var" + slot + ": .long 0    # " + name + "\n"));
            slots.forEach((name, slot) -> data.append("lucky_defined" + slot + ": .byte 0\n"));

            return """
                .intel_syntax noprefix

                .section .rdata,"dr"
                lucky_format: .asciz "%d\\n"
                """
                + message("lucky_overflow_text", "Integer overflow")
                + message("lucky_undefined_text", "Undefined variable")
                + message("lucky_redeclared_text", "Variable already declared")
                + "\n.data\n" + data
                + """

                .text
                .globl main
                main:
                    push rbp
                    mov rbp, rsp
                    sub rsp, 32          # space Windows requires before calling a function
                """
                + code
                + """
                    xor eax, eax         # exit code 0
                    leave
                    ret

                """
                + failure("lucky_overflow", "Integer overflow")
                + failure("lucky_undefined", "Undefined variable")
                + failure("lucky_redeclared", "Variable already declared")
                + """
                lucky_fail:
                    and rsp, -16         # align the stack again
                    sub rsp, 32
                    mov ecx, 2           # 2 is standard error
                    call _write
                    mov ecx, 1
                    call exit
                """;
        }

        private String message(String label, String text) {
            return label + ": .ascii \"Error: " + text + "\\n\"\n";
        }

        /** Loads the message address and length expected by _write. */
        private String failure(String label, String text) {
            return label + ":\n"
                + "    lea rdx, [rip + " + label + "_text]\n"
                + "    mov r8d, " + ("Error: " + text + "\n").length() + "\n"
                + "    jmp lucky_fail\n";
        }
    }
}
