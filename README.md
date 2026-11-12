# Lucky

Lucky is a small programming language being designed and implemented in Java. The interpreter is not implemented yet.

## Requirements

- JDK 17 or later, with `java` and `javac` available on the command line.
- PowerShell to run the current test script.

## Run the startup test

From the project root:

```powershell
powershell -NoProfile -File scripts/test.ps1
```

The script compiles the entry point and its startup test into `build/classes`, then runs the test. The `build` directory is generated locally and ignored by Git. This is a dependency-free starting point; further tests and language features will be added as they are developed.
