package lucky.ast;

import java.util.List;
public record IfStatement(Expression condition, List<Statement> body) implements Statement {
    public IfStatement { body = List.copyOf(body); }
}
