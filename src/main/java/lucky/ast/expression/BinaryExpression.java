package lucky.ast.expression;

import lucky.lexer.TokenType;

/** Represents +, - or a comparison (<, >, ==). Multiplication uses MultiplyExpression. */
public record BinaryExpression(Expression left, TokenType operator, Expression right) implements Expression {}
