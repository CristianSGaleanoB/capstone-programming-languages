# Lucky

Lucky is a small programming language interpreted in Java. Its name honors Lucky, the author's dog.

## Requirements

- JDK 17 or later, with `java` and `javac` available on the command line.
- PowerShell to run the current test script.
- GCC on `PATH` to compile generated C, assemble the generated assembly, and run the integration tests.

## Compile and test

From the project root:

```powershell
powershell -NoProfile -File scripts/test.ps1
```

The script compiles the project and runs the tests. If GCC is unavailable, it reports that the C integration tests were skipped. Generated files in `build` are ignored by Git.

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

Every target implements the `Transpiler` interface: it receives the Lucky AST and returns source text. `lucky.Transpile` picks one with `--target=c` (default) or `--target=asm`. A new target implements the interface and is added to the `TARGETS` map.

`AssemblerTranspiler` writes the assembly directly from the AST, for x86-64 Windows, in GNU assembler Intel syntax. GCC is only used to assemble and link the result.

```powershell
java -cp build/classes lucky.Transpile --target=asm examples/midterm.lky build/midterm.s
gcc build/midterm.s -o build/midterm.exe
./build/midterm.exe
```

The example adapts the assignment to Lucky's existing `num` and `wap` keywords. `bark c;` is added to observe the final value, zero. The assembly keeps the same runtime checks as the C target: integer overflow, undefined variable, and duplicate declaration. It was only tried on Windows and does not run on other calling conventions. `--target` must be written before `--optimize`.

The interpreter, transpiler, and constant folding are implemented. WebAssembly and a full build pipeline remain future capstone stages.

## Project structure

- `src/main/java/lucky/lexer`: tokens and lexical analysis.
- `src/main/java/lucky/ast`: program representation.
- `src/main/java/lucky/ast/statement`: declarations and other statements.
- `src/main/java/lucky/ast/expression`: numbers, variables, and operations.
- `src/main/java/lucky/parser`: syntax analysis and AST construction.
- `src/main/java/lucky/runtime`: program execution and tracing.
- `src/main/java/lucky/transpiler`: the `Transpiler` contract and the C and assembly targets.
- `src/main/java/lucky/optimizer`: safe constant folding on the AST.
- `src/test/java/lucky`: automated tests.
- `examples`: Lucky programs.
