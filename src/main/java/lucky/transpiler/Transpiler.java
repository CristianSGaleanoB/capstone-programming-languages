package lucky.transpiler;

import java.nio.charset.StandardCharsets;
import lucky.ast.Program;

/** Contract for every target: receive a Lucky program and produce code for that target. */
public interface Transpiler {
    /** Name of the generated language, used in command messages. */
    String targetName();

    /** Readable code for the target. */
    String generate(Program program);

    /** Bytes written to the output file. Text targets write their code as UTF-8; binary targets override this. */
    default byte[] bytes(Program program) {
        return generate(program).getBytes(StandardCharsets.UTF_8);
    }
}
