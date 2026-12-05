package lucky.transpiler;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lucky.ast.Program;
import lucky.ast.expression.*;
import lucky.ast.statement.*;

/**
 * Compiles a Lucky program to one WebAssembly module and renders it in two forms:
 * WebAssembly text (WAT) and the binary .wasm format.
 * Every instruction is written to both forms at the same time, so the text always describes the binary.
 * WebAssembly is a stack machine: instructions take their operands from the stack and push their result.
 */
final class WasmModule {
    /** Error codes sent to the host. web/lucky-host.js turns them into messages. */
    private static final int ERROR_OVERFLOW = 1, ERROR_UNDEFINED = 2, ERROR_REDECLARED = 3;

    /** Function indices: imported functions come first, then the functions defined here. */
    private static final int BARK_INDEX = 0, ERROR_INDEX = 1, REQUIRE_INDEX = 2, MAIN_INDEX = 3;

    private static final int TYPE_SECTION = 1, IMPORT_SECTION = 2, FUNCTION_SECTION = 3, EXPORT_SECTION = 7, CODE_SECTION = 10;

    private static final int I32 = 0x7F, I64 = 0x7E;

    private final Function require;
    private final Function main;

    private WasmModule(Function require, Function main) {
        this.require = require;
        this.main = main;
    }

    static WasmModule compile(Program program) {
        Function require = new Function("(func $require (param $ok i32) (param $code i32)");
        require.parameter("ok");
        require.parameter("code");
        require.localGet("ok");
        require.op("i32.eqz", 0x45);
        require.ifBlock();
        require.localGet("code");
        require.call("error", ERROR_INDEX);
        require.op("unreachable", 0x00);
        require.end();

        Function main = new Function("(func $main (export \"main\")");
        new Emitter(main).statements(program.statements());
        return new WasmModule(require, main);
    }

    String text() {
        return "(module\n"
            + "  ;; Functions provided by JavaScript.\n"
            + "  (import \"lucky\" \"bark\" (func $bark (param i32)))\n"
            + "  (import \"lucky\" \"error\" (func $error (param i32)))\n\n"
            + "  ;; Stops the program with an error code when $ok is 0.\n"
            + require.text() + "\n"
            + main.text()
            + ")\n";
    }

    byte[] binary() {
        Bytes module = new Bytes();
        module.raw(0x00, 0x61, 0x73, 0x6D);              // "\0asm"
        module.raw(0x01, 0x00, 0x00, 0x00);              // version 1

        Bytes types = new Bytes();
        types.u32(3);
        // 0x60 starts a function type: parameter count, parameter types, result count.
        types.raw(0x60, 1, I32, 0);                      // type 0: (i32) -> ()       bark, error
        types.raw(0x60, 2, I32, I32, 0);                 // type 1: (i32, i32) -> ()  require
        types.raw(0x60, 0, 0);                           // type 2: () -> ()          main
        module.section(TYPE_SECTION, types);

        Bytes imports = new Bytes();
        imports.u32(2);
        imports.name("lucky");
        imports.name("bark");
        imports.raw(0x00, 0);                            // a function of type 0
        imports.name("lucky");
        imports.name("error");
        imports.raw(0x00, 0);
        module.section(IMPORT_SECTION, imports);

        Bytes functions = new Bytes();
        functions.u32(2);
        functions.u32(1);                                // require has type 1
        functions.u32(2);                                // main has type 2
        module.section(FUNCTION_SECTION, functions);

        Bytes exports = new Bytes();
        exports.u32(1);
        exports.name("main");
        exports.raw(0x00);                               // export kind 0: function
        exports.u32(MAIN_INDEX);
        module.section(EXPORT_SECTION, exports);

        Bytes code = new Bytes();
        code.u32(2);
        code.sized(require.body());
        code.sized(main.body());
        module.section(CODE_SECTION, code);
        return module.toByteArray();
    }

    /** Walks the Lucky AST and emits the instructions of main. */
    private static final class Emitter {
        private static final String WIDE_RESULT = "lucky.wide";
        private final Function function;
        private final Map<String, String> variables = new LinkedHashMap<>();
        private int nextLabelId;

        Emitter(Function function) {
            this.function = function;
            function.local(WIDE_RESULT, I64, "64-bit result before the overflow check");
        }

        /**
         * Each Lucky variable uses two locals: its value and a flag that says whether it was declared.
         * WebAssembly sets every local to 0 when the function starts.
         * Names with characters WAT does not accept, such as "año", get a numbered name.
         * Lucky names cannot contain a dot, so ".declared" and "lucky.wide" never collide with them.
         */
        private String variable(String name) {
            String local = variables.get(name);
            if (local == null) {
                local = name.matches("[A-Za-z0-9_]+") ? name : "var." + variables.size();
                function.local(local, I32, local.equals(name) ? "" : name);
                function.local(local + ".declared", I32, "");
                variables.put(name, local);
            }
            return local;
        }

