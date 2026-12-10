package lucky.lexer;

import java.util.ArrayList;
import java.util.List;

/** Converts Lucky source text into tokens. */
public class Lexer {
    private final String source;

    public Lexer(String source) {
        this.source = source;
    }

    public List<Token> tokenize() {
        List<Token> tokens = new ArrayList<>();
        int position = 0;

        while (position < source.length()) {
            char current = source.charAt(position);

            if (Character.isWhitespace(current)) {
                position++;
            } else if (Character.isLetter(current) || current == '_') {
                // Unicode letters are allowed (e.g. año); the targets rename those variables.
                int start = position++;

                while (position < source.length()
                    && (Character.isLetterOrDigit(source.charAt(position))
                        || source.charAt(position) == '_')) {
                    position++;
                }

                String text = source.substring(start, position);
                TokenType type = switch (text) {
                    case "num" -> TokenType.NUM;
                    case "bark" -> TokenType.BARK;
                    case "if" -> TokenType.IF;
                    case "wap" -> TokenType.WAP;
                    default -> TokenType.IDENTIFIER;
                };
                tokens.add(new Token(type, text));

            } else if (current >= '0' && current <= '9') {
                // Only ASCII digits: Character.isDigit would also accept digits from other scripts.
                int start = position++;

                while (position < source.length()
                    && source.charAt(position) >= '0' && source.charAt(position) <= '9') {
                    position++;
                }

                tokens.add(new Token(TokenType.NUMBER, source.substring(start, position)));
                
            } else {
                // Check "==" before the single "=".
                if (current == '=' && position + 1 < source.length() && source.charAt(position + 1) == '=') {
                    tokens.add(new Token(TokenType.EQUAL_EQUAL, "=="));
                    position += 2;
                    continue;
                }
                TokenType type = switch (current) {
                    case '=' -> TokenType.EQUALS;
                    case '*' -> TokenType.STAR;
                    case ';' -> TokenType.SEMICOLON;
                    case '+' -> TokenType.PLUS;
                    case '-' -> TokenType.MINUS;
                    case '<' -> TokenType.LESS;
                    case '>' -> TokenType.GREATER;
                    case '(' -> TokenType.LEFT_PAREN;
                    case ')' -> TokenType.RIGHT_PAREN;
                    case '{' -> TokenType.LEFT_BRACE;
                    case '}' -> TokenType.RIGHT_BRACE;
                    default -> throw new IllegalArgumentException("Unexpected character: " + current);
                };
                tokens.add(new Token(type, Character.toString(current)));
                position++;
            }
        }
        return tokens;
    }
}
