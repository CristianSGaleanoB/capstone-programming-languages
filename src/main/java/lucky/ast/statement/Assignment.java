package lucky.ast.statement;

import lucky.ast.expression.Expression;

/** Represents an assignment to an existing variable. */
public record Assignment(String name, Expression value) implements Statement {}
