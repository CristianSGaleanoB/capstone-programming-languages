package lucky.transpiler;

import lucky.ast.Program;

/**
 * Generates a binary .wasm module that a browser can run.
 * Its readable form is the same WAT that WatTranspiler produces.
 */
public class WasmTranspiler implements Transpiler {
    @Override
    public String targetName() {
        return "WebAssembly binary";
    }

    @Override
    public String generate(Program program) {
        return WasmModule.compile(program).text();
    }

    @Override
    public byte[] bytes(Program program) {
        return WasmModule.compile(program).binary();
    }
}
