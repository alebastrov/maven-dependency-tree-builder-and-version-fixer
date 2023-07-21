package oap.tools.maven.deptree;


import oap.tools.maven.deptree.processors.DependencyVariableResolver;
import oap.tools.maven.deptree.processors.helpers.GitHelper;

import java.nio.file.Path;

import static java.io.File.separator;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitBranch;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitCheckoutBranch;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitCommit;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitCreateBranch;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitDeleteBranch;
import static oap.tools.maven.deptree.processors.helpers.GitHelper.runGitPush;

public class UpdatePomsToLatestVersionsOfArtifacts {

    public static void mainOap(String[] args) throws Exception {
        String branchName = "pom-update-19072023-v6";
        Path gitPath = Path.of("/Users/mac/tmp/checkoutTest/");
        GitHelper.clone(gitPath, new String[]{
                "git@github.com:oaplatform/oap-aerospike.git",
                "git@github.com:oaplatform/oap-logstream.git",
                "git@github.com:oaplatform/oap-mail.git",
                "git@github.com:oaplatform/oap-statsdb.git",
                "git@github.com:oaplatform/oap-storage.git",
                "git@github.com:oaplatform/oap-tree.git",
                "git@github.com:oaplatform/oap-tsv.git",
                "git@github.com:oaplatform/oap-ws.git",
                "git@github.com:oaplatform/oap.git"
        });
        for (String folder : gitPath.toFile().list()) {
            Path path = Path.of(gitPath + separator + folder + separator);
            if (path.toFile().isFile()) continue;
            runGitCheckoutBranch(path, "master");
            runGitBranch(path, "master");
            runGitDeleteBranch(path, branchName);
            runGitCreateBranch(path, branchName);
        }
        GitHelper.walkAndRunMavenCommands(gitPath);
        var resolver = new DependencyVariableResolver();
        resolver.readAndModifyPoms(gitPath);
        for (String folder : gitPath.toFile().list()) {
            Path path = Path.of(gitPath + separator + folder + separator);
            if (path.toFile().isFile()) continue;
            runGitCommit(path, "bumping new versions");
            runGitPush(path, branchName);
        }
    }


    public static void main(String[] args) throws Exception {
        String branchName = "pom-update-21072023-v2";
        Path gitPath = Path.of("/Users/mac/tmp/xenoss/");
        if (true) {
            GitHelper.clone(gitPath, new String[] {
                    "git@github.com:oaplatform/oap-aerospike.git",
                    "git@github.com:oaplatform/oap-logstream.git",
                    "git@github.com:oaplatform/oap-mail.git",
                    "git@github.com:oaplatform/oap-statsdb.git",
                    "git@github.com:oaplatform/oap-storage.git",
                    "git@github.com:oaplatform/oap-tree.git",
                    "git@github.com:oaplatform/oap-tsv.git",
                    "git@github.com:oaplatform/oap-ws.git",
                    "git@github.com:oaplatform/oap.git",

                    "git@github.com:xenoss/xenoss.dsp.git",
                    "git@github.com:xenoss/xenoss.reporting.git",
                    "git@github.com:xenoss/xenoss.geo.git",
                    "git@github.com:xenoss/xenoss.audience.git",
                    "git@github.com:xenoss/xenoss.filex.git",
                    "git@github.com:xenoss/xenoss.account.git",
                    "git@github.com:xenoss/xenoss.appdmp.git",
                    "git@github.com:xenoss/xenoss.logger.git"
            });
        }

        for (String folder : gitPath.toFile().list()) {
            Path path = Path.of(gitPath + separator + folder + separator);
            if (path.toFile().isFile()) continue;
            runGitCheckoutBranch(path, "master");
            runGitBranch(path, "master");
            runGitDeleteBranch(path, branchName);
            runGitCreateBranch(path, branchName);
        }
        //very long operation
        GitHelper.walkAndRunMavenCommands(gitPath);

        var resolver = new DependencyVariableResolver();
        resolver.readAndModifyPoms(gitPath);

        for (String folder : gitPath.toFile().list()) {
            Path path = Path.of(gitPath + separator + folder + separator);
            if (path.toFile().isFile()) continue;
            runGitCommit(path, "bumping new versions");
            runGitPush(path, branchName);
        }
    }
}