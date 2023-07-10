package oap.tools.maven.deptree.processors.helpers;

import oap.tools.maven.deptree.processors.EffectivePomProcessor;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * representation of line:
 * <oap.deps.httpcomponents.version>4.4.16</oap.deps.httpcomponents.version> <!-- oap:oap-ws-parent:${oap-ws.project.version}, line 84 -->
 */
public class EffectivePomProperty {
    private static Pattern effectivePomPropertyPattern = Pattern.compile("<([^>]++)>\\s*([^<]++)\\s*</\\1>\\s++<!--\\s++([^, ]++),\\s++line\\s++(\\d++)\\s+-->");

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
    /**
     * reference to line in main pom
     */
    int lineNumber;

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
        lineNumber = Integer.parseInt( matcher.group(4) );
    }

    @Override
    public String toString() {
        //canonical representation;
        return line;
    }

    public String getLine() {
        return line;
    }

    public String getName() {
        return name;
    }

    public String getValue() {
        return value;
    }

    public String getDependencyGroupAndArtifact() {
        return dependencyGroupAndArtifact;
    }

    public String getDependencyVariable() {
        return dependencyVariable;
    }
}
