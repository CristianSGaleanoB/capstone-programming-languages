package lucky.lexer;

/** Lists the token types recognized by the Lucky lexer. */
public enum TokenType {
    // Keywords
    NUM, BARK, IF, WAP,
    // Names and literals
    IDENTIFIER, NUMBER,
    // Operators
    EQUALS, PLUS, MINUS, STAR, EQUAL_EQUAL, LESS, GREATER,
    // Punctuation
    SEMICOLON, LEFT_PAREN, RIGHT_PAREN, LEFT_BRACE, RIGHT_BRACE
}
