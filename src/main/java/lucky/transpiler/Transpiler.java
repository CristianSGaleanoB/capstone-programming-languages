package lucky.transpiler;

import lucky.ast.Program;

/** Generates target-language source code from a Lucky program. */
public interface Transpiler {
    String generate(Program program);
}
