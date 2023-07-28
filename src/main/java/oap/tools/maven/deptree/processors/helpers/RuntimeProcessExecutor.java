package oap.tools.maven.deptree.processors.helpers;

import oap.tools.maven.deptree.processors.exceptions.GitException;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.List;
import java.util.function.BiConsumer;

public class RuntimeProcessExecutor {
    public static void runProcess(String[] command, File workingDirectory, BiConsumer<Process, String> consumer, String message) throws IOException {
        if (!workingDirectory.isDirectory()) throw new GitException("Not a directory: " + workingDirectory.toString());
        Process process = null;
        try {
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .directory(workingDirectory)
                    .start();

            if (consumer == null) return;
            consumer.accept(process, message);
        } finally {
            if (process != null) process.destroy();
        }
    }

    public static List<String> readOutput(InputStream inputStream) {
        try (BufferedReader output = new BufferedReader(new InputStreamReader(inputStream))) {
            return output.lines().toList();
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }
}
