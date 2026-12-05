package lucky.ast.statement;

import lucky.ast.expression.Expression;

/** Represents "num name = value;". Declaring the same name twice is a runtime error. */
public record Declaration(String name, Expression initializer) implements Statement {}
