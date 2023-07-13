package oap.tools.maven.deptree.processors.helpers;

import org.apache.commons.io.IOUtils;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.FileVisitor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Objects;

public class GitHelper {
    private static boolean isWindows = System.getProperty("os.name")
            .toLowerCase().startsWith("windows");

    public static void main(String[] args) throws Exception {
        Path path = Path.of("/Users/mac/tmp/checkoutTest/oap-statsdb/");
//        clone(path, new String[]{
//                "git@github.com:oaplatform/oap-aerospike.git",
//                "git@github.com:oaplatform/oap-logstream.git",
//                "git@github.com:oaplatform/oap-mail.git",
//                "git@github.com:oaplatform/oap-statsdb.git",
//                "git@github.com:oaplatform/oap-storage.git",
//                "git@github.com:oaplatform/oap-tree.git",
//                "git@github.com:oaplatform/oap-tsv.git",
//                "git@github.com:oaplatform/oap-ws.git",
//                "git@github.com:oaplatform/oap.git"
//        });
        walkAndRunMavenCommands(path);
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
                if (file.toString().endsWith("/pom.xml")) {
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
        if (!pomFile.getParentFile().isDirectory()) throw new RuntimeException("Not a directory: " + pomFile.getParentFile().toString());
        Process process = null;
        try {
            String[] command = {"mvn", "help:effective-pom", "-Dverbose"};
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .directory(pomFile.getParentFile())
                    .start();
            java.nio.file.Files.copy(
                    process.getInputStream(),
                    Path.of(pomFile.getParentFile()+"/effective.pom.txt"),
                    StandardCopyOption.REPLACE_EXISTING);
        } finally {
            if (process != null) process.destroy();
        }
    }

    private static void runMavenDependencyTree(File pomFile) throws IOException {
        if (!pomFile.getParentFile().isDirectory()) throw new RuntimeException("Not a directory: " + pomFile.getParentFile().toString());
        Process process = null;
        try {
            String[] command = {"mvn", "dependency:tree"};
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .directory(pomFile.getParentFile())
                    .start();
            java.nio.file.Files.copy(
                    process.getInputStream(),
                    Path.of(pomFile.getParentFile()+"/dependency.pom.txt"),
                    StandardCopyOption.REPLACE_EXISTING);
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
