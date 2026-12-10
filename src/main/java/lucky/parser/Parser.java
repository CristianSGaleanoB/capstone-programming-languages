package lucky.parser;

import lucky.ast.Program;
import lucky.ast.expression.*;
import lucky.ast.statement.*;
import lucky.lexer.Token;
import lucky.lexer.TokenType;

import java.util.ArrayList;
import java.util.List;

/** Builds a Lucky abstract syntax tree from tokens. */
public class Parser {
    private final List<Token> tokens;
    private int position;

    public Parser(List<Token> tokens) { this.tokens = List.copyOf(tokens); }

    public Program parse() {
        List<Statement> statements = new ArrayList<>();
        while (position < tokens.size()) statements.add(statement());
        return new Program(statements);
    }

    private Statement statement() {
        if (match(TokenType.NUM)) {
            String name = consume(TokenType.IDENTIFIER).text();
            consume(TokenType.EQUALS);
            Expression value = expression();
            consume(TokenType.SEMICOLON);
            return new Declaration(name, value);
        }
        if (match(TokenType.BARK)) {
            Expression value = expression();
            consume(TokenType.SEMICOLON);
            return new Bark(value);
        }
        if (match(TokenType.IF)) return new IfStatement(condition(), block());
        if (match(TokenType.WAP)) return new Wap(condition(), block());
        // Any other statement must be an assignment: name = value;
        String name = consume(TokenType.IDENTIFIER).text();
        consume(TokenType.EQUALS);
        Expression value = expression();
        consume(TokenType.SEMICOLON);
        return new Assignment(name, value);
    }

    private Expression condition() {
        consume(TokenType.LEFT_PAREN);
        Expression left = expression();
        if (!match(TokenType.LESS, TokenType.GREATER, TokenType.EQUAL_EQUAL)) {
            throw error("Expected comparison operator");
        }
        TokenType operator = tokens.get(position - 1).type();
        Expression right = expression();
        consume(TokenType.RIGHT_PAREN);
        return new BinaryExpression(left, operator, right);
    }

    private List<Statement> block() {
        consume(TokenType.LEFT_BRACE);
        List<Statement> statements = new ArrayList<>();
        while (position < tokens.size() && tokens.get(position).type() != TokenType.RIGHT_BRACE) {
            statements.add(statement());
        }
        consume(TokenType.RIGHT_BRACE);
        return statements;
    }

    private Expression expression() {
        Expression result = multiplication();
        while (match(TokenType.PLUS, TokenType.MINUS)) {
            TokenType operator = tokens.get(position - 1).type();
            result = new BinaryExpression(result, operator, multiplication());
        }
        return result;
    }

    private Expression multiplication() {
        Expression result = primary();
        while (match(TokenType.STAR)) result = new MultiplyExpression(result, primary());
        return result;
    }

    private Expression primary() {
        // Unary minus is stored as 0 - value, so every stage only handles binary subtraction.
        if (match(TokenType.MINUS)) return new BinaryExpression(new NumberExpression(0), TokenType.MINUS, primary());
        if (match(TokenType.NUMBER)) {
            try { return new NumberExpression(Integer.parseInt(tokens.get(position - 1).text())); }
            catch (NumberFormatException e) { throw error("Integer is out of range"); }
        }
        if (match(TokenType.IDENTIFIER)) return new VariableExpression(tokens.get(position - 1).text());
        throw error("Expected number or variable");
    }

    private boolean match(TokenType... types) {
        if (position < tokens.size()) for (TokenType type : types) {
            if (tokens.get(position).type() == type) { position++; return true; }
        }
        return false;
    }
    private Token consume(TokenType type) {
        if (match(type)) return tokens.get(position - 1);
        throw error("Expected " + type);
    }
    private IllegalArgumentException error(String message) {
        return new IllegalArgumentException(message + " at token " + (position + 1));
    }
}
