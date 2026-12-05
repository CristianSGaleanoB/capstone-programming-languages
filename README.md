# Lucky

Lucky is a small programming language with a Java toolchain: an interpreter with a trace, constant folding, C, x86-64 assembly, and WebAssembly targets, and an npm build. Its name honors Lucky, the author's dog.

## Requirements

- JDK 17 or later, with `java` and `javac` available on the command line.
- PowerShell to run the test script.
- GCC on `PATH` to compile generated C, assemble the generated assembly, and run the integration tests.
- Node.js on `PATH` to run the WebAssembly tests. Any browser with WebAssembly support to run the `.wasm` page.

## Compile and test

From the project root:

```powershell
powershell -NoProfile -File scripts/test.ps1
```

The script compiles the project and runs the tests. If Node.js or GCC is unavailable, it reports which tests were skipped. Generated files in `build` and `dist` are ignored by Git.

## Interpret a program

After compiling, run:

```powershell
java -cp build/classes lucky.Lucky examples/lucky.lky
```

Program output goes to standard output. The execution trace goes to standard error. The example calculates Lucky's age as `7 * 2`, then prints the numbers from 14 down to 1.

## Supported language

Declarations use `num`, output uses `bark`, and `wap` repeats while a comparison is true. The interpreter also supports assignment, `if`, integer `+`, `-`, `*`, and comparisons `>`, `<`, `==`. Blocks use braces and simple statements end with semicolons. Conditions require parentheses. Multiplication takes precedence over addition and subtraction.

Values use Java 32-bit signed integers and arithmetic overflow produces an error. Integer literals cannot exceed 2147483647, including the magnitude after a unary minus. Variables use one program-wide scope, including declarations inside blocks. Duplicate declarations and undefined variables produce errors. Text, decimals, division, functions, arrays, `else`, and grouping parentheses in arithmetic expressions are not supported. A loop can run forever if its condition never becomes false.

## Transpile to C and optimize

After compiling, generate and execute C from the same Lucky input:

```powershell
java -cp build/classes lucky.Transpile examples/lucky.lky build/lucky.c
gcc -std=c11 -Wall -Wextra -Werror build/lucky.c -o build/lucky.exe
./build/lucky.exe
```

Generate the optimized version by adding `--optimize`:

```powershell
java -cp build/classes lucky.Transpile --optimize examples/lucky.lky build/lucky-optimized.c
gcc -std=c11 -Wall -Wextra -Werror build/lucky-optimized.c -o build/lucky-optimized.exe
./build/lucky-optimized.exe
```

The optimization folds arithmetic expressions containing only literals when the result fits a 32-bit signed integer. For example, `7 * 2` becomes `14`. Overflowing operations are left intact so they still fail at execution. The generated C uses checked arithmetic and a variable table to match Lucky's global environment. Generated error messages are shorter than the interpreter's; if several errors are possible, their reporting order may differ because C argument evaluation order is unspecified and the generated code evaluates an assignment value before checking its target. Lucky currently has no interactive input instruction; the input is the `.lky` source file.

## Generate x86-64 assembly

Every target implements the `Transpiler` interface: it receives the Lucky AST and returns its code with `generate`; binary targets also override `bytes`. `lucky.Transpile` picks one with `--target=c` (default), `--target=asm`, `--target=wat`, or `--target=wasm`. A new target implements the interface and is added to the `TARGETS` map.

`AssemblerTranspiler` writes the assembly directly from the AST, for x86-64 Windows, in GNU assembler Intel syntax. GCC is only used to assemble and link the result.

```powershell
java -cp build/classes lucky.Transpile --target=asm examples/midterm.lky build/midterm.s
gcc build/midterm.s -o build/midterm.exe
./build/midterm.exe
```

The example adapts the assignment to Lucky's existing `num` and `wap` keywords. `bark c;` is added to observe the final value, zero. The assembly keeps the same runtime checks as the C target: integer overflow, undefined variable, and duplicate declaration. It was only tried on Windows and does not run on other calling conventions. `--target` must be written before `--optimize`.

## Generate WebAssembly and run it in the browser

`--target=wat` writes WebAssembly text (WAT), the readable form. `--target=wasm` writes the binary module the browser runs. Both come from the same instructions, generated directly from the AST by `WasmModule`, so the WAT always describes the `.wasm` file.

```powershell
java -cp build/classes lucky.Transpile --target=wat examples/lucky.lky build/lucky.wat
java -cp build/classes lucky.Transpile --target=wasm examples/lucky.lky build/lucky.wasm
node scripts/run-wasm.mjs build/lucky.wasm
```

To run it in a browser, serve the project folder and open the page:

```powershell
jwebserver -d "$PWD" -p 8000
```

Then open `http://localhost:8000/web/?wasm=../build/lucky.wasm`. Without the parameter, the page loads `program.wasm` from its own folder, which is where the build tool puts it. `jwebserver` comes with JDK 18 or later; any static server works. Opening `index.html` directly as a file does not work because browsers block `fetch` and modules from `file://`.

WebAssembly cannot print by itself. The module imports two functions from JavaScript (`web/lucky-host.js`): `bark` receives each printed value, and `error` receives an error code and stops the program. Lucky variables are WebAssembly locals, which start at 0. Arithmetic runs on 64 bits and is checked before going back to 32 bits, so overflow, undefined variables, and duplicate declarations stop the program with the same messages as the other targets.

## Build everything with one command

The build tool runs every stage and organizes the results in `dist/`. It needs Java and Node.js, and no npm packages.

```powershell
npm run build
npm run serve
```

Then open `http://localhost:8000/`. `npm run build` compiles the Java code, runs the interpreter, generates C, optimized C, assembly, WAT, and `.wasm`, runs the `.wasm` with Node.js, checks that its output matches the interpreter, and copies the browser page. Another program can be built with `npm run build -- --program=examples/midterm.lky`.

```text
dist/
  interpreter/   output.txt, trace.txt
  c/             lucky.c, lucky-optimized.c
  assembly/      lucky.s
  web/           index.html, lucky-host.js, program.wasm, program.wat
```

Each stage also has its own script: `npm run compile`, `interpret`, `transpile`, `wasm`, and `web`. They are defined in `package.json` and implemented in `scripts/build.mjs`. A build deletes the previous `dist/` first, but only if the build created it. `npm test` runs the test script.

The interpreter, transpilers, constant folding, WebAssembly target, and build tool are implemented. The final reflection remains.

## Project structure

The Java packages follow the pipeline, in the order a program goes through them:

- `src/main/java/lucky/lexer`: tokens and lexical analysis.
- `src/main/java/lucky/parser`: syntax analysis and AST construction.
- `src/main/java/lucky/ast`: program representation; `statement` and `expression` hold the node types.
- `src/main/java/lucky/runtime`: program execution and tracing.
- `src/main/java/lucky/optimizer`: safe constant folding on the AST.
- `src/main/java/lucky/transpiler`: the `Transpiler` contract and the C, assembly, and WebAssembly targets.
- `src/main/java/lucky/Lucky.java` and `Transpile.java`: the two commands.
- `src/test/java/lucky`: one test class per stage.
- `examples`: Lucky programs.
- `web`: browser page and JavaScript host for the generated `.wasm`. Its `package.json` marks `lucky-host.js` as an ES module for Node.js.
- `scripts`: test script, build tool, local server, and the Node.js runner for `.wasm` files.
- `package.json`: the commands of the build flow.
- `build` and `dist`: generated, ignored by Git.
