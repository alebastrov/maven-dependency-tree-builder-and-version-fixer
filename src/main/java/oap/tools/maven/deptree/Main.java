package oap.tools.maven.deptree;


import oap.tools.maven.deptree.processors.DependencyProcessor;
import oap.tools.maven.deptree.processors.EffectivePomProcessor;
import oap.tools.maven.deptree.processors.helpers.EffectivePomProperty;
import oap.tools.maven.deptree.processors.helpers.GitHelper;
import oap.tools.maven.deptree.processors.helpers.SimpleDependencyNode;

import java.nio.file.Path;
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
        //looking or duplicates
//        DependencyProcessor.process("/Users/mac/tmp/checkoutTest/oap-statsdb/dependency.pom.txt");

        Set<String> groupsToBuildTree = new HashSet<>();
        groupsToBuildTree.add("oap");
        EffectivePomProcessor processor = new EffectivePomProcessor(groupsToBuildTree);

        Map<String, List<EffectivePomProperty>> properties1 = processor.processEffectivePom( "/Users/mac/tmp/checkoutTest/oap-ws/effective.pom.txt" );
        Map<String, List<EffectivePomProperty>> properties2 = processor.processEffectivePom( "/Users/mac/tmp/checkoutTest/oap-storage/effective.pom.txt" );
        Map<String, List<EffectivePomProperty>> properties3 = processor.processEffectivePom( "/Users/mac/tmp/checkoutTest/oap-logstream/effective.pom.txt" );
        Map<String, List<EffectivePomProperty>> properties4_root = processor.processEffectivePom( "/Users/mac/tmp/checkoutTest/oap-statsdb/effective.pom.txt" );
//        Map<String, List<EffectivePomProperty>> properties4_child1 = processor.processEffectivePom( "/Users/mac/tmp/checkoutTest/oap-statsdb/stats-db-master/effective.pom.txt" );
//        Map<String, List<EffectivePomProperty>> properties4_child2 = processor.processEffectivePom( "/Users/mac/tmp/checkoutTest/oap-statsdb/stats-db/effective.pom.txt" );
        Map<String, List<EffectivePomProperty>> properties5 = processor.processEffectivePom( "/Users/mac/tmp/checkoutTest/oap-tsv/effective.pom.txt" );
        Map<String, List<EffectivePomProperty>> properties9 = processor.processEffectivePom( "/Users/mac/tmp/checkoutTest/oap-aerospike/effective.pom.txt" );
        Map<String, List<EffectivePomProperty>> properties6 = processor.processEffectivePom( "/Users/mac/tmp/checkoutTest/oap-tree/effective.pom.txt" );
        Map<String, List<EffectivePomProperty>> properties7 = processor.processEffectivePom( "/Users/mac/tmp/checkoutTest/oap/effective.pom.txt" );
        Map<String, List<EffectivePomProperty>> properties8 = processor.processEffectivePom( "/Users/mac/tmp/checkoutTest/oap-mail/effective.pom.txt" );
        System.out.println(properties4_root);
        System.out.println("========================= processing effective pom =========================");
        Map<String, SimpleDependencyNode> tree = processor.prepareResultingTree(new HashMap<>());
        tree.forEach( (k, v) -> {
            System.out.println("********* " + k);
            System.out.println(v.toStringWithChildren(0) + "\n\n");
        });
        System.out.println("========================= done =========================");
    }

}