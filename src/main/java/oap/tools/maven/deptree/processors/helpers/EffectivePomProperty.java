package oap.tools.maven.deptree.processors.helpers;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * representation of line:
 * <oap.deps.httpcomponents.version>4.4.16</oap.deps.httpcomponents.version> <!-- oap:oap-ws-parent:${oap-ws.project.version}, line 84 -->
 */
public class EffectivePomProperty {
    private static final Pattern effectivePomPropertyPattern = Pattern.compile("<([^>]++)>\\s*([^<]++)\\s*</\\1>\\s++<!--\\s++([^, ]++),\\s++line\\s++(\\d++)\\s+-->");

    // line itself: <variableName>version</variableName> <!-- <groupId>:<artifactId>:${<variableName>}, line <lineNumber> -->
    String line;
    // <variableName>
    String name;
    // <version>
    String value;
    // <groupId>:<artifactId>
    String dependencyGroupAndArtifact;
    // ${<variableName>}
    String dependencyVariable;
    /**
     * reference to a pom where it is defined
     */
    String commentTag;
    /**
     * reference to line in pom where it is defined
     */
    int lineNumber;

    public EffectivePomProperty() {
    }

    public EffectivePomProperty(String line) {
        this.line = line;
        Matcher matcher = effectivePomPropertyPattern.matcher(line);
        if (!matcher.find()) {
            throw new IllegalArgumentException("Line cannot be parsed:" + line);
        }
        name = matcher.group(1);
        value = matcher.group(2);
        String[] group = matcher.group(3).split(":");
        dependencyGroupAndArtifact = group[0] + ":" + group[1];
        dependencyVariable = group[2];
        commentTag = matcher.group(3);
        lineNumber = Integer.parseInt( matcher.group(4) );
    }

    @Override
    public String toString() {
        //canonical representation;
        return line;
    }

    public String getCommentTag() {
        return commentTag;
    }

    public String getLine() {
        return line;
    }

    public int getLineNumber() {
        return lineNumber;
    }

    public String getName() {
        return name;
    }

    public String getValue() {
        return value;
    }

    public void setLine(String line) {
        this.line = line;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public void setLineNumber(int lineNumber) {
        this.lineNumber = lineNumber;
    }

    public String getDependencyGroupAndArtifact() {
        return dependencyGroupAndArtifact;
    }

    public String getDependencyVariable() {
        return dependencyVariable;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EffectivePomProperty that = (EffectivePomProperty) o;
        return Objects.equals(name, that.name) && Objects.equals(value, that.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, value);
    }
}
