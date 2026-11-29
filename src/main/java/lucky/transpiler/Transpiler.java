package lucky.transpiler;

import lucky.ast.Program;

/** Contract for every target: receive a Lucky program and return source code for that target. */
public interface Transpiler {
    /** Name of the generated language, used in command messages. */
    String targetName();

    String generate(Program program);
}
