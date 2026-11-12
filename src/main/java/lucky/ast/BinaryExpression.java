package lucky.ast;

import lucky.lexer.TokenType;

public record BinaryExpression(Expression left, TokenType operator, Expression right) implements Expression {}
