package lucky;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lucky.ast.Program;
import lucky.lexer.Lexer;
import lucky.parser.Parser;
import lucky.runtime.Interpreter;
import lucky.transpiler.Transpiler;
import lucky.transpiler.WasmTranspiler;
import lucky.transpiler.WatTranspiler;

/** Runs the generated .wasm with Node, which has the same WebAssembly engine as Chrome. */
public class WebAssemblyTest {
    private static final Transpiler WAT = new WatTranspiler();
    private static final Transpiler WASM = new WasmTranspiler();
    private static final byte[] MAGIC = {0x00, 0x61, 0x73, 0x6D, 0x01, 0x00, 0x00, 0x00}; // "\0asm" followed by version 1

    public static void main(String[] args) throws Exception {
        testText();
        testBinary();
        testSameOutputAsInterpreter();
        testRuntimeErrors();
        testCommand();
        System.out.println("WebAssembly tests passed.");
    }

    private static void testText() throws Exception {
        String wat = WAT.generate(parse(Files.readString(Path.of("examples/lucky.lky"))));
        for (String expected : List.of(
            "(module",
            "(import \"lucky\" \"bark\" (func $bark (param i32)))",
            "(local $countdown i32)",
            "i64.mul",
            "i64.sub",
            "block $wap_end0",
            "loop $wap_check0",
            "br_if $wap_end0",
            "br $wap_check0",
            "call $bark"
        )) require(wat.contains(expected), "Missing in WAT: " + expected + "\n" + wat);
        require(WASM.generate(parse("bark 1;")).equals(WAT.generate(parse("bark 1;"))),
            "The binary target must describe itself with the same WAT");
    }

    private static void testBinary() {
        byte[] binary = WASM.bytes(parse("num a = 7 * 2; bark a;"));
        require(Arrays.equals(Arrays.copyOf(binary, 8), MAGIC), "A .wasm file starts with \\0asm and version 1");
        byte[] text = WAT.bytes(parse("bark 1;"));
        require(new String(text, StandardCharsets.UTF_8).startsWith("(module"), "The WAT target writes text");
    }

    private static void testSameOutputAsInterpreter() throws Exception {
        List<String> sources = List.of(
            Files.readString(Path.of("examples/lucky.lky")),
            Files.readString(Path.of("examples/midterm.lky")),
            "num a = 2 + 3 * 4 - 1; num b = -a; bark a; bark b; bark a * b;",
            "num x = 1; if (x < 2) { bark 10; } if (x > 2) { bark 20; } if (x == 1) { bark 30; }",
            "num i = 0; num total = 0; wap (i < 3) { total = total + i; i = i + 1; } bark total;",
            "num i = 2; num j = 0; wap (i > 0) { j = 2; wap (j > 0) { if (j == 1) { bark i * 10 + j; } j = j - 1; } i = i - 1; }",
            "num año = 5; num ano = 6; bark año; bark ano; bark 0 - 2147483647 - 1;",
            ""
        );
        for (String source : sources) {
            Program program = parse(source);
            List<String> expected = new ArrayList<>();
            new Interpreter(expected::add, line -> {}).execute(program);
            Result result = runWasm(WASM.bytes(program));
            require(result.exitCode() == 0 && result.output().lines().toList().equals(expected),
                "Different output for: " + source + "\nexpected " + expected + "\ngot " + result);
        }
    }

    private static void testRuntimeErrors() throws Exception {
        expectError("bark 2147483647 + 1;", "Integer overflow");
        expectError("bark 0 - 2147483647 - 2;", "Integer overflow");
        expectError("bark 65536 * 65536;", "Integer overflow");
        expectError("bark 1 + missing;", "Undefined variable");
        expectError("missing = 1;", "Undefined variable");
        expectError("num x = 1; num x = 2;", "Variable already declared");
        expectError("num i = 0; wap (i < 2) { num y = 1; i = i + 1; }", "Variable already declared");
        expectError("if (1 > 2) { num hidden = 1; } bark hidden;", "Undefined variable");
        Result partial = runWasm(WASM.bytes(parse("bark 1; bark 2147483647 * 2; bark 3;")));
        require(partial.exitCode() == 1 && partial.output().startsWith("1") && !partial.output().contains("3"),
            "Output before the error must stay and nothing after it: " + partial);
        testErrorOrder();
    }

