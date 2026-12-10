package lucky;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import lucky.ast.Program;
import lucky.lexer.Lexer;
import lucky.optimizer.ConstantFolder;
import lucky.parser.Parser;
import lucky.transpiler.CTranspiler;
import lucky.transpiler.AssemblerTranspiler;
import lucky.transpiler.Transpiler;
import lucky.transpiler.WasmTranspiler;
import lucky.transpiler.WatTranspiler;

/** Converts a Lucky file to one of the available targets, optionally folding constant expressions. */
public class Transpile {
    private static final String TARGET_OPTION = "--target=";
    private static final String DEFAULT_TARGET = "c";

    /** A new target only needs to implement Transpiler and be added here; the usage text is built from this map. */
    private static final Map<String, Transpiler> TARGETS = new LinkedHashMap<>();

    static {
        TARGETS.put("c", new CTranspiler());
        TARGETS.put("asm", new AssemblerTranspiler());
        TARGETS.put("wat", new WatTranspiler());
        TARGETS.put("wasm", new WasmTranspiler());
    }

    public static void main(String[] args) {
        int exitCode = run(args, System.out, System.err);
        if (exitCode != 0) System.exit(exitCode);
    }

    public static int run(String[] args, PrintStream output, PrintStream errors) {
        Transpiler transpiler = TARGETS.get(DEFAULT_TARGET);
        if (args.length > 0 && args[0].startsWith(TARGET_OPTION)) {
            transpiler = TARGETS.get(args[0].substring(TARGET_OPTION.length()));
            args = Arrays.copyOfRange(args, 1, args.length);
        }
        boolean optimize = args.length == 3 && args[0].equals("--optimize");
        // Without --optimize there must be exactly two file names; "--optimize" alone is never an output name.
        boolean plainFiles = args.length == 2 && !args[0].startsWith("--") && !args[1].equals("--optimize");
        if (transpiler == null || !(optimize || plainFiles)) {
            errors.println("Usage: java lucky.Transpile [" + TARGET_OPTION + String.join("|", TARGETS.keySet())
                + "] [--optimize] <program.lky> <output>");
            return 1;
        }
        int offset = optimize ? 1 : 0;
        try {
            Path inputFile = Path.of(args[offset]).toAbsolutePath().normalize();
            Path outputFile = Path.of(args[offset + 1]).toAbsolutePath().normalize();
            if (inputFile.equals(outputFile) || (Files.exists(outputFile) && Files.isSameFile(inputFile, outputFile))) {
                throw new IllegalArgumentException("Input and output must be different files");
            }
            Program program = new Parser(new Lexer(Files.readString(inputFile)).tokenize()).parse();
            if (optimize) program = new ConstantFolder().optimize(program);
            Files.write(outputFile, transpiler.bytes(program));
            output.println("Generated " + transpiler.targetName() + ": " + outputFile);
            return 0;
        } catch (IOException | IllegalArgumentException e) {
            errors.println("Error: " + e.getMessage());
            return 1;
        }
    }
}
