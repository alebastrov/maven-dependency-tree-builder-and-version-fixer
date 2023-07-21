package oap.tools.maven.deptree;


import oap.tools.maven.deptree.processors.EffectivePomProcessor;
import oap.tools.maven.deptree.processors.helpers.EffectivePomProperty;
import oap.tools.maven.deptree.processors.helpers.SimpleDependencyNode;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static java.io.File.separator;

public class GenerateDependencyTree {

    public static void main(String[] args) throws Exception {
//        if (args.length == 0) {
//            System.err.println("""
//                    The tools will do:
//                    1) mvn dependency:tree > <<output file>>
//                    2) analyze <<output file>> and generates a tree
//                    3) for each packet builds a multimap like io.xenoss.spirit-tool -> [1.1.0, 1.2.1]
//                    """);
//            System.err.println( "No file provided to analyze dependencies" );
//            return;
//        }

        Set<String> groupsToBuildTree = new HashSet<>();
        groupsToBuildTree.add("oap");
        groupsToBuildTree.add("io.xenoss.framework");
        EffectivePomProcessor processor = new EffectivePomProcessor(groupsToBuildTree);

        Path gitPath = Path.of("/Users/mac/tmp/xenoss/");
        Map<String, List<EffectivePomProperty>> propertiesByArtifact = new HashMap<>();
        for (String folder : gitPath.toFile().list()) {
            Path path = Path.of(gitPath + separator + folder + separator + "effective.pom.txt");
            if (!path.toFile().isFile()) continue;
            var p = processor.processEffectivePom(path.toString());
            propertiesByArtifact.putAll( p );
        }

        System.out.println("========================= processing effective pom =========================");
        Map<String, SimpleDependencyNode> tree = processor.prepareResultingTree(new HashMap<>());
        tree.forEach( (k, v) -> {
            System.out.println("********* " + k);
            System.out.println(v.toStringWithChildren(0) + "\n\n");
        });
        System.out.println("========================= done =========================");
    }

}