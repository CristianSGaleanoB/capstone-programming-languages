package lucky.ast.statement;

import lucky.ast.expression.Expression;

import java.util.List;
/** Represents a loop with a condition and a body. */
public record Wap(Expression condition, List<Statement> body) implements Statement {
    public Wap { body = List.copyOf(body); }
}
