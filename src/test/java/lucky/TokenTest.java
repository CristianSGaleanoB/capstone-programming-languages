package lucky;

import lucky.lexer.*;

/** Checks that a token keeps its type and source text. */
public class TokenTest {
    public static void main(String[] args) {
        Token token = new Token(TokenType.IDENTIFIER, "luckyAge");
        if (token.type() != TokenType.IDENTIFIER || !token.text().equals("luckyAge")) {
            throw new AssertionError("Token should retain its type and original text.");
        }
        System.out.println("Token test passed.");
    }
}
