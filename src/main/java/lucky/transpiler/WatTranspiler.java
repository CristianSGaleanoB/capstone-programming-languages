package lucky.transpiler;

import lucky.ast.Program;

/** Generates WebAssembly text (WAT), the readable form of a WebAssembly module. */
public class WatTranspiler implements Transpiler {
    @Override
    public String targetName() {
        return "WebAssembly text";
    }

    @Override
    public String generate(Program program) {
        return WasmModule.compile(program).text();
    }
}