        void statements(List<Statement> statements) {
            for (Statement statement : statements) statement(statement);
        }

        private void statement(Statement statement) {
            if (statement instanceof Declaration declaration) {
                String local = variable(declaration.name());
                function.comment("num " + declaration.name());
                function.localGet(local + ".declared");
                function.op("i32.eqz", 0x45);
                require(ERROR_REDECLARED);
                expression(declaration.initializer());
                function.localSet(local);
                function.i32Const(1);
                function.localSet(local + ".declared");
            } else if (statement instanceof Assignment assignment) {
                function.comment(assignment.name() + " = ...");
                String local = requireDeclared(assignment.name());
                expression(assignment.value());
                function.localSet(local);
            } else if (statement instanceof Bark bark) {
                function.comment("bark");
                expression(bark.value());
                function.call("bark", BARK_INDEX);
            } else if (statement instanceof IfStatement conditional) {
                function.comment("if");
                condition(conditional.condition());
                function.ifBlock();
                statements(conditional.body());
                function.end();
            } else if (statement instanceof Wap loop) {
                int id = nextLabelId++;
                function.comment("wap");
                function.block("wap_end" + id);
                function.loop("wap_check" + id);
                condition(loop.condition());
                function.op("i32.eqz", 0x45);
                function.brIf("wap_end" + id);       // leave the loop when the condition is false
                statements(loop.body());
                function.br("wap_check" + id);       // go back and check the condition again
                function.end();
                function.end();
            } else throw new IllegalArgumentException("Unknown statement: " + statement);
        }

        /** Emits the runtime check for a variable that must already exist. */
        private String requireDeclared(String name) {
            String local = variable(name);
            function.localGet(local + ".declared");
            require(ERROR_UNDEFINED);
            return local;
        }

        /** Expects the condition on the stack: 1 continues, 0 stops with the error code. */
        private void require(int code) {
            function.i32Const(code);
            function.call("require", REQUIRE_INDEX);
        }

        private void expression(Expression expression) {
            if (expression instanceof NumberExpression number) {
                function.i32Const(number.value());
            } else if (expression instanceof VariableExpression variable) {
                function.localGet(requireDeclared(variable.name()));
            } else if (expression instanceof MultiplyExpression multiplication) {
                arithmetic(multiplication.left(), multiplication.right(), "i64.mul", 0x7E);
            } else if (expression instanceof BinaryExpression binary) {
                switch (binary.operator()) {
                    case PLUS -> arithmetic(binary.left(), binary.right(), "i64.add", 0x7C);
                    case MINUS -> arithmetic(binary.left(), binary.right(), "i64.sub", 0x7D);
                    default -> throw new IllegalArgumentException("Expected arithmetic expression");
                }
            } else throw new IllegalArgumentException("Unknown expression: " + expression);
        }

        /**
         * WebAssembly i32 arithmetic wraps around silently, so the operation runs on 64 bits.
         * The result fits in 32 bits only if cutting it to 32 bits and extending it back gives the same number.
         */
        private void arithmetic(Expression left, Expression right, String operation, int opcode) {
            expression(left);
            function.op("i64.extend_i32_s", 0xAC);
            expression(right);
            function.op("i64.extend_i32_s", 0xAC);
            function.op(operation, opcode);
            function.localSet(WIDE_RESULT);
            function.localGet(WIDE_RESULT);
            function.localGet(WIDE_RESULT);
            function.op("i32.wrap_i64", 0xA7);
            function.op("i64.extend_i32_s", 0xAC);
            function.op("i64.eq", 0x51);
            require(ERROR_OVERFLOW);
            function.localGet(WIDE_RESULT);
            function.op("i32.wrap_i64", 0xA7);
        }

        private void condition(Expression expression) {
            if (!(expression instanceof BinaryExpression binary)) throw new IllegalArgumentException("Expected comparison");
            expression(binary.left());
            expression(binary.right());
            switch (binary.operator()) {
                case LESS -> function.op("i32.lt_s", 0x48);
                case GREATER -> function.op("i32.gt_s", 0x4A);
                case EQUAL_EQUAL -> function.op("i32.eq", 0x46);
                default -> throw new IllegalArgumentException("Expected comparison");
            }
        }
    }

    /** One function written as WAT lines and as binary code at the same time. */
    private static final class Function {
        private final String header;
        private final List<String> names = new ArrayList<>();      // parameters first, then locals
        private final List<Integer> localTypes = new ArrayList<>();
        private final List<String> notes = new ArrayList<>();
        private final StringBuilder text = new StringBuilder();
        private final Bytes code = new Bytes();
        private final Deque<String> labels = new ArrayDeque<>();   // open blocks, innermost first
        private int parameters;

