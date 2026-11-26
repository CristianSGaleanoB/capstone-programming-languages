package lucky.ast.expression;

/** Represents multiplication of two expressions. */
public record MultiplyExpression(Expression left, Expression right) implements Expression {}
