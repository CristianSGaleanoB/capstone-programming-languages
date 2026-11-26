package lucky.lexer;

/** Stores a token type and its original source text. */
public record Token(TokenType type, String text) {}
