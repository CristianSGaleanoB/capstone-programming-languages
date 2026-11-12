package lucky.ast.expression;

public record MultiplyExpression(Expression left, Expression right) implements Expression {}
