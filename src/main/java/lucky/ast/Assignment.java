package lucky.ast;

public record Assignment(String name, Expression value) implements Statement {}
