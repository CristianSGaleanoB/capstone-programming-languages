package lucky.ast.statement;

import lucky.ast.expression.Expression;

public record Assignment(String name, Expression value) implements Statement {}
