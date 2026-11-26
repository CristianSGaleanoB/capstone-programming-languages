package lucky.ast;

import lucky.ast.statement.Statement;

import java.util.List;

/** Stores the ordered statements of a Lucky program. */
public record Program(List<Statement> statements) {
    public Program { statements = List.copyOf(statements); }
}
