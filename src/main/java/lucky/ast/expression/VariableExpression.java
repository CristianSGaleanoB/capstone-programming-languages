package lucky.ast.expression;

/** Represents a reference to a variable. */
public record VariableExpression(String name) implements Expression {}
