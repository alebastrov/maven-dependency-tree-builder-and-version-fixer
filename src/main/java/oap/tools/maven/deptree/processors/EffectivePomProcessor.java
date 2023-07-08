package oap.tools.maven.deptree.processors;


import oap.tools.maven.deptree.core.AbstractParser;
import oap.tools.maven.deptree.core.DependencyNode;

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
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//mvn help:effective-pom -Dverbose


/**
 * <!-- Effective POM for project 'oap:oap-ws-account:jar:18.13.0.33'          -->
 *         or might be splitted to several rows like below
 * <!-- Effective POM for project                                              -->
 * <!-- 'oap:oap-storage-dynamo-client:jar:18.10.2.13'                         -->
 * <properties>
 *   ...
 *   <oap-ws.project.version>18.13.0.33</oap-ws.project.version>  <!-- oap:oap-ws-parent:${oap-ws.project.version}, line 74 -->
 *   <oap.deps.oap.version>18.11.5.23</oap.deps.oap.version>  <!-- oap:oap-ws-parent:${oap-ws.project.version}, line 75 -->
 *   <oap.deps.mail.version>18.6.1.9</oap.deps.mail.version>  <!-- oap:oap-ws-parent:${oap-ws.project.version}, line 77 -->
 *   <oap.deps.storage.version>18.10.2.13</oap.deps.storage.version>  <!-- oap:oap-ws-parent:${oap-ws.project.version}, line 78 -->
 * </properties>
 *   <dependencies>
 *       <dependency>
 *         <groupId>oap</groupId>  <!-- oap:oap-ws-account:${oap-ws.project.version}, line 63 -->
 *         <artifactId>oap-mail</artifactId>  <!-- oap:oap-ws-account:${oap-ws.project.version}, line 64 -->
 *         <version>18.6.1.9</version>  <!-- oap:oap-ws-account:${oap-ws.project.version}, line 65 -->
 *       </dependency>
 *       <dependency>
 *         <groupId>oap</groupId>  <!-- oap:oap-ws-account:${oap-ws.project.version}, line 68 -->
 *         <artifactId>oap-storage</artifactId>  <!-- oap:oap-ws-account:${oap-ws.project.version}, line 69 -->
 *         <version>18.10.2.13</version>  <!-- oap:oap-ws-account:${oap-ws.project.version}, line 70 -->
 *       </dependency>
 *   </dependencies>
 */
public class EffectivePomProcessor {
    private static Pattern effectivePomPropertyPattern = Pattern.compile("<([^>]++)>\\s*([^<]++)\\s*</\\1>\\s++<!--\\s++([^, ]++),\\s++line\\s++\\d++\\s+-->");
    private boolean effectivePomForProject = false;
    private StringBuilder effectivePomForProjectLines = new StringBuilder();

    public void processEffectivePom(String[] args) throws Exception {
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

        AtomicBoolean endMarkerReached = new AtomicBoolean();
        while((line = br.readLine()) != null) {
            //<!-- Effective POM for project 'oap:oap-ws-account:jar:18.13.0.33'          -->
            //or splitted in several rows
            moduleName = getModuleName(line, moduleName, endMarkerReached);

            if (line.contains("<plugins>") ||
                    line.contains("pluginManagement") ||
                    line.contains("<build>")) endMarkerReached.set(true);
            if ( endMarkerReached.get() ) continue;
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
        Map<String, SimpleDependencyNode> childrenTree = new HashMap<>();

        finalDependencies.forEach( (module, deps) -> {
            SimpleDependencyNode moduleNode = new SimpleDependencyNode(AbstractParser.parseArtifactString(module));
            deps.forEach( dep -> {
                if (groupsToBuildTree.contains(dep.getGroupId())) {
                    var node = childrenTree.get(moduleNode.toString());
                    if (node == null) {
                        node = moduleNode;
                        childrenTree.put(moduleNode.toString(), moduleNode);
                    }
                    var depNode = childrenTree.get(simpleRepresentation(dep));
                    if (depNode == null) {
                        depNode = new SimpleDependencyNode(dep);
                        childrenTree.put(depNode.toString(), depNode);
                    }
                    //if parent differs from current parent
                    node.addChild(depNode);
                }
            });
        });
        childrenTree.forEach( (k, v) -> {
            System.out.println("********* " + k);
            System.out.println(v.toStringWithChildren(0) + "\n\n");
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

        public String toStringWithChildren(int depth) {
            StringBuilder nodes = new StringBuilder();
            children.forEach( node -> {
                nodes.append("\t".repeat(depth + 1)).append(node.toStringWithChildren(depth + 1));
            });
            return "\t".repeat(depth) + toString() + "\n" + nodes;
        }
    }

    private static String simpleRepresentation(DependencyNode node) {
        return node.getGroupId()+":"+node.getArtifactId()+":"+node.getVersion();
    }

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
    private String getModuleName(String line, String moduleName, AtomicBoolean endMarkerReached) {
        if (line.contains("Effective POM for project")) {
            line = line.replace("<!-- Effective POM for project ", "<!-- ").trim();
            effectivePomForProject = true;
            endMarkerReached.set(false);
        }
        if (effectivePomForProject &&
                line.contains("<!-- ====================================================================== -->")) {
            effectivePomForProject = false;
            String result = effectivePomForProjectLines.toString().replaceFirst("^\\s*(<!--\\s*)?'", "").replaceFirst("'(\\s*-->)?\\s*$", "");
            effectivePomForProjectLines.setLength(0);
            return result;
        }
        if (effectivePomForProject) {
            String row = line.replaceFirst("^\\s*+<!--\\s*+", "").replaceFirst("\\s*+-->\\s*+$", "");
            effectivePomForProjectLines.append(row.trim());
        }
        return moduleName;
    }
}
