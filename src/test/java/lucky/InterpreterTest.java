package lucky;

import lucky.lexer.Lexer;
import lucky.parser.Parser;
import lucky.runtime.Interpreter;

import java.util.ArrayList;
import java.util.List;

/** Checks interpreter output, trace and runtime errors. */
public class InterpreterTest {
    public static void main(String[] args) {
        List<String> output = new ArrayList<>();
        List<String> trace = new ArrayList<>();
        String source = "num lives = 4; num bonus = 2; num total = lives * bonus; "
            + "if (total > 0) { wap (total > 5) { bark total; total = total - 1; } } "
            + "if (total == 5) { bark total + 1; }";
        new Interpreter(output::add, trace::add).execute(new Parser(new Lexer(source).tokenize()).parse());
        if (!output.equals(List.of("8", "7", "6", "6"))) throw new AssertionError("Output: " + output);
        if (trace.stream().noneMatch(line -> line.contains("total=5"))) throw new AssertionError("Missing final state: " + trace);
        List<String> arithmetic = new ArrayList<>();
        new Interpreter(arithmetic::add, line -> {}).execute(new Parser(new Lexer(
            "num x = -2 + 3 * 4; if (x < 0) { bark x; } bark x;").tokenize()).parse());
        if (!arithmetic.equals(List.of("10"))) throw new AssertionError("Arithmetic or false condition: " + arithmetic);
        expectFailure("num x = 2", "Expected");
        expectFailure("bark missing;", "Undefined variable");
        expectFailure("num x = 1; num x = 2;", "already declared");
        expectFailure("num x = 2147483647 + 1;", "overflow");
        expectFailure("wap (1 < 2) { bark 1;", "Expected RIGHT_BRACE");
        System.out.println("Interpreter tests passed.");
    }

    private static void expectFailure(String source, String message) {
        try {
            new Interpreter(line -> {}, line -> {}).execute(new Parser(new Lexer(source).tokenize()).parse());
            throw new AssertionError("Expected failure: " + source);
        } catch (IllegalArgumentException error) {
            if (!error.getMessage().contains(message)) throw new AssertionError(error);
        }
    }
}
