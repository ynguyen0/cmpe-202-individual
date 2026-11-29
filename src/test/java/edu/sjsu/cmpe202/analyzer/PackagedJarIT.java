package edu.sjsu.cmpe202.analyzer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Runs after packaging during mvn verify, exercising the real manifest and exit codes. */
class PackagedJarIT {
    @TempDir Path temporary;

    private record Result(int status, String stdout, String stderr) { }

    private Result launch(Path cwd, String... args) throws Exception {
        Path jar = Path.of("target/analyzer.jar").toAbsolutePath();
        assertTrue(Files.isRegularFile(jar), "Package the JAR before integration tests");
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar", jar.toString()));
        command.addAll(List.of(args));
        Path stdout = Files.createTempFile(temporary, "stdout", ".txt");
        Path stderr = Files.createTempFile(temporary, "stderr", ".txt");
        Process process = new ProcessBuilder(command).directory(cwd.toFile())
                .redirectOutput(stdout.toFile()).redirectError(stderr.toFile()).start();
        try {
            assertTrue(process.waitFor(20, TimeUnit.SECONDS), "JAR did not finish within 20 seconds");
            return new Result(process.exitValue(), Files.readString(stdout), Files.readString(stderr));
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    @Test
    void jarMatchesAssignmentSampleInDefaultWorkingDirectory() throws Exception {
        Path cwd = Files.createDirectory(temporary.resolve("working directory"));
        Result result = launch(cwd, "--file", AssignmentSampleTest.input().toString());
        assertEquals(new Result(0, "", ""), result);
        AssignmentSampleTest.assertExpectedReports(cwd);
    }

    @Test
    void jarCreatesExplicitOutputDirectoryAndEmptyReports() throws Exception {
        Path input = Files.writeString(temporary.resolve("empty.txt"), "");
        Path output = temporary.resolve("nested/output with spaces");
        Result result = launch(temporary, "--file", input.toString(), "--outdir", output.toString());
        assertEquals(new Result(0, "", ""), result);
        for (String type : List.of("sensors", "devices", "access")) {
            assertEquals("{}\n", Files.readString(output.resolve(type + ".json")));
        }
    }

    @Test
    void jarReportsActualNonzeroProcessExitCodes() throws Exception {
        Result usage = launch(temporary);
        assertEquals(2, usage.status());
        assertEquals("", usage.stdout());
        assertTrue(usage.stderr().contains("Missing required --file"));
        Result missing = launch(temporary, "--file", "nonexistent.txt");
        assertEquals(1, missing.status());
        assertTrue(missing.stderr().contains("does not exist"));
        Path input = Files.writeString(temporary.resolve("input.txt"), "sensor=s reading=1");
        Path blocker = Files.writeString(temporary.resolve("blocked"), "not a directory");
        Result output = launch(temporary, "--file", input.toString(), "--outdir", blocker.toString());
        assertEquals(1, output.status());
        assertTrue(output.stderr().contains("output directory"));
    }
}
