package oap.tools.maven.deptree.processors.helpers;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

import static java.nio.charset.StandardCharsets.UTF_8;

public class GitHelper {
    private static final BiConsumer<Process, String> messagePrinter = (process, message) -> {
        if (message == null) return;
        String text = new BufferedReader(new InputStreamReader(process.getInputStream(), UTF_8))
                .lines()
                .collect(Collectors.joining("\n"));
        System.out.println(message + text);
    };
    private static final Set<String> protectedBranches = new HashSet<>();
    private final RuntimeProcessExecutor executor;

    static {
        protectedBranches.add("master");
        protectedBranches.add("dev");
        protectedBranches.add("develop");
    }

    public GitHelper() {
        this(new RuntimeProcessExecutor());
    }
    public GitHelper(RuntimeProcessExecutor executor) {
        this.executor = executor;
    }

    public void runGitFetch(Path path) throws IOException {
        File directory = path.toFile();
        executor.runProcess(
                new String[]{"git", "fetch", "-p"},
                directory,
                messagePrinter,
                "GIT FETCH " + "\n" + directory + "\n");
    }

    public void runGitCheckoutBranch(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        File directory = path.toFile();
        executor.runProcess(
                new String[]{"git", "checkout", branchName, "-f"},
                directory,
                messagePrinter,
                "GIT CHECKOUT " + branchName + "\n" + path + "\n");
    }

    public void runGitBranch(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        File directory = path.toFile();
        executor.runProcess(
                new String[]{"git", branchName},
                directory,
                messagePrinter,
                "GIT BRANCH " + branchName + "\n" + path + "\n");
    }

    public void runGitDeleteBranch(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        if (protectedBranches.contains(branchName)) {
            System.out.println("Branch " + branchName + " is protected!");
            return;
        }
        File directory = path.toFile();
        executor.runProcess(
                new String[]{"git", "branch", "-D", branchName},
                directory,
                messagePrinter,
                "GIT DELETE BRANCH " + branchName + "\n" + path + "\n");
    }

    public void runGitCreateBranch(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        File directory = path.toFile();
        executor.runProcess(
                new String[]{"git", "checkout", "-b", branchName},
                directory,
                messagePrinter,
                "GIT CREATE BRANCH " + branchName + "\n" + path + "\n");
    }

    public void runGitCommit(Path path, String message) throws IOException {
        Objects.requireNonNull(message);
        File directory = path.toFile();
        executor.runProcess(
                new String[]{"git", "commit", "-a", "-m", message},
                directory,
                messagePrinter,
                "GIT COMMIT " + "\n" + path + "\n");
    }

    public void runGitPush(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        File directory = path.toFile();
        executor.runProcess(
                new String[]{"git", "push", "-u", "origin", branchName},
                directory,
                messagePrinter,
                "GIT PUSH " + branchName + "\n" + path + "\n");
    }
}
