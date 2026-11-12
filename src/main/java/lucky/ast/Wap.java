package lucky.ast;

import java.util.List;
public record Wap(Expression condition, List<Statement> body) implements Statement {
    public Wap { body = List.copyOf(body); }
}
