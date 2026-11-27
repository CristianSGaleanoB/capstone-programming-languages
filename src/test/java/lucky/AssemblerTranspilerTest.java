package lucky;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lucky.ast.Program;
import lucky.lexer.Lexer;
import lucky.parser.Parser;
import lucky.transpiler.AssemblerTranspiler;
import lucky.transpiler.Transpiler;

public class AssemblerTranspilerTest {
    public static void main(String[] args) throws Exception {
        String source = "num a = 3; num b = 5; num c = a + b; bark c; wap (c > 0) { c = c - 1; } bark c; bark a * b;";
        Program program = new Parser(new Lexer(source).tokenize()).parse();
        Transpiler transpiler = new AssemblerTranspiler();
        String assembly = transpiler.generate(program);
        if (!assembly.contains("main") || !assembly.contains("jmp")) throw new AssertionError("Missing control flow");
        Path dir = Files.createTempDirectory("lucky-assembly-test-");
        Path file = dir.resolve("program.s");
        Path executable = dir.resolve("program.exe");
        try {
            Files.writeString(file, assembly);
            run(List.of("gcc", file.toString(), "-o", executable.toString()), null);
            run(List.of(executable.toString()), "8\n0\n15");
            Path input = dir.resolve("program.lky");
            Path output = dir.resolve("output.s");
            Files.writeString(input, source);
            String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            String classes = Path.of(System.getProperty("java.class.path")).toAbsolutePath().toString();
            run(List.of(java, "-cp", classes, "lucky.Transpile", "--target=asm", input.toString(), output.toString()), null);
            if (!Files.readString(output).contains("main")) throw new AssertionError("No assembly output");
            Files.delete(output);
            Files.delete(input);
        } finally {
            Files.deleteIfExists(executable);
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
        System.out.println("Assembler transpiler tests passed.");
    }

    private static void run(List<String> args, String expected) throws Exception {
        Process process = new ProcessBuilder(args).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n").trim();
        if (process.waitFor() != 0 || (expected != null && !expected.equals(output)))
            throw new AssertionError("Command failed: " + output);
    }
}
