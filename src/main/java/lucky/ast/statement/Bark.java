package lucky.ast.statement;

import lucky.ast.expression.Expression;

/** Represents a Lucky output statement. */
public record Bark(Expression value) implements Statement {}
