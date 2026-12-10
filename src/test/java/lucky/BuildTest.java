package lucky;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import lucky.lexer.Lexer;
import lucky.parser.Parser;
import lucky.runtime.Interpreter;

/** Runs the build tool (scripts/build.mjs) and the local server (scripts/serve.mjs) as the evaluator would. */
public class BuildTest {
    private static final byte[] MAGIC = {0x00, 0x61, 0x73, 0x6D, 0x01, 0x00, 0x00, 0x00}; // "\0asm" followed by version 1

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("lucky-build-test-");
        try {
            testFullBuild(dir.resolve("dist"));
            testRebuild(dir.resolve("dist"));
            testServer(dir.resolve("dist").resolve("web"));
            testRefusesForeignFolder(dir.resolve("other"));
            testFailingProgram(dir);
        } finally {
            delete(dir);
        }
        System.out.println("Build tool tests passed.");
    }

    private static void testFullBuild(Path out) throws Exception {
        Result result = build("all", "--program=examples/lucky.lky", "--out=" + out);
        require(result.exitCode() == 0, "Build failed: " + result);

        List<String> expected = new ArrayList<>();
        new Interpreter(expected::add, line -> {})
            .execute(new Parser(new Lexer(Files.readString(Path.of("examples/lucky.lky"))).tokenize()).parse());
        require(Files.readAllLines(out.resolve("interpreter/output.txt")).equals(expected), "Wrong interpreter output");
        require(Files.readString(out.resolve("interpreter/trace.txt")).contains("[trace]"), "Trace missing");
        require(Files.readString(out.resolve("c/lucky.c")).contains("lucky_mul(7, 2)"), "C missing");
        require(Files.readString(out.resolve("c/lucky-optimized.c")).contains("lucky_declare(0, 14)"), "Optimized C missing");
        require(Files.readString(out.resolve("assembly/lucky.s")).contains(".intel_syntax noprefix"), "Assembly missing");
        require(Files.readString(out.resolve("web/program.wat")).startsWith("(module"), "WAT missing");
        require(Arrays.equals(Arrays.copyOf(Files.readAllBytes(out.resolve("web/program.wasm")), 8), MAGIC), "wasm missing");
        require(Files.readString(out.resolve("web/index.html")).contains("program.wasm"), "Page missing");
        require(Files.exists(out.resolve("web/lucky-host.js")), "Host missing");
        require(result.output().contains("WebAssembly output matches the interpreter"), "No comparison shown: " + result);
    }

    /** A second build cleans the previous result: stale files must disappear. */
    private static void testRebuild(Path out) throws Exception {
        Path stale = out.resolve("c/old.c");
        Files.writeString(stale, "stale");
        Result result = build("all", "--program=examples/lucky.lky", "--out=" + out);
        require(result.exitCode() == 0 && !Files.exists(stale), "Rebuild did not clean the output: " + result);
    }

    private static void testServer(Path web) throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) { port = socket.getLocalPort(); }
        ProcessBuilder builder = new ProcessBuilder("node", "scripts/serve.mjs", web.toString(), String.valueOf(port));
        Process server = builder.redirectErrorStream(true).start();
        try {
            String ready = new BufferedReader(new InputStreamReader(server.getInputStream(), StandardCharsets.UTF_8)).readLine();
            require(ready != null && ready.contains("http://localhost:" + port), "Server did not start: " + ready);
            HttpClient client = HttpClient.newHttpClient();
            HttpResponse<String> page = get(client, port, "/");
            require(page.statusCode() == 200 && page.body().contains("Lucky in the browser"), "Page not served");
            HttpResponse<String> wasm = get(client, port, "/program.wasm");
            require(wasm.statusCode() == 200
                && wasm.headers().firstValue("Content-Type").orElse("").equals("application/wasm"), "Wrong wasm type");
            HttpResponse<String> host = get(client, port, "/lucky-host.js");
            require(host.headers().firstValue("Content-Type").orElse("").startsWith("text/javascript"), "Wrong js type");
            require(get(client, port, "/%2e%2e/%2e%2e/package.json").statusCode() == 404, "Server left its folder");
        } finally {
            server.destroy();
            server.waitFor();
        }
    }

    private static HttpResponse<String> get(HttpClient client, int port, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /** The build deletes its output folder, so it must never delete a folder it did not create. */
    private static void testRefusesForeignFolder(Path other) throws Exception {
        Files.createDirectories(other);
        Path keep = other.resolve("notes.txt");
        Files.writeString(keep, "keep me");
        Result result = build("all", "--program=examples/lucky.lky", "--out=" + other);
        require(result.exitCode() == 1 && Files.exists(keep) && result.output().contains("not created by the Lucky build"),
            "Foreign folder was not protected: " + result);
    }

    private static void testFailingProgram(Path dir) throws Exception {
        Path program = dir.resolve("broken.lky");
        Files.writeString(program, "bark missing;");
        Result result = build("all", "--program=" + program, "--out=" + dir.resolve("broken-dist"));
        require(result.exitCode() == 1 && result.output().contains("Error: Undefined variable"), "Failure not reported: " + result);
        Result unknown = build("nope");
        require(unknown.exitCode() == 1 && unknown.output().contains("Usage:"), "Unknown step accepted: " + unknown);
    }

    private static Result build(String... options) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of("node", "scripts/build.mjs"));
        command.addAll(List.of(options));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Result(process.waitFor(), output);
    }

    private static void delete(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (Stream<Path> paths = Files.walk(dir)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record Result(int exitCode, String output) {}
}