        Function(String header) {
            this.header = header;
        }

        void parameter(String name) {
            names.add(name);
            parameters++;
        }

        void local(String name, int type, String note) {
            names.add(name);
            localTypes.add(type);
            notes.add(note);
        }

        void comment(String note) { line(";; " + note); }

        void op(String name, int opcode) {
            line(name);
            code.raw(opcode);
        }

        void i32Const(int value) {
            line("i32.const " + value);
            code.raw(0x41);
            code.s32(value);
        }

        void localGet(String name) { localAccess("local.get", 0x20, name); }

        void localSet(String name) { localAccess("local.set", 0x21, name); }

        private void localAccess(String instruction, int opcode, String name) {
            int index = names.indexOf(name);
            if (index < 0) throw new IllegalStateException("Unknown local: " + name);
            line(instruction + " $" + name);
            code.raw(opcode);
            code.u32(index);
        }

        void call(String name, int index) {
            line("call $" + name);
            code.raw(0x10);
            code.u32(index);
        }

        void block(String label) { open("block $" + label, 0x02, label); }

        void loop(String label) { open("loop $" + label, 0x03, label); }

        void ifBlock() { open("if", 0x04, ""); }

        private void open(String instruction, int opcode, String label) {
            line(instruction);
            code.raw(opcode, 0x40);                          // 0x40: the block leaves no value
            labels.push(label);
        }

        void end() {
            labels.pop();
            line("end");
            code.raw(0x0B);
        }

        void br(String label) { branch("br", 0x0C, label); }

        void brIf(String label) { branch("br_if", 0x0D, label); }

        /** The binary format names a block by how many blocks out it is: 0 is the innermost. */
        private void branch(String instruction, int opcode, String label) {
            int depth = 0;
            for (String open : labels) {
                if (open.equals(label)) {
                    line(instruction + " $" + label);
                    code.raw(opcode);
                    code.u32(depth);
                    return;
                }
                depth++;
            }
            throw new IllegalStateException("Unknown label: " + label);
        }

        private void line(String instruction) {
            text.append("    ").append("  ".repeat(labels.size())).append(instruction).append('\n');
        }

        String text() {
            StringBuilder out = new StringBuilder("  ").append(header).append('\n');
            for (int i = 0; i < localTypes.size(); i++) {
                out.append("    (local $").append(names.get(parameters + i))
                    .append(localTypes.get(i) == I64 ? " i64)" : " i32)");
                if (!notes.get(i).isEmpty()) out.append("  ;; ").append(notes.get(i));
                out.append('\n');
            }
            return out.append(text).append("  )\n").toString();
        }

        /** Locals are declared in groups of consecutive locals with the same type. */
        byte[] body() {
            List<int[]> groups = new ArrayList<>();          // each group is {count, type}
            for (int type : localTypes) {
                if (!groups.isEmpty() && groups.get(groups.size() - 1)[1] == type) groups.get(groups.size() - 1)[0]++;
                else groups.add(new int[] {1, type});
            }
            Bytes body = new Bytes();
            body.u32(groups.size());
            for (int[] group : groups) {
                body.u32(group[0]);
                body.raw(group[1]);
            }
            body.writeBytes(code.toByteArray());
            body.raw(0x0B);                                  // end of the function
            return body.toByteArray();
        }
    }

    /** Byte buffer with the encodings used by the WebAssembly binary format. */
    private static final class Bytes extends ByteArrayOutputStream {
        void raw(int... values) {
            for (int value : values) write(value);
        }

        /** Unsigned LEB128: 7 bits per byte, the high bit says that more bytes follow. */
        void u32(long value) {
            do {
                int part = (int) (value & 0x7F);
                value >>>= 7;
                write(value != 0 ? part | 0x80 : part);
            } while (value != 0);
        }

        /** Signed LEB128, used by i32.const. */
        void s32(long value) {
            while (true) {
                int part = (int) (value & 0x7F);
                value >>= 7;
                // Stop when only sign bits remain and bit 6 of this byte already carries that sign.
                boolean done = (value == 0 && (part & 0x40) == 0) || (value == -1 && (part & 0x40) != 0);
                write(done ? part : part | 0x80);
                if (done) return;
            }
        }

        void name(String name) {
            sized(name.getBytes(StandardCharsets.UTF_8));
        }

        void sized(byte[] content) {
            u32(content.length);
            writeBytes(content);
        }

        void section(int id, Bytes content) {
            raw(id);
            sized(content.toByteArray());
        }
    }
}
