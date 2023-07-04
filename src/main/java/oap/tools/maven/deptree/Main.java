package oap.tools.maven.deptree;

import oap.tools.maven.deptree.core.Parser;
import oap.tools.maven.deptree.core.DependencyNode;
import oap.tools.maven.deptree.core.TextParser;
import oap.tools.maven.deptree.core.VisitException;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.Reader;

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
        process(new String[] { "/Users/mac/IdeaProjects/maven-dependency-tree-builder/src/main/java/oap/tools/maven/deptree/" +
                "voodoo.1" });
    }

    public static void process(String[] args) throws Exception {
        String[] groupArtifactVersion = "oap:oap-ws-openapi-ws:18.13.0.14".split(":");
        String groupId = groupArtifactVersion[0];
        String artifactId = groupArtifactVersion[1];
        String version = null;
        if (groupArtifactVersion.length >= 3) {
            version = groupArtifactVersion[2];
        }

        System.out.println("========================= looking for " + groupId + ":" + artifactId + ":" + version + " =========================");
        Reader r = new BufferedReader(new InputStreamReader(new FileInputStream( args[0] ), "UTF-8"));
        Parser parser = new TextParser();
        //look for 'oap-stdlib' particular jar among all jars to find where it is used

        walkToParentAndVisit(parser.parseWithOneRoot(r), groupId, artifactId, version,
                (node, root, actionType) -> {
                    if (actionType != ActionType.MATCH) System.out.println(node.getArtifactCanonicalForm() +
                            " ->  " + actionType + " -> " +
                            root.getArtifactCanonicalForm());
                }
        );
        System.out.println("========================= done =========================");
    }

    public interface NodeVisitor {
        void visit(DependencyNode node, ActionType actionType) throws VisitException;
    }
    enum ActionType {
        MATCH, VERSION_DIFFERS;
    }
    interface ArtifactConsumer {
        void accept(DependencyNode node, DependencyNode root, ActionType type);
    }
    interface ParentVisitor {
        void visit(DependencyNode node, DependencyNode root, ActionType type, ArtifactConsumer consumer);
    }
    private static void walkToParentAndVisit(DependencyNode root, String groupId, String artifactId, String version, ArtifactConsumer consumer) throws VisitException {
        root.walkTree(rootNode -> {
            NodeVisitor nodeVisitor = (node, actionType) -> {
                //climbing up to parent's pom to find where it's used
                DependencyNode parent = node.getParent();
                while (true) {
                    if (parent.getParent() == null) break;
                    if (parent.getParent().getParent() == null) {
                        consumer.accept(node, parent, actionType);
                    }
                    parent = parent.getParent();
                }
            };
            filterAndVisit(groupId, artifactId, version, rootNode, nodeVisitor);
        });
    }

    private static void filterAndVisit(String groupId, String artifactId, String version, DependencyNode node, NodeVisitor visitor) throws VisitException {
        if (node.getGroupId().equals("parent") && node.getArtifactId().equals("parent")) return;;
        boolean artifactMatch = false;
        boolean groupMatch = false;
        boolean versionMatch = false;
        if (groupId == null || node.getGroupId().equals(groupId)) {
            groupMatch = true;
        }
        if (artifactId == null || node.getArtifactId().equals(artifactId)) {
            artifactMatch = true;
        }
        if (version == null || node.getVersion().equals(version)) {
            versionMatch = true;
        }

        if (artifactMatch && groupMatch && versionMatch) {
            visitor.visit(node, ActionType.MATCH);
        }
        if (artifactMatch && groupMatch && !versionMatch) {
            visitor.visit(node, ActionType.VERSION_DIFFERS);
        }
    }
}