package oap.tools.maven.deptree.processors.helpers;

import oap.tools.maven.deptree.processors.exceptions.GitException;
import oap.tools.maven.deptree.processors.exceptions.MavenException;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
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
import java.util.stream.Collectors;

public class GitHelper {
    private static Set<String> protectedBranches = new HashSet<>();
    static {
        protectedBranches.add("master");
        protectedBranches.add("dev");
        protectedBranches.add("develop");
    }

    public static void main(String[] args) throws Exception {
        Path path = Path.of("/Users/mac/tmp/checkoutTest/oap-statsdb/pom.xml");
        runGitFetch(path);
        runGitCheckoutBranch(path, "master");
        runGitDeleteBranch(path, "pom-update-18072023");
        runGitCreateBranch(path, "pom-update-18072023");
        runGitCommit(path, "bumping new versions");
        runGitPush(path, "pom-update-18072023");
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
//                    runMavenDependencyTree(file.toFile());
                    runMavenEffectivePom(file.toFile());
                }
                return FileVisitResult.CONTINUE;
            }

        });
    }

    private static void runMavenEffectivePom(File pomFile) throws IOException {
        File directory = pomFile.getParentFile();
        if (!directory.isDirectory()) throw new MavenException("Not a directory: " + directory.toString());
        Process process = null;
        try {
            String[] command = {"mvn", "help:effective-pom", "-Dverbose"};
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .directory(directory)
                    .start();
            java.nio.file.Files.copy(
                    process.getInputStream(),
                    Path.of(directory + File.separator + "effective.pom.txt"),
                    StandardCopyOption.REPLACE_EXISTING);
        } finally {
            if (process != null) process.destroy();
        }
    }

    private static void runMavenDependencyTree(File pomFile) throws IOException {
        File directory = pomFile.getParentFile();
        if (!directory.isDirectory()) throw new MavenException("Not a directory: " + directory.toString());
        Process process = null;
        try {
            String[] command = {"mvn", "dependency:tree"};
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .directory(directory)
                    .start();
            java.nio.file.Files.copy(
                    process.getInputStream(),
                    Path.of(directory + File.separator + "dependency.pom.txt"),
                    StandardCopyOption.REPLACE_EXISTING);
        } finally {
            if (process != null) process.destroy();
        }
    }

    private static void runGitFetch(Path path) throws IOException {
        File directory = path.toFile().getParentFile();
        if (!directory.isDirectory()) throw new GitException("Not a directory: " + directory.toString());
        Process process = null;
        try {
            String[] command = {"git", "fetch", "-p"};
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .directory(directory)
                    .start();
            String text = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));
            System.out.println("GIT FETCH " + "\n" + path + "\n" + text);
        } finally {
            if (process != null) process.destroy();
        }
    }

    public static void runGitCheckoutBranch(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        File directory = path.toFile();
        if (!directory.isDirectory()) throw new GitException("Not a directory: " + directory.toString());
        Process process = null;
        try {
            String[] command = {"git", "checkout", branchName, "-f"};
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .directory(directory)
                    .start();
            String text = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));
            System.out.println("GIT CHECKOUT " + branchName + "\n" + path + "\n" + text);
        } finally {
            if (process != null) process.destroy();
        }
    }

    public static void runGitBranch(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        File directory = path.toFile();
        if (!directory.isDirectory()) throw new GitException("Not a directory: " + directory.toString());
        Process process = null;
        try {
            String[] command = {"git", branchName};
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .directory(directory)
                    .start();
            String text = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));
            System.out.println("GIT BRANCH " + branchName + "\n" + path + "\n" + text);
        } finally {
            if (process != null) process.destroy();
        }
    }

    public static void runGitDeleteBranch(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        if (protectedBranches.contains(branchName)) {
            System.out.println("Branch " + branchName + " is protected!");
            return;
        }
        File directory = path.toFile();
        if (!directory.isDirectory()) throw new GitException("Not a directory: " + directory.toString());
        Process process = null;
        try {
            String[] command = {"git", "branch", "-D", branchName};
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .directory(directory)
                    .start();
            String text = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));
            System.out.println("GIT DELETE BRANCH " + branchName + "\n" + path + "\n" + text);
        } catch (Exception ex) {

        } finally {
            if (process != null) process.destroy();
        }
    }

    public static void runGitCreateBranch(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        File directory = path.toFile();
        if (!directory.isDirectory()) throw new GitException("Not a directory: " + directory.toString());
        Process process = null;
        try {
            String[] command = {"git", "checkout", "-b", branchName};
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .directory(directory)
                    .start();
            String text = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));
            System.out.println("GIT CREATE BRANCH " + branchName + "\n" + path + "\n" + text);
        } finally {
            if (process != null) process.destroy();
        }
    }

    public static void runGitCommit(Path path, String message) throws IOException {
        Objects.requireNonNull(message);
        File directory = path.toFile();
        if (!directory.isDirectory()) throw new GitException("Not a directory: " + directory.toString());
        Process process = null;
        try {
            String[] command = {"git", "commit", "-a", "-m", message};
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .directory(directory)
                    .start();

            String text = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));
            System.out.println("GIT COMMIT " + "\n" + path + "\n" + text);
        } finally {
            if (process != null) process.destroy();
        }
    }

    public static void runGitPush(Path path, String branchName) throws IOException {
        Objects.requireNonNull(branchName);
        File directory = path.toFile();
        if (!directory.isDirectory()) throw new GitException("Not a directory: " + directory.toString());
        Process process = null;
        try {
            String[] command = {"git", "push", "-u", "origin", branchName};
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .directory(directory)
                    .start();

            String text = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));
            System.out.println("GIT PUSH " + branchName + "\n" + path + "\n" + text);
        } finally {
            if (process != null) process.destroy();
        }
    }

    private static List<String> readOutput(InputStream inputStream) throws IOException {
        try (BufferedReader output = new BufferedReader(new InputStreamReader(inputStream))) {
            return output.lines().toList();
        }
    }

    public static void clone(Path targetDirectory, String... urls) throws IOException {
        //check target directory exists
        File directory = targetDirectory.toFile();
        if (!directory.exists() || !directory.isDirectory()) {
            throw new IOException("target path '"+targetDirectory.toUri()+"' should exist and be a directory");
        }
        System.out.println("Target directory for cloning: " + targetDirectory);
        // clone the repositories
        for(String url : urls) {
            Process process = null;
            try {
                String[] command = {"git", "clone", "--branch", "master", url};

                process = new ProcessBuilder(command)
                        .redirectErrorStream(true)
                        .directory(directory)
                        .start();
                List<String> results = readOutput(process.getInputStream());
                results.forEach(row -> System.out.println(row));
            } finally {
                if (process != null) process.destroy();
            }
        }
    }
}
