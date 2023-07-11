package oap.tools.maven.deptree.processors.helpers;

import oap.tools.maven.deptree.core.DependencyNode;
import oap.tools.maven.deptree.processors.EffectivePomProcessor;

import java.util.ArrayList;
import java.util.List;

public class SimpleDependencyNode {
    String groupId;
    String artifactId;
    String version;
    List<SimpleDependencyNode> children = new ArrayList<>();

    public SimpleDependencyNode(String groupId, String artifactId, String version) {
        this.groupId = groupId;
        this.artifactId = artifactId;
        this.version = version;
    }

    public SimpleDependencyNode(DependencyNode node) {
        groupId = node.getGroupId();
        artifactId = node.getArtifactId();
        version = node.getVersion();
    }

    @Override
    public String toString() {
        return groupId + ":" + artifactId + ":" + version;
    }

    public void addChild(SimpleDependencyNode node) {
        children.add(node);
    }

    public String toStringWithChildren(int depth) {
        StringBuilder nodes = new StringBuilder();
        children.forEach(node -> {
            nodes.append("\t".repeat(depth + 1)).append(node.toStringWithChildren(depth + 1));
        });
        return "\t".repeat(depth) + toString() + "\n" + nodes;
    }
}
