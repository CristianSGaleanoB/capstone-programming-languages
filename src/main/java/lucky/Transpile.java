package lucky;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import lucky.ast.Program;
import lucky.lexer.Lexer;
import lucky.optimizer.ConstantFolder;
import lucky.parser.Parser;
import lucky.transpiler.CTranspiler;
import lucky.transpiler.AssemblerTranspiler;
import lucky.transpiler.Transpiler;

/** Converts a Lucky file to C or x86-64 assembly, optionally folding constant expressions. */
public class Transpile {
    public static void main(String[] args) {
        int status = run(args, System.out, System.err);
        if (status != 0) System.exit(status);
    }

    public static int run(String[] args, PrintStream output, PrintStream errors) {
        boolean assembly = args.length > 0 && args[0].equals("--target=asm");
        if (assembly) args = Arrays.copyOfRange(args, 1, args.length);
        boolean optimize = args.length == 3 && args[0].equals("--optimize");
        if ((!optimize && args.length != 2) || (args.length > 0 && args[0].startsWith("--") && !optimize)
            || (!optimize && args.length == 2 && args[1].equals("--optimize"))) {
            errors.println("Usage: java lucky.Transpile [--target=asm] [--optimize] <program.lky> <output>");
            return 1;
        }
        int offset = optimize ? 1 : 0;
        try {
            Path input = Path.of(args[offset]).toAbsolutePath().normalize();
            Path target = Path.of(args[offset + 1]).toAbsolutePath().normalize();
            if (input.equals(target) || (Files.exists(target) && Files.isSameFile(input, target))) {
                throw new IllegalArgumentException("Input and output must be different files");
            }
            Program program = new Parser(new Lexer(Files.readString(input)).tokenize()).parse();
            if (optimize) program = new ConstantFolder().optimize(program);
            Transpiler transpiler = assembly ? new AssemblerTranspiler() : new CTranspiler();
            String generated = transpiler.generate(program);
            Files.writeString(target, generated);
            output.println("Generated " + (assembly ? "assembly" : "C") + ": " + target);
            return 0;
        } catch (IOException | IllegalArgumentException e) {
            errors.println("Error: " + e.getMessage());
            return 1;
        }
    }
}
