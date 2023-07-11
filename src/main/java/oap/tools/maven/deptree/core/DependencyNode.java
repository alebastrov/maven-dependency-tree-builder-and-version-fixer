/**
 * Copyright 2011 Alexandre Dutra
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 */
package oap.tools.maven.deptree.core;

import oap.tools.maven.deptree.processors.helpers.EffectivePomProperty;

import java.io.Serializable;
import java.util.LinkedList;
import java.util.List;


/**
 * This class represents a node in the Maven Dependency Tree.
 * @author Alexandre Dutra
 *
 */
public class DependencyNode implements Serializable {

    /**
     * 
     */
    private static final long serialVersionUID = 5530155206443082802L;

    private final String groupId;

    private final String artifactId;

    private final String packaging;

    private final String classifier;

    private final String version;

    private final String scope;

    private final String description;

    private final boolean omitted;

    private DependencyNode parent;

    private String commentLineForVersion;

    private final LinkedList<DependencyNode> childNodes = new LinkedList<>();

    public DependencyNode(
        final String groupId,
        final String artifactId,
        final String packaging,
        final String classifier,
        final String version,
        final String scope,
        final String description,
        boolean omitted) {
        super();
        this.groupId = groupId;
        this.artifactId = artifactId;
        this.packaging = packaging;
        this.classifier = classifier;
        this.version = version;
        this.scope = scope;
        this.description = description;
        this.omitted = omitted;
    }

    /**
     * This method takes given several lines containing dependency like below and produces DependencyNode
     *  <dependency>
     *         <groupId>oap</groupId>  <!-- oap:oap-storage-dynamo-client:${oap-storage.project.version}, line 95 -->
     *         <artifactId>oap-stdlib</artifactId>  <!-- oap:oap-storage-dynamo-client:${oap-storage.project.version}, line 96 -->
     *         <version>18.11.5.23</version>  <!-- oap:oap-storage-dynamo-client:${oap-storage.project.version}, line 97 -->
     *  </dependency>
     *
     *  Note: it ignores all additional properties like exclusions, scope, etc
     * @param depLines
     * @return
     */
    public static DependencyNode parseDependency(List<String> depLines) {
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
        DependencyNode node = new DependencyNode(groupId.getValue(), artifactId.getValue(), "jar", null, version.getValue(), null, null, false);
        if (version.getLine().length() > 0) node.setCommentLineForVersion(version.getCommentTag() + ", line " + version.getLineNumber());
        return node;
    }

    public String getGroupId() {
        return this.groupId;
    }

    public String getArtifactId() {
        return this.artifactId;
    }

    public String getPackaging() {
        return this.packaging;
    }

    public String getClassifier() {
        return this.classifier;
    }

    public String getVersion() {
        return this.version;
    }

    public String getDescription() {
        return this.description;
    }

    public String getScope() {
        return this.scope;
    }

    public boolean isOmitted() {
        return omitted;
    }

    public DependencyNode getParent() {
        return parent;
    }

    public LinkedList<DependencyNode> getChildNodes() {
        return this.childNodes;
    }

    public boolean addChildNode(final DependencyNode o) {
        o.parent = this;
        return this.childNodes.add(o);
    }

    public boolean remove(final DependencyNode o) {
        return this.childNodes.remove(o);
    }

    public DependencyNode getChildNode(int index) {
        return childNodes.get(index);
    }

    public DependencyNode getFirstChildNode() {
        return childNodes.getFirst();
    }

    public DependencyNode getLastChildNode() {
        return childNodes.getLast();
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((artifactId == null) ? 0 : artifactId.hashCode());
        result = prime * result + ((childNodes == null) ? 0 : childNodes.hashCode());
        result = prime * result + ((classifier == null) ? 0 : classifier.hashCode());
        result = prime * result + ((description == null) ? 0 : description.hashCode());
        result = prime * result + ((groupId == null) ? 0 : groupId.hashCode());
        result = prime * result + (omitted ? 1231 : 1237);
        result = prime * result + ((packaging == null) ? 0 : packaging.hashCode());
        result = prime * result + ((scope == null) ? 0 : scope.hashCode());
        result = prime * result + ((version == null) ? 0 : version.hashCode());
        return result;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        DependencyNode other = (DependencyNode) obj;
        if (artifactId == null) {
            if (other.artifactId != null) {
                return false;
            }
        } else if (!artifactId.equals(other.artifactId)) {
            return false;
        }
        if (childNodes == null) {
            if (other.childNodes != null) {
                return false;
            }
        } else if (!childNodes.equals(other.childNodes)) {
            return false;
        }
        if (classifier == null) {
            if (other.classifier != null) {
                return false;
            }
        } else if (!classifier.equals(other.classifier)) {
            return false;
        }
        if (description == null) {
            if (other.description != null) {
                return false;
            }
        } else if (!description.equals(other.description)) {
            return false;
        }
        if (groupId == null) {
            if (other.groupId != null) {
                return false;
            }
        } else if (!groupId.equals(other.groupId)) {
            return false;
        }
        if (omitted != other.omitted) {
            return false;
        }
        if (packaging == null) {
            if (other.packaging != null) {
                return false;
            }
        } else if (!packaging.equals(other.packaging)) {
            return false;
        }
        if (scope == null) {
            if (other.scope != null) {
                return false;
            }
        } else if (!scope.equals(other.scope)) {
            return false;
        }
        if (version == null) {
            if (other.version != null) {
                return false;
            }
        } else if (!version.equals(other.version)) {
            return false;
        }
        return true;
    }

    @Override
    public DependencyNode clone() {
        final DependencyNode clone = new DependencyNode(
            this.groupId,
            this.artifactId,
            this.packaging,
            this.classifier,
            this.version,
            this.scope,
            this.description,
            this.omitted
        );
        for (final DependencyNode childNode : this.childNodes) {
            clone.addChildNode(childNode.clone());
        }
        //the clone has no parent
        return clone;
    }

    @Override
    public String toString() {
        StandardTextVisitor visitor = new StandardTextVisitor();
        //consider the current node as a root node
        visitor.visit(this.parent == null ? this : this.clone());
        return visitor.toString();
    }

    public String getArtifactCanonicalForm() {
        final StringBuilder builder = new StringBuilder();
        if(omitted) {
            builder.append("(");
        }
        builder.append(this.groupId);
        builder.append(":");
        builder.append(this.artifactId);
        builder.append(":");
        builder.append(this.packaging);
        if(this.classifier != null) {
            builder.append(":");
            builder.append(this.classifier);
        }
        builder.append(":");
        builder.append(this.version);
        if(this.scope != null) {
            builder.append(":");
            builder.append(this.scope);
        }
        if(omitted) {
            builder.append(" - ");
            builder.append(this.description);
            builder.append(")");
        } else if(this.description != null) {
            builder.append(" (");
            builder.append(this.description);
            builder.append(")");
        }
        return builder.toString();
    }

    public void walkTree(Visitor visitor) throws VisitException {
        visitor.visit(this);
        VisitException[] exceptions = new VisitException[1];
        this.childNodes.forEach( child -> {
            try {
                child.walkTree(visitor);
            } catch (VisitException e) {
                if (exceptions[0] == null) exceptions[0] = e;
            }
        });
        if(exceptions[0] != null) throw exceptions[0];
    }

    public String getCommentLineForVersion() {
        return commentLineForVersion;
    }

    public void setCommentLineForVersion(String commentLineForVersion) {
        this.commentLineForVersion = commentLineForVersion;
    }

    public String simpleRepresentation() {
        return getGroupId()+":"+getArtifactId()+":"+getVersion();
    }
}
