package oap.tools.maven.deptree.processors;


import oap.tools.maven.deptree.core.AbstractParser;
import oap.tools.maven.deptree.core.DependencyNode;
import oap.tools.maven.deptree.processors.helpers.EffectivePomProperty;
import oap.tools.maven.deptree.processors.helpers.SimpleDependencyNode;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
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

    private boolean effectivePomForProject = false;
    private StringBuilder effectivePomForProjectLines = new StringBuilder();
    private Map<String, List<String>> dependencies = new LinkedHashMap<>();
    private Map<String, List<DependencyNode>> finalDependencies = new LinkedHashMap<>();

    private Set<String> groupsToBuildTree = new HashSet<>();
    private boolean useUsualPom;

    public EffectivePomProcessor(Set<String> groupsToBuildTree) {
        this.groupsToBuildTree.addAll(groupsToBuildTree);
    }

    private void clear() {
        effectivePomForProjectLines.setLength(0);
        finalDependencies.clear();
    }

    /**
     * it takes an effective pom, processes it and returns resolved properties as one of result.
     * @param fileName
     * @return
     * @throws Exception
     */
    public Map<String, List<EffectivePomProperty>> processEffectivePom(String fileName) throws IOException {
        clear();
        Map<String, List<EffectivePomProperty>> result = new LinkedHashMap<>();
        try(BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream( fileName ), "UTF-8"));) {
            String line;

            boolean propertiesReading = false;
            boolean dependenciesReading = false;
            String moduleName = "";
            List<EffectivePomProperty> propertiesLines = new ArrayList<>();
            List<String> dependenciesLines = new ArrayList<>();

            AtomicBoolean endMarkerReached = new AtomicBoolean();
            while ((line = br.readLine()) != null) {
                //<!-- Effective POM for project 'oap:oap-ws-account:jar:18.13.0.33'          -->
                //or splitted in several rows
                moduleName = getModuleName(line, moduleName, endMarkerReached);

                if (line.contains("<plugins>") ||
                    line.contains("pluginManagement") ||
                    line.contains("<build>")) endMarkerReached.set(true);
                if (endMarkerReached.get()) continue;
                if (line.contains("<properties>")) {
                    propertiesReading = true;
                    propertiesLines = new ArrayList<>();
                    continue;
                }
                if (line.contains("</properties>")) {
                    propertiesReading = false;
                    result.put(moduleName, propertiesLines);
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
        }
//preprocess dependencies - split to single dependency lines
        dependencies.forEach((key, values) -> {
            List<String> singleDep = new ArrayList<>();
            List<DependencyNode> deps = new ArrayList<>();
            values.forEach( row -> {
                if(row.contains("<dependency>")) return;
                if(row.contains("</dependency>")) {
                    DependencyNode node = parseSingleDependency(singleDep);
                    deps.add(node);
                    singleDep.clear();
                }
                singleDep.add(row);
            });
            finalDependencies.put(key, deps);
        });
        return result;
    }

    protected DependencyNode parseSingleDependency(List<String> singleDep) {
        return DependencyNode.parseDependency(singleDep);
    }

    public Map<String, SimpleDependencyNode> prepareResultingTree(Map<String, SimpleDependencyNode> toFill) {
        Map<String, SimpleDependencyNode> result = new HashMap<>();
        if(toFill != null) result.putAll(toFill);
        finalDependencies.forEach( (module, deps) -> {
            SimpleDependencyNode moduleNode = new SimpleDependencyNode(AbstractParser.parseArtifactString(module));
            deps.forEach( dep -> {
                if (groupsToBuildTree.contains(dep.getGroupId())) {
                    var node = result.get(moduleNode.toString());
                    if (node == null) {
                        node = moduleNode;
                        result.put(moduleNode.toString(), moduleNode);
                    }
                    var depNode = result.get(dep.simpleRepresentation());
                    if (depNode == null) {
                        depNode = new SimpleDependencyNode(dep);
                        result.put(depNode.toString(), depNode);
                    }
                    //if parent differs from current parent
                    node.addChild(depNode);
                }
            });
        });
        return result;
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

    public void useUsualPom(boolean useUsualPom) {
        this.useUsualPom = useUsualPom;
    }
}
