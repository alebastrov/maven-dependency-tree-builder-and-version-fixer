package oap.tools.maven.deptree.processors.helpers;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

public class MavenHelper {
    private final RuntimeProcessExecutor executor;

    public MavenHelper() {
        this(new RuntimeProcessExecutor());
    }
    public MavenHelper(RuntimeProcessExecutor executor) {
        this.executor = executor;
    }

    private static final BiConsumer<Process, String> messagePrinter = (process, message) -> {
        if (message == null) return;
        String text = RuntimeProcessExecutor.readOutput(process.getInputStream())
                .stream()
                .collect(Collectors.joining("\n"));
        System.out.println(message + text);
    };

    public void walkAndRunMavenCommands(Path targetDirectory) throws IOException {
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

    private void runMavenEffectivePom(File pomFile) throws IOException {
        File directory = pomFile.getParentFile();
        executor.runProcess(
                new String[]{"mvn", "help:effective-pom", "-Dverbose"},
                directory,
                (process, message) -> {
                    try {
                        Files.copy(
                                process.getInputStream(),
                                Path.of(directory + File.separator + "effective.pom.txt"),
                                StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                },
                null);
    }

    private void runMavenDependencyTree(File pomFile) throws IOException {
        File directory = pomFile.getParentFile();
        executor.runProcess(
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

    public void runMvnClone(Path targetDirectory, String... urls) throws IOException {
        //check target directory exists
        File directory = targetDirectory.toFile();
        if (!directory.exists() || !directory.isDirectory()) {
            throw new IOException("target path '"+targetDirectory.toUri()+"' should exist and be a directory");
        }
        System.out.println("Target directory for cloning: " + targetDirectory);
        String branchName = "master";
        // clone the repositories
        for(String url : urls) {
            executor.runProcess(
                    new String[]{"git", "clone", "--branch", branchName, url},
                    directory,
                    messagePrinter,
                    "GIT CLONE " + branchName + "\n" + url + "\n");
        }
    }
}
