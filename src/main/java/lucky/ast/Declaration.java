package lucky.ast;

public record Declaration(String name, Expression initializer) implements Statement {}
