package lucky;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lucky.ast.Program;
import lucky.lexer.Lexer;
import lucky.parser.Parser;
import lucky.runtime.Interpreter;
import lucky.transpiler.CTranspiler;
import lucky.optimizer.ConstantFolder;

/** Compiles the generated C with GCC and compares its output with the interpreter, with and without constant folding. */
public class CTranspilerTest {
    public static void main(String[] args) throws Exception {
        Program program = parse(Files.readString(Path.of("examples/lucky.lky")));
        String unoptimized = new CTranspiler().generate(program);
        String optimized = new CTranspiler().generate(new ConstantFolder().optimize(program));
        require(unoptimized.contains("lucky_mul(7, 2)"), "Original multiplication is missing");
        require(!optimized.contains("lucky_mul(7, 2)"), "Constant multiplication was not folded");
        compareOutputs(program, unoptimized);
        compareOutputs(program, optimized);
        // "int" is a C keyword and "año" is not ASCII; both must still compile.
        Program cKeywordNames = parse("num int = 7; num año = -2; bark int + año;");
        compareOutputs(cKeywordNames, new CTranspiler().generate(cKeywordNames));
        Program overflow = parse("bark 2147483647 + 1;");
        String overflowC = new CTranspiler().generate(new ConstantFolder().optimize(overflow));
        require(overflowC.contains("lucky_add(2147483647, 1)"), "Overflow must not be folded");
        expectGeneratedFailure(overflowC, "Integer overflow");
        expectGeneratedFailure(new CTranspiler().generate(parse("bark missing;")), "Undefined variable");
        expectGeneratedFailure(new CTranspiler().generate(parse("num x = 1; num x = 2;")), "already declared");
        Program minimum = parse("bark 0 - 2147483647 - 1;");
        compareOutputs(minimum, new CTranspiler().generate(new ConstantFolder().optimize(minimum)));
        testCommand();
        System.out.println("Transpiler and optimization tests passed.");
    }

    private static Program parse(String source) {
        return new Parser(new Lexer(source).tokenize()).parse();
    }

    private static void compareOutputs(Program program, String cSource) throws Exception {
        List<String> expected = new ArrayList<>();
        new Interpreter(expected::add, line -> {}).execute(program);
        ProcessResult execution = compileAndRun(cSource);
        require(execution.exitCode() == 0, "Generated program failed: " + execution.output());
        require(execution.output().lines().toList().equals(expected), "Different output: " + execution.output());
    }

    private static void expectGeneratedFailure(String cSource, String expectedMessage) throws Exception {
        ProcessResult execution = compileAndRun(cSource);
        require(execution.exitCode() != 0 && execution.output().contains(expectedMessage),
            "Expected failure containing " + expectedMessage + ": " + execution);
    }

    private static ProcessResult compileAndRun(String cSource) throws Exception {
        Path directory = Files.createTempDirectory("lucky-c-test-");
        Path cFile = directory.resolve("program.c");
        Path executable = directory.resolve("program.exe");
        try {
            Files.writeString(cFile, cSource);
            ProcessResult compilation = run(List.of("gcc", "-std=c11", "-Wall", "-Wextra", "-Werror", cFile.toString(), "-o", executable.toString()));
            require(compilation.exitCode() == 0, "C compilation failed: " + compilation.output());
            return run(List.of(executable.toString()));
        } finally {
            Files.deleteIfExists(executable);
            Files.deleteIfExists(cFile);
            Files.deleteIfExists(directory);
        }
    }

    private static ProcessResult run(List<String> command) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new ProcessResult(process.waitFor(), output);
    }

    private static void testCommand() throws Exception {
        Path directory = Files.createTempDirectory("lucky-command-test-");
        Path input = directory.resolve("input.lky");
        Path output = directory.resolve("output.c");
        Path dashedOutput = directory.resolve("--report.c");
        try {
            Files.writeString(input, "num age = 7 * 2; bark age;");
            ByteArrayOutputStream messages = new ByteArrayOutputStream();
            try (PrintStream stream = new PrintStream(messages, true, StandardCharsets.UTF_8)) {
                require(Transpile.run(new String[] {"--optimize", input.toString(), output.toString()}, stream, stream) == 0,
                    "Transpiler command failed: " + messages);
                require(Files.readString(output).contains("lucky_declare(0, 14)"), "Optimized C missing");
                require(Transpile.run(new String[] {input.toString(), input.toString()}, stream, stream) != 0,
                    "The input file must be protected");
                require(Files.readString(input).equals("num age = 7 * 2; bark age;"), "Input was changed");
                require(Transpile.run(new String[] {input.toString(), "--optimize"}, stream, stream) != 0,
                    "An option cannot be used as the output path");
            }
            String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            String classPath = Path.of(System.getProperty("java.class.path")).toAbsolutePath().toString();
            for (List<String> args : List.of(
                List.of(java, "-cp", classPath, "lucky.Transpile", input.toString(), "--report.c"),
                List.of(java, "-cp", classPath, "lucky.Transpile", "--optimize", input.toString(), "--report.c")
            )) {
                Process process = new ProcessBuilder(args).directory(directory.toFile()).redirectErrorStream(true).start();
                String result = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                require(process.waitFor() == 0 && Files.exists(dashedOutput), "Dashed filename rejected: " + result);
                Files.delete(dashedOutput);
            }
        } finally {
            Files.deleteIfExists(dashedOutput);
            Files.deleteIfExists(output);
            Files.deleteIfExists(input);
            Files.deleteIfExists(directory);
        }
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    private record ProcessResult(int exitCode, String output) {}
}
