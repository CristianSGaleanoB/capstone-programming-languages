package lucky.transpiler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lucky.ast.Program;

/** Generates x86-64 assembly through the C backend and GCC. */
public class AssemblerTranspiler implements Transpiler {
    @Override
    public String generate(Program program) {
        Path directory = null;
        try {
            directory = Files.createTempDirectory("lucky-assembly-");
            Path source = directory.resolve("program.c");
            Path assembly = directory.resolve("program.s");
            Files.writeString(source, new CTranspiler().generate(program));
            Process process = new ProcessBuilder(List.of("gcc", "-m64", "-masm=intel", "-O0", "-S", source.toString(), "-o", assembly.toString()))
                .redirectErrorStream(true).start();
            String diagnostics = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (process.waitFor() != 0) throw new IllegalArgumentException("GCC could not generate assembly: " + diagnostics);
            return Files.readString(assembly);
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to run GCC or access assembly files: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalArgumentException("Assembly generation was interrupted", e);
        } finally {
            if (directory != null) {
                try {
                    Files.deleteIfExists(directory.resolve("program.s"));
                    Files.deleteIfExists(directory.resolve("program.c"));
                    Files.deleteIfExists(directory);
                } catch (IOException ignored) { /* Temporary files may require manual cleanup. */ }
            }
        }
    }
}
