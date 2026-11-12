package lucky.ast;

import lucky.ast.statement.Statement;

import java.util.List;

public record Program(List<Statement> statements) {
    public Program { statements = List.copyOf(statements); }
}
