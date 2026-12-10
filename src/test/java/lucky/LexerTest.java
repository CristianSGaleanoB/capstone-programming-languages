package lucky;

import lucky.lexer.*;

import java.util.List;

/** Checks tokenization and the error for an unknown character. */
public class LexerTest {
    public static void main(String[] args) {
        List<Token> expected = List.of(
            new Token(TokenType.NUM, "num"),
            new Token(TokenType.IDENTIFIER, "luckyAge"),
            new Token(TokenType.EQUALS, "="),
            new Token(TokenType.NUMBER, "7"),
            new Token(TokenType.STAR, "*"),
            new Token(TokenType.NUMBER, "2"),
            new Token(TokenType.SEMICOLON, ";")
        );
        List<Token> actual = new Lexer("num luckyAge = 7 * 2;").tokenize();
        if (!expected.equals(actual)) {
            throw new AssertionError("Unexpected tokens: " + actual);
        }

        try {
            new Lexer("num age = 2 @ 7;").tokenize();
            throw new AssertionError("Expected an error for an unknown character.");
        } catch (IllegalArgumentException error) {
            if (!error.getMessage().contains("@")) {
                throw new AssertionError("Error should identify the unknown character.");
            }
        }
        System.out.println("Lexer tests passed.");
    }
}
