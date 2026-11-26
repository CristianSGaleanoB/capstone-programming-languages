package lucky.ast.statement;

import lucky.ast.expression.Expression;

/** Represents an integer variable declaration. */
public record Declaration(String name, Expression initializer) implements Statement {}
