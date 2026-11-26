package lucky.ast.statement;

import lucky.ast.expression.Expression;

import java.util.List;
/** Represents a conditional block. */
public record IfStatement(Expression condition, List<Statement> body) implements Statement {
    public IfStatement { body = List.copyOf(body); }
}
