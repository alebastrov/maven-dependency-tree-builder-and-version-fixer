package oap.tools.maven.deptree;


import oap.tools.maven.deptree.processors.EffectivePomProcessor;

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


          new EffectivePomProcessor().processEffectivePom(new String[] { "/Users/mac/IdeaProjects/oap-ws/oap-ws.effective.pom.txt" });

    }

}