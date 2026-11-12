package lucky.ast.statement;

import lucky.ast.expression.Expression;

public record Declaration(String name, Expression initializer) implements Statement {}
