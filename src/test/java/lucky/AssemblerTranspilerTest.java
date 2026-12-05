package lucky;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lucky.ast.Program;
import lucky.lexer.Lexer;
import lucky.parser.Parser;
import lucky.runtime.Interpreter;
import lucky.transpiler.AssemblerTranspiler;
import lucky.transpiler.Transpiler;

/** Assembles the generated x86-64 code with GCC and compares its output with the interpreter. */
public class AssemblerTranspilerTest {
    private static final Transpiler TRANSPILER = new AssemblerTranspiler();

    public static void main(String[] args) throws Exception {
        testInstructions();
        testSameOutputAsInterpreter();
        testRuntimeErrors();
        testCommand();
        System.out.println("Assembler transpiler tests passed.");
    }

    private static void testInstructions() throws Exception {
        String assembly = TRANSPILER.generate(parse(Files.readString(Path.of("examples/midterm.lky"))));
        for (String expected : List.of(
            "mov dword ptr [rip + lucky_var0], eax",
            "add eax, ecx",
            "sub eax, ecx",
            "jmp .Lwap_check",
            "jg .Lwap_body"
        )) require(assembly.contains(expected), "Missing instruction: " + expected + "\n" + assembly);
        require(!assembly.contains("lucky_declare"), "The assembly must not come from the C backend");
    }

    private static void testSameOutputAsInterpreter() throws Exception {
        List<String> sources = List.of(
            Files.readString(Path.of("examples/midterm.lky")),
            Files.readString(Path.of("examples/lucky.lky")),
            "num a = 2 + 3 * 4 - 1; num b = -a; bark a; bark b; bark a * b;",
            "num x = 1; if (x < 2) { bark 10; } if (x > 2) { bark 20; } if (x == 1) { bark 30; }",
            "num i = 0; num total = 0; wap (i < 3) { total = total + i; i = i + 1; } bark total;",
            "num i = 2; num j = 0; wap (i > 0) { j = 2; wap (j > 0) { bark i * 10 + j; j = j - 1; } i = i - 1; }",
            "num año = 5; bark año; bark 0 - 2147483647 - 1;",
            ""
        );
        for (String source : sources) {
            Program program = parse(source);
            List<String> expected = new ArrayList<>();
            new Interpreter(expected::add, line -> {}).execute(program);
            Result result = assembleAndRun(TRANSPILER.generate(program));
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
    }

    private static void expectError(String source, String message) throws Exception {
        Result result = assembleAndRun(TRANSPILER.generate(parse(source)));
        require(result.exitCode() == 1 && result.output().contains("Error: " + message),
            "Expected " + message + " for: " + source + " got " + result);
    }

    /** The command must produce assembly without GCC, because GCC is only needed to assemble it. */
    private static void testCommand() throws Exception {
        Path dir = Files.createTempDirectory("lucky-assembly-command-");
        Path input = dir.resolve("program.lky");
        Path output = dir.resolve("program.s");
        try {
            Files.writeString(input, "num a = 7 * 2; bark a;");
            Result plain = transpile("--target=asm", input.toString(), output.toString());
            require(plain.exitCode() == 0 && Files.readString(output).contains("imul eax, ecx"), "Assembly missing: " + plain);
            Result optimized = transpile("--target=asm", "--optimize", input.toString(), output.toString());
            String assembly = Files.readString(output);
            require(optimized.exitCode() == 0 && assembly.contains("mov eax, 14") && !assembly.contains("imul"),
                "Constant was not folded: " + optimized);
            Result c = transpile("--target=c", input.toString(), output.toString());
            require(c.exitCode() == 0 && Files.readString(output).contains("int main"), "C target missing: " + c);
            Files.delete(output);
            Result unknown = transpile("--target=nope", input.toString(), output.toString());
            require(unknown.exitCode() == 1 && unknown.output().contains("Usage:") && !Files.exists(output),
                "Unknown target accepted: " + unknown);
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
        ProcessBuilder builder = new ProcessBuilder(command);
        // An empty PATH proves the command does not call GCC.
        builder.environment().put("PATH", "");
        return run(builder);
    }

    private static Result assembleAndRun(String assembly) throws Exception {
        Path dir = Files.createTempDirectory("lucky-assembly-test-");
        Path file = dir.resolve("program.s");
        Path executable = dir.resolve("program.exe");
        try {
            Files.writeString(file, assembly);
            Result build = run(new ProcessBuilder("gcc", file.toString(), "-o", executable.toString()));
            require(build.exitCode() == 0, "Assembly was rejected: " + build.output() + "\n" + assembly);
            return run(new ProcessBuilder(executable.toString()));
        } finally {
            Files.deleteIfExists(executable);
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
