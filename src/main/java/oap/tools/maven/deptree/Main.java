package oap.tools.maven.deptree;

import oap.tools.maven.deptree.core.Parser;
import oap.tools.maven.deptree.core.DependencyNode;
import oap.tools.maven.deptree.core.TextParser;
import oap.tools.maven.deptree.core.VisitException;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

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
                "xenoss.filex.20230705.txt" });
    }

    public static Map<String, List<DependencyNode>> buildVersions(DependencyNode root) throws VisitException {
        Map<String, List<DependencyNode>> versions = new HashMap<>();
        Map<String, Set<String>> uniqVersions = new HashMap<>();
        root.walkTree(node -> {
            versions.compute( node.getGroupId() + ":" + node.getArtifactId(),
                    (key, value) -> {
                        if (value == null) value = new ArrayList<>();
                        Set<String> uniq = uniqVersions.get( key);
                        if (uniq == null) {
                            uniq = new HashSet<>();
                            uniqVersions.put(key, uniq);
                        }
                        if (uniq.add(node.getVersion())) value.add(node);
                        return value;
                    });
        } );
        return versions;
    }

    public static void process(String[] args) throws Exception {
//        String[] groupArtifactVersion = "oap:oap-ws-openapi-ws:18.13.0.14".split(":");
//        String groupId = groupArtifactVersion[0];
//        String artifactId = groupArtifactVersion[1];
//        String version = null;
//        if (groupArtifactVersion.length >= 3) {
//            version = groupArtifactVersion[2];
//        }

//        System.out.println("========================= looking for " + groupId + ":" + artifactId + ":" + version + " =========================");
        Reader r = new BufferedReader(new InputStreamReader(new FileInputStream( args[0] ), "UTF-8"));
        Parser parser = new TextParser();

        System.out.println("========================= looking for duplicates =========================");
        DependencyNode root = parser.parseWithOneRoot(r);
        Map<String, List<DependencyNode>> versions = buildVersions(root);
        versions.forEach((key, value) -> {
            if (value.size() > 1) {
                //there are different versions for lib
                Set<String> depVersions = new HashSet<>();
                value.forEach( n -> depVersions.add( n.getVersion() ));
                System.out.println("Dependency '" + key + "' has many versions:\n" +
                        depVersions);
                //list from where: take a node and climb up to root and print
                value.forEach( n -> {
                    try {
                        walkToParentAndVisit(root, n.getGroupId(), n.getArtifactId(), n.getVersion(),
                            (node, rootNode, actionType) -> {
                                StringBuilder explanation = new StringBuilder("\t"+node.getVersion());
                                if (actionType == ActionType.VERSION_DIFFERS) {
                                    DependencyNode currentNode = node;
                                    while (currentNode != rootNode ) {
                                        currentNode = currentNode.getParent();
                                        explanation.append(" -> " + currentNode.getGroupId()+":"+currentNode.getArtifactId()+":"+currentNode.getVersion());
                                    }
                                    System.out.println(explanation);
                                }
                            }
                        );
                    } catch (VisitException e) {
                        throw new RuntimeException(e);
                    }
                });

            }
        });
//        walkToParentAndVisit(root, groupId, artifactId, version,
//                (node, rootNode, actionType) -> {
//                    if (actionType != ActionType.MATCH) System.out.println(node.getArtifactCanonicalForm() +
//                            " ->  " + actionType + " -> " +
//                            rootNode.getArtifactCanonicalForm());
//                }
//        );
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