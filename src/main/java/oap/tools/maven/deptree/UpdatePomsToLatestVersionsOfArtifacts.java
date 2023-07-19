package oap.tools.maven.deptree;


import oap.tools.maven.deptree.processors.DependencyVariableResolver;
import oap.tools.maven.deptree.processors.helpers.GitHelper;

import java.io.File;
import java.nio.file.Path;

import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitCheckoutBranch;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitCommit;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitCreateBranch;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitDeleteBranch;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitPush;

public class UpdatePomsToLatestVersionsOfArtifacts {

    public static void main(String[] args) throws Exception {
        Path gitPath = Path.of("/Users/mac/tmp/checkoutTest/");
//        GitHelper.clone(gitPath, new String[]{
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
        GitHelper.walkAndRunMavenCommands(gitPath);
        String branchName = "pom-update-19072023-v6";
        for (String folder : gitPath.toFile().list()) {
            Path path = Path.of(gitPath + File.separator + folder + File.separator);
            if (path.toFile().isFile()) continue;
            runGitCheckoutBranch(path, "master");
            runGitDeleteBranch(path, branchName);
            runGitCreateBranch(path, branchName);
        }
        var resolver = new DependencyVariableResolver();
        resolver.readAndModifyPoms(gitPath);
        for (String folder : gitPath.toFile().list()) {
            Path path = Path.of(gitPath + File.separator + folder + File.separator);
            if (path.toFile().isFile()) continue;
            runGitCommit(path, "bumping new versions");
            runGitPush(path, branchName);
        }
    }

}