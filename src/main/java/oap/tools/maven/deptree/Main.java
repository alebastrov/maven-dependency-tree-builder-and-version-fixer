package oap.tools.maven.deptree;

import oap.tools.maven.deptree.core.AbstractParser;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
        //mvn help:effective-pom -Dverbose
        processEffectivePom(new String[] { "/Users/mac/IdeaProjects/oap-ws/oap-ws.effective.pom.txt" });

        //mvn dependency:tree
//        process(new String[] { "/Users/mac/IdeaProjects/oap-ws/oap-ws.effective.pom.txt" });
    }

    private static Pattern effectivePomPropertyPattern = Pattern.compile("<([^>]++)>\\s*([^<]++)\\s*</\\1>\\s++<!--\\s++([^, ]++),\\s++line\\s++\\d++\\s+-->");
    /** representation of line:
     * <oap.deps.httpcomponents.version>4.4.16</oap.deps.httpcomponents.version>
     * <!-- oap:oap-ws-parent:${oap-ws.project.version}, line 84 -->
     */
    private static class EffectivePomProperty {
        //line
        String line;
        //oap.deps.httpcomponents.version
        String name;
        //4.4.16
        String value;
        //oap:oap-ws-parent
        String dependencyGroupAndArtifact;
        //${oap-ws.project.version}
        String dependencyVariable;

        public EffectivePomProperty(String line) {
            this.line = line;
            Matcher matcher = effectivePomPropertyPattern.matcher(line);
            if(!matcher.find()) {
                throw new IllegalArgumentException("Line cannot be parsed:" + line);
            }
            name = matcher.group(1);
            value = matcher.group(2);
            String[] group = matcher.group(3).split(":");
            dependencyGroupAndArtifact = group[0]+":"+group[1];
            dependencyVariable = group[2];
        }
        @Override
        public String toString() {
            //canonical representation;
            return line;
        }
    }

    private static DependencyNode parseDependency(List<String> depLines) {
        EffectivePomProperty groupId = null, artifactId = null, version = null;
        for( String line : depLines) {
            if(line.contains("<groupId>")) {
                groupId = new EffectivePomProperty(line);
            }
            if(line.contains("<artifactId>")) {
                artifactId = new EffectivePomProperty(line);
            }
            if(line.contains("<version>")) {
                version = new EffectivePomProperty(line);
            }
        }
        return new DependencyNode(groupId.value, artifactId.value, "jar", null, version.value, null, null, false);
    }

    private static Pattern effectivePom = Pattern.compile("^\s+<!--\s+Effective\s+POM\s+for\s+project\s+'([^']++)'\s+-->.*$");
    public static void processEffectivePom(String[] args) throws Exception {
        System.out.println("========================= processing effective pom =========================");
        Reader r = new BufferedReader(new InputStreamReader(new FileInputStream( args[0] ), "UTF-8"));
        final BufferedReader br;
        if(r instanceof BufferedReader) {
            br = (BufferedReader) r;
        } else {
            br = new BufferedReader(r);
        }
        String line;
        Map<String, List<EffectivePomProperty>> properties = new LinkedHashMap<>();
        Map<String, List<String>> dependencies = new LinkedHashMap<>();
        boolean propertiesReading = false;
        boolean dependenciesReading = false;
        String moduleName = "";
        List<EffectivePomProperty> propertiesLines = new ArrayList<>();
        List<String> dependenciesLines = new ArrayList<>();
//<!-- Effective POM for project 'oap:oap-ws-account:jar:18.13.0.33'          -->
//<properties>
//  ...
//  <oap-ws.project.version>18.13.0.33</oap-ws.project.version>  <!-- oap:oap-ws-parent:${oap-ws.project.version}, line 74 -->
//  <oap.deps.oap.version>18.11.5.23</oap.deps.oap.version>  <!-- oap:oap-ws-parent:${oap-ws.project.version}, line 75 -->
//  <oap.deps.mail.version>18.6.1.9</oap.deps.mail.version>  <!-- oap:oap-ws-parent:${oap-ws.project.version}, line 77 -->
//  <oap.deps.storage.version>18.10.2.13</oap.deps.storage.version>  <!-- oap:oap-ws-parent:${oap-ws.project.version}, line 78 -->
//</properties>
//  <dependencies>
//      <dependency>
//        <groupId>oap</groupId>  <!-- oap:oap-ws-account:${oap-ws.project.version}, line 63 -->
//        <artifactId>oap-mail</artifactId>  <!-- oap:oap-ws-account:${oap-ws.project.version}, line 64 -->
//        <version>18.6.1.9</version>  <!-- oap:oap-ws-account:${oap-ws.project.version}, line 65 -->
//      </dependency>
//      <dependency>
//        <groupId>oap</groupId>  <!-- oap:oap-ws-account:${oap-ws.project.version}, line 68 -->
//        <artifactId>oap-storage</artifactId>  <!-- oap:oap-ws-account:${oap-ws.project.version}, line 69 -->
//        <version>18.10.2.13</version>  <!-- oap:oap-ws-account:${oap-ws.project.version}, line 70 -->
//      </dependency>
//  </dependencies>
        boolean endMarkerReached = false;
        while((line = br.readLine()) != null) {
            //<!-- Effective POM for project 'oap:oap-ws-account:jar:18.13.0.33'          -->
            Matcher matcher = effectivePom.matcher(line);
            if (matcher.matches()) {
                moduleName = matcher.group(1);
                endMarkerReached = false;
            }

            if (line.contains("<plugins>") ||
                line.contains("pluginManagement") ||
                line.contains("<build>")) endMarkerReached = true;
            if ( endMarkerReached ) continue;
            if (line.contains("<properties>")) {
                propertiesReading = true;
                propertiesLines = new ArrayList<>();
                continue;
            }
            if (line.contains("</properties>")) {
                propertiesReading = false;
                properties.put(moduleName, propertiesLines);
                continue;
            }
            if (propertiesReading) {
                propertiesLines.add(new EffectivePomProperty(line));
            }
            if (line.contains("<dependencies>")) {
                dependenciesReading = true;
                dependenciesLines = new ArrayList<>();
                continue;
            }
            if (line.contains("</dependencies>")) {
                dependenciesReading = false;
                dependencies.put(moduleName, dependenciesLines);
                continue;
            }
            if (dependenciesReading) {
                dependenciesLines.add(line);
            }
        }
        Map<String, List<DependencyNode>> finalDependencies = new LinkedHashMap<>();
        //preprocess dependencies - split to single dependency lines
        dependencies.forEach((key, values) -> {
            List<String> singleDep = new ArrayList<>();
            List<DependencyNode> deps = new ArrayList<>();
            values.forEach( row -> {
                if(row.contains("<dependency>")) return;
                if(row.contains("</dependency>")) {
                    DependencyNode node = parseDependency(singleDep);
                    deps.add(node);
                    singleDep.clear();
                }
                singleDep.add(row);
            });
            finalDependencies.put(key, deps);
        });
        Set<String> groupsToBuildTree = new HashSet<>();
        groupsToBuildTree.add("oap");
        Map<String, DependencyNode> childrenTree = new HashMap<>();

        finalDependencies.forEach( (module, deps) -> {
            DependencyNode moduleNode = AbstractParser.parseArtifactString(module);
            deps.forEach( dep -> {
                if (groupsToBuildTree.contains(dep.getGroupId())) {
                    var node = childrenTree.get(simpleRepresentation(moduleNode));
                    if (node == null) {
                        node = moduleNode;
                        childrenTree.put(simpleRepresentation(moduleNode), moduleNode);
                    }
                    var depNode = childrenTree.get(simpleRepresentation(dep));
                    if (depNode == null) {
                        depNode = dep;
                        childrenTree.put(simpleRepresentation(depNode), depNode);
                    }
                    //if parent differs from current parent
                    node.addChildNode(depNode);

                }
            });
        });
        childrenTree.forEach( (k, v) -> {
            System.out.println("********* " + k);
            System.out.println(v + "\n\n");
        });
        System.out.println("========================= done =========================");
    }

    private static class SimpleDependencyNode {
        String groupId;
        String artifactId;
        String version;
        List<SimpleDependencyNode> children = new ArrayList<>();

        public SimpleDependencyNode(DependencyNode node) {
            groupId = node.getGroupId();
            artifactId = node.getArtifactId();
            version = node.getVersion();
        }

        @Override
        public String toString() {
            return groupId+":"+artifactId+":"+version;
        }
        private void addChild(SimpleDependencyNode node) {
            children.add(node);
        }
    }

    private static String simpleRepresentation(DependencyNode node) {
        return node.getGroupId()+":"+node.getArtifactId()+":"+node.getVersion();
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