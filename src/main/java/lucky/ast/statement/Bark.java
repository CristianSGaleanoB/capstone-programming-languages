package lucky.ast.statement;

import lucky.ast.expression.Expression;

public record Bark(Expression value) implements Statement {}
