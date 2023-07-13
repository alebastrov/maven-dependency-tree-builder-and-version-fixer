package oap.tools.maven.deptree;


import oap.tools.maven.deptree.processors.DependencyVariableResolver;
import oap.tools.maven.deptree.processors.helpers.GitHelper;

import java.nio.file.Path;

public class UpdatePomsToLatestVersionsOfArtifacts {

    public static void main(String[] args) throws Exception {
        Path path = Path.of("/Users/mac/tmp/checkoutTest/");
//        GitHelper.clone(path, new String[]{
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
//        GitHelper.walkAndRunMavenCommands(path);
        new DependencyVariableResolver().readPom(path);
    }

}