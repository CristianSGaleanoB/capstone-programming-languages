package lucky.ast;

public record MultiplyExpression(Expression left, Expression right) implements Expression {}
