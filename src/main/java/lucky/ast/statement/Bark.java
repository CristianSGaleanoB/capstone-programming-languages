package lucky.ast.statement;

import lucky.ast.expression.Expression;

/** Represents "bark value;", which prints an integer on its own line. */
public record Bark(Expression value) implements Statement {}
