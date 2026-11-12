import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

public class LuckyTest {
    public static void main(String[] args) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream original = System.out;
        try (PrintStream capture = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capture);
            Lucky.main(new String[0]);
        } finally {
            System.setOut(original);
        }
        String expected = "Lucky interpreter is not implemented yet." + System.lineSeparator();
        if (!expected.equals(output.toString(StandardCharsets.UTF_8))) {
            throw new AssertionError("Unexpected startup message: " + output);
        }
        System.out.println("Startup test passed.");
    }
}
