package oap.tools.maven.deptree.processors.helpers;

import oap.tools.maven.deptree.processors.exceptions.GitException;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashSet;
import java.util.List;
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

    static {
        protectedBranches.add("master");
        protectedBranches.add("dev");
        protectedBranches.add("develop");
    }

    public static void walkAndRunMavenCommands(Path targetDirectory) throws IOException {
        //we need run 2 maven commands on each pom.xml file
        File directory = targetDirectory.toFile();
        if (!directory.exists() || !directory.isDirectory()) {
            throw new IOException("target path '"+targetDirectory.toUri()+"' should exist and be a directory");
        }
        System.out.println("Target directory for processing pom files: " + targetDirectory);
        Files.walkFileTree(targetDirectory, new SimpleFileVisitor<>(){
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (file.toString().endsWith(File.separator + "pom.xml")) {
                    System.out.println("Generating needed files for " + file.toString());
                    //run mvn dependency:tree > dependency.pom.txt
                    //run mvn help:effective-pom -Dverbose > effective.pom.txt
                    runMavenDependencyTree(file.toFile());
                    runMavenEffectivePom(file.toFile());
                }
                return FileVisitResult.CONTINUE;
            }

        });
    }

    private static void runMavenEffectivePom(File pomFile) throws IOException {
        File directory = pomFile.getParentFile();
        runProcess(
                new String[]{"mvn", "help:effective-pom", "-Dverbose"},
                directory,
                (process, message) -> {
                    try {
                        java.nio.file.Files.copy(
                                process.getInputStream(),
                                Path.of(directory + File.separator + "effective.pom.txt"),
                                StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                },
                null);
    }

    private static void runMavenDependencyTree(File pomFile) throws IOException {
        File directory = pomFile.getParentFile();
        runProcess(
                new String[]{"mvn", "dependency:tree"},
                directory,
                (process, message) -> {
                    try {
                        Files.copy(
                                process.getInputStream(),
                                Path.of(directory + File.separator + "dependency.pom.txt"),
                                StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                },
                null);
    }

    public static void runGitFetch(Path path) throws IOException {
        File directory = path.toFile();
        runProcess(
                new String[]{"git", "fetch", "-p"},
                directory,
                messagePrinter,
                "GIT FETCH " + "\n" + directory + "\n");
    }

    public static void runGitCheckoutBranch(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        File directory = path.toFile();
        runProcess(
                new String[]{"git", "checkout", branchName, "-f"},
                directory,
                messagePrinter,
                "GIT CHECKOUT " + branchName + "\n" + path + "\n");
    }

    public static void runGitBranch(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        File directory = path.toFile();
        runProcess(
                new String[]{"git", branchName},
                directory,
                messagePrinter,
                "GIT BRANCH " + branchName + "\n" + path + "\n");
    }

    public static void runGitDeleteBranch(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        if (protectedBranches.contains(branchName)) {
            System.out.println("Branch " + branchName + " is protected!");
            return;
        }
        File directory = path.toFile();
        runProcess(
                new String[]{"git", "branch", "-D", branchName},
                directory,
                messagePrinter,
                "GIT DELETE BRANCH " + branchName + "\n" + path + "\n");
    }

    public static void runGitCreateBranch(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        File directory = path.toFile();
        runProcess(
                new String[]{"git", "checkout", "-b", branchName},
                directory,
                messagePrinter,
                "GIT CREATE BRANCH " + branchName + "\n" + path + "\n");
    }

    public static void runGitCommit(Path path, String message) throws IOException {
        Objects.requireNonNull(message);
        File directory = path.toFile();
        runProcess(
                new String[]{"git", "commit", "-a", "-m", message},
                directory,
                messagePrinter,
                "GIT COMMIT " + "\n" + path + "\n");
    }

    public static void runGitPush(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        File directory = path.toFile();
        runProcess(
                new String[]{"git", "push", "-u", "origin", branchName},
                directory,
                messagePrinter,
                "GIT PUSH " + branchName + "\n" + path + "\n");
    }

    public static void runMvnClone(Path targetDirectory, String... urls) throws IOException {
        //check target directory exists
        File directory = targetDirectory.toFile();
        if (!directory.exists() || !directory.isDirectory()) {
            throw new IOException("target path '"+targetDirectory.toUri()+"' should exist and be a directory");
        }
        System.out.println("Target directory for cloning: " + targetDirectory);
        String branchName = "master";
        // clone the repositories
        for(String url : urls) {
            runProcess(
                    new String[]{"git", "clone", "--branch", branchName, url},
                    directory,
                    messagePrinter,
                    "GIT CLONE " + branchName + "\n" + url + "\n");
        }
    }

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

    private static List<String> readOutput(InputStream inputStream) throws IOException {
        try (BufferedReader output = new BufferedReader(new InputStreamReader(inputStream))) {
            return output.lines().toList();
        }
    }
}
