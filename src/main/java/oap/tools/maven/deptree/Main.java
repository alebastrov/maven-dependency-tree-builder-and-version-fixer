package oap.tools.maven.deptree;


import oap.tools.maven.deptree.processors.EffectivePomProcessor;
import oap.tools.maven.deptree.processors.helpers.EffectivePomProperty;
import oap.tools.maven.deptree.processors.helpers.SimpleDependencyNode;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Main {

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
        EffectivePomProcessor processor = new EffectivePomProcessor(groupsToBuildTree);

        Map<String, List<EffectivePomProperty>> properties = processor.processEffectivePom( "/Users/mac/IdeaProjects/oap-ws/oap-ws.effective.pom.txt" );

        System.out.println("========================= processing effective pom =========================");
        Map<String, SimpleDependencyNode> tree = processor.prepareResultingTree(new HashMap<>());
        tree.forEach( (k, v) -> {
            System.out.println("********* " + k);
            System.out.println(v.toStringWithChildren(0) + "\n\n");
        });
        System.out.println("========================= done =========================");
    }

}