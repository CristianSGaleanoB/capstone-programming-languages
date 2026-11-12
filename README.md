# Lucky

Lucky is a small programming language interpreted in Java. Its name honors Lucky, the author's dog.

## Requirements

- JDK 17 or later, with `java` and `javac` available on the command line.
- PowerShell to run the current test script.

## Compile and test

From the project root:

```powershell
powershell -NoProfile -File scripts/test.ps1
```

The script compiles the interpreter and runs the tests. Generated files in `build` are ignored by Git.

## Run a program

After compiling, run:

```powershell
java -cp build/classes lucky.Lucky examples/lucky.lky
```

Program output goes to standard output. The execution trace goes to standard error. The example calculates Lucky's age as `7 * 2`, then prints the numbers from 14 down to 1.

## Supported language

Declarations use `num`, output uses `bark`, and `wap` repeats while a comparison is true. The interpreter also supports assignment, `if`, integer `+`, `-`, `*`, and comparisons `>`, `<`, `==`. Blocks use braces and simple statements end with semicolons. Conditions require parentheses. Multiplication takes precedence over addition and subtraction.

Values use Java 32-bit signed integers and arithmetic overflow produces an error. Integer literals cannot exceed 2147483647, including the magnitude after a unary minus. Variables use one program-wide scope, including declarations inside blocks. Duplicate declarations and undefined variables produce errors. Text, decimals, division, functions, arrays, `else`, and grouping parentheses in arithmetic expressions are not supported. A loop can run forever if its condition never becomes false.

This repository currently implements the interpreter only. Transpilation, WebAssembly, and compiler optimization are future capstone stages.

## Project structure

- `src/main/java/lucky/lexer`: tokens and lexical analysis.
- `src/main/java/lucky/ast`: program representation.
- `src/main/java/lucky/ast/statement`: declarations and other statements.
- `src/main/java/lucky/ast/expression`: numbers, variables, and operations.
- `src/main/java/lucky/parser`: syntax analysis and AST construction.
- `src/main/java/lucky/runtime`: program execution and tracing.
- `src/test/java/lucky`: automated tests.
- `examples`: Lucky programs.
