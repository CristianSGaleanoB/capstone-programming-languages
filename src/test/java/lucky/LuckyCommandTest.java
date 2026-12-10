package lucky;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Checks the lucky.Lucky command: output, trace and usage error. */
public class LuckyCommandTest {
    public static void main(String[] args) throws Exception {
        Path program = Files.createTempFile("lucky-test-", ".lky");
        try {
            Files.writeString(program, "num luckyAge = 7 * 2; bark luckyAge;");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ByteArrayOutputStream errors = new ByteArrayOutputStream();
            try (PrintStream out = new PrintStream(output, true, StandardCharsets.UTF_8);
                 PrintStream err = new PrintStream(errors, true, StandardCharsets.UTF_8)) {
                int result = Lucky.run(new String[] {program.toString()}, out, err);
                if (result != 0 || !output.toString(StandardCharsets.UTF_8).equals("14" + System.lineSeparator())
                    || !errors.toString(StandardCharsets.UTF_8).contains("luckyAge=14")) {
                    throw new AssertionError("Unexpected execution result");
                }
                if (Lucky.run(new String[0], out, err) != 1) throw new AssertionError("Missing file should fail");
            }
        } finally { Files.deleteIfExists(program); }
        System.out.println("Command tests passed.");
    }
}