    /** When two errors are possible, the module must report the same one as the interpreter. */
    private static void testErrorOrder() throws Exception {
        for (String source : List.of(
            "num x = 1; num x = missing;",
            "num x = x;",
            "bark 2147483647 + 1 + missing;",
            "missing = 2147483647 * 2;"
        )) {
            String expected = null;
            try {
                new Interpreter(line -> {}, line -> {}).execute(parse(source));
            } catch (IllegalArgumentException e) {
                expected = e.getMessage().split(":")[0];
            }
            require(expected != null, "The interpreter should fail for: " + source);
            expectError(source, expected);
        }
    }

    private static void expectError(String source, String message) throws Exception {
        Result result = runWasm(WASM.bytes(parse(source)));
        require(result.exitCode() == 1 && result.output().contains("Error: " + message),
            "Expected " + message + " for: " + source + " got " + result);
    }

    /** Runs lucky.Transpile with every target and checks the written file. */
    private static void testCommand() throws Exception {
        Path dir = Files.createTempDirectory("lucky-wasm-command-");
        Path input = dir.resolve("program.lky");
        Path output = dir.resolve("program.out");
        try {
            Files.writeString(input, "num a = 7 * 2; bark a;");
            Result wat = transpile("--target=wat", input.toString(), output.toString());
            require(wat.exitCode() == 0 && Files.readString(output).contains("i64.mul")
                && wat.output().contains("Generated WebAssembly text"), "WAT missing: " + wat);
            Result optimized = transpile("--target=wat", "--optimize", input.toString(), output.toString());
            String folded = Files.readString(output);
            require(optimized.exitCode() == 0 && folded.contains("i32.const 14") && !folded.contains("i64.mul"),
                "Constant was not folded: " + optimized);
            Result wasm = transpile("--target=wasm", input.toString(), output.toString());
            byte[] binary = Files.readAllBytes(output);
            require(wasm.exitCode() == 0 && Arrays.equals(Arrays.copyOf(binary, 8), MAGIC)
                && wasm.output().contains("Generated WebAssembly binary"), "Binary missing: " + wasm);
            require(runWasm(binary).output().strip().equals("14"), "The written file does not run");
            Result asm = transpile("--target=asm", input.toString(), output.toString());
            require(asm.exitCode() == 0 && Files.readString(output).contains("imul eax, ecx"), "Assembly target broken: " + asm);
            Result c = transpile(input.toString(), output.toString());
            require(c.exitCode() == 0 && Files.readString(output).contains("int main"), "C target broken: " + c);
            Files.delete(output);
            Result unknown = transpile("--target=nope", input.toString(), output.toString());
            require(unknown.exitCode() == 1 && unknown.output().contains("[--target=c|asm|wat|wasm]")
                && !Files.exists(output), "Unknown target accepted: " + unknown);
        } finally {
            Files.deleteIfExists(output);
            Files.deleteIfExists(input);
            Files.deleteIfExists(dir);
        }
    }

    private static Result transpile(String... options) throws Exception {
        List<String> command = new ArrayList<>(List.of(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-cp", Path.of(System.getProperty("java.class.path")).toAbsolutePath().toString(),
            "lucky.Transpile"));
        command.addAll(List.of(options));
        return run(new ProcessBuilder(command));
    }

    private static Result runWasm(byte[] binary) throws Exception {
        Path dir = Files.createTempDirectory("lucky-wasm-test-");
        Path file = dir.resolve("program.wasm");
        try {
            Files.write(file, binary);
            return run(new ProcessBuilder("node", "scripts/run-wasm.mjs", file.toString()));
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
    }

    private static Result run(ProcessBuilder builder) throws IOException, InterruptedException {
        Process process = builder.redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Result(process.waitFor(), output);
    }

    private static Program parse(String source) {
        return new Parser(new Lexer(source).tokenize()).parse();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record Result(int exitCode, String output) {}
}
