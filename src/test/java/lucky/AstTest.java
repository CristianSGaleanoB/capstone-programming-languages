package lucky;

import lucky.ast.expression.*;
import lucky.ast.statement.*;

/** Checks that the AST records keep what the parser stores. */
public class AstTest {
    public static void main(String[] args) {
        Declaration declaration = new Declaration(
            "luckyAge",
            new MultiplyExpression(new NumberExpression(7), new NumberExpression(2))
        );

        if (!declaration.name().equals("luckyAge")) {
            throw new AssertionError("The declaration should retain its name.");
        }
        if (!(declaration.initializer() instanceof MultiplyExpression multiplication)
            || !multiplication.left().equals(new NumberExpression(7))
            || !multiplication.right().equals(new NumberExpression(2))) {
            throw new AssertionError("The initializer should represent 7 * 2.");
        }
        System.out.println("AST test passed.");
    }
}
