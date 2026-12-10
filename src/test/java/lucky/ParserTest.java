package lucky;

import java.util.List;
import lucky.ast.statement.Declaration;
import lucky.ast.expression.MultiplyExpression;
import lucky.ast.expression.NumberExpression;
import lucky.ast.Program;
import lucky.lexer.Lexer;
import lucky.parser.Parser;

/** Checks the AST built for a declaration and the missing-semicolon error. */
public class ParserTest {
    public static void main(String[] args) {
        Program actual = new Parser(new Lexer("num luckyAge = 7 * 2;").tokenize()).parse();
        Program expected = new Program(List.of(new Declaration("luckyAge",
            new MultiplyExpression(new NumberExpression(7), new NumberExpression(2)))));
        if (!expected.equals(actual)) throw new AssertionError("Unexpected AST: " + actual);
        try {
            new Parser(new Lexer("num luckyAge = 7 * 2").tokenize()).parse();
            throw new AssertionError("Missing semicolon should fail.");
        } catch (IllegalArgumentException error) {
            if (!error.getMessage().contains("SEMICOLON")) throw new AssertionError(error);
        }
        System.out.println("Parser tests passed.");
    }
}
