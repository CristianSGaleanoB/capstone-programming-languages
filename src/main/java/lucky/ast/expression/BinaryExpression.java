package lucky.ast.expression;

import lucky.lexer.TokenType;

/** Represents a binary arithmetic operation or comparison. */
public record BinaryExpression(Expression left, TokenType operator, Expression right) implements Expression {}
