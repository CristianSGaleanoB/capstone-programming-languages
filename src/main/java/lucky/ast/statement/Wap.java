package lucky.ast.statement;

import lucky.ast.expression.Expression;

import java.util.List;
/** Represents a "wap" loop, Lucky's while: repeats the body while the condition is true. */
public record Wap(Expression condition, List<Statement> body) implements Statement {
    public Wap { body = List.copyOf(body); }
}
