package oap.tools.maven.deptree;


import oap.tools.maven.deptree.processors.DependencyVariableResolver;
import oap.tools.maven.deptree.processors.helpers.GitHelper;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static java.io.File.separator;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitBranch;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitCheckoutBranch;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitCommit;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitCreateBranch;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitDeleteBranch;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitPush;

public class UpdatePomsToLatestVersionsOfArtifacts {

    public static void main(String[] args) throws Exception {
        if (args.length == 0 ) {
            System.out.println("USAGE: " +
                    "<master branch name> " +
                    "<new branch name> " +
                    "<commit message> " +
                    "<working folder> " +
                    "<path to repositories.xml>"
            );
            return;
        }
        String masterBranchName = "master";
        String branchNameWithModifications = "pom-update-24072023-v3";
        String gitCommitMessage = "checking new versions";
        String workingFolder = "/Users/mac/tmp/xenoss/";
        String pathToRepositories = "/Users/mac/tmp/xenoss/repositories.xml";
        if (args.length == 5 ) {
            masterBranchName = args[0];
            branchNameWithModifications = args[1];
            gitCommitMessage = args[2];
            workingFolder = args[3];
            pathToRepositories = args[4];
            System.out.println(" parameters: " +
                    "<master branch name> = " + masterBranchName +
                    "<new branch name> = " + branchNameWithModifications +
                    "<commit message> = " + gitCommitMessage +
                    "<working folder> = " + workingFolder +
                    "<pathToRepositories> = " + pathToRepositories
            );
        }
        Path gitPath = Path.of( workingFolder );

        List<String> repos = getGitRepositories(pathToRepositories);
        List<String> moduleNames = getOrders(pathToRepositories);

        GitHelper.clone(gitPath, repos.toArray(new String[0]));

        var resolver = new DependencyVariableResolver();

        for (String folder : moduleNames) {
            Path path = Path.of(gitPath + separator + folder + separator);
            if (path.toFile().isFile()) continue;
            runGitCheckoutBranch(path, masterBranchName);
            runGitBranch(path, masterBranchName);
            runGitDeleteBranch(path, branchNameWithModifications);
            runGitCreateBranch(path, branchNameWithModifications);
        }

        //very long operations
        GitHelper.walkAndRunMavenCommands(gitPath);
        resolver.readAndModifyPoms(gitPath);

        for (String folder : moduleNames) {
            Path path = Path.of(gitPath + separator + folder + separator);
            if (path.toFile().isFile()) continue;
            runGitCommit(path, gitCommitMessage);
            runGitPush(path, branchNameWithModifications);
        }
    }

    private static List<String> getGitRepositories( String pathToRepositories) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        DocumentBuilder db = dbf.newDocumentBuilder();

        Document doc = db.parse(pathToRepositories);
        Element document = doc.getDocumentElement();
        document.normalize();

        List<String> result = new ArrayList<>();
        DependencyVariableResolver.scanNodes( document, "repository", node -> {
           result.add(node.getTextContent().trim());
        });
        return result;
    }

    private static List<String> getOrders( String pathToRepositories) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        DocumentBuilder db = dbf.newDocumentBuilder();

        Document doc = db.parse(pathToRepositories);
        Element document = doc.getDocumentElement();
        document.normalize();

        List<String> result = new ArrayList<>();
        DependencyVariableResolver.scanNodes( document, "inOrder", node -> {
            result.add(node.getTextContent().trim());
        });
        return result;
    }
}