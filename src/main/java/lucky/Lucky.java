package lucky;

import lucky.ast.Program;
import lucky.lexer.Lexer;
import lucky.parser.Parser;
import lucky.runtime.Interpreter;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Runs a Lucky source file through the interpreter. */
public class Lucky {
    public static void main(String[] args) {
        int exitCode = run(args, System.out, System.err);
        if (exitCode != 0) System.exit(exitCode);
    }

    public static int run(String[] args, PrintStream output, PrintStream errors) {
        if (args.length != 1) {
            errors.println("Usage: java lucky.Lucky <program.lky>");
            return 1;
        }
        try {
            String source = Files.readString(Path.of(args[0]));
            Program program = new Parser(new Lexer(source).tokenize()).parse();
            new Interpreter(output::println, line -> errors.println("[trace] " + line)).execute(program);
            return 0;
        } catch (IOException | IllegalArgumentException e) {
            errors.println("Error: " + e.getMessage());
            return 1;
        }
    }
}
