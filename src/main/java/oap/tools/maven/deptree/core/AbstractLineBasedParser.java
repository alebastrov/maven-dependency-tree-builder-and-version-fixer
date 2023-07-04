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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.apache.commons.lang.StringUtils;

/**
 * Parent class of line-based parsers, i.e., parsers that scan the input line by line.
 * @author Alexandre Dutra
 *
 */
public abstract class AbstractLineBasedParser extends AbstractParser {

    protected int lineIndex = 0;
    protected List<String> lines = new ArrayList<>();


    protected Map<ProjectModule, List<String>> splitLines(final Reader reader) throws IOException {
        Map<ProjectModule, List<String>> result = new LinkedHashMap<>();
        String line = null;
        final BufferedReader br;
        if(reader instanceof BufferedReader) {
            br = (BufferedReader) reader;
        } else {
            br = new BufferedReader(reader);
        }
        List<String> lines = new ArrayList<>();
        boolean isPomMarkerPassed = false;
        boolean isJarMarkerPassed = false;
        String detectedPrefix = "";
        while((line = br.readLine()) != null) {
            ProjectModule projectModule = detectProjectModule(line);
            if (projectModule != null && isPomMarkerPassed && isJarMarkerPassed) {
                lines = new ArrayList<>();
                result.put(projectModule, lines);
            }
            isPomMarkerPassed = isPomMarker(line);
            isJarMarkerPassed = isJarMarker(line);
            if (line.contains("--------------------------------[ jar ]---------------------------------")) {
                detectedPrefix = line.replace("--------------------------------[ jar ]---------------------------------", "");
            }

            if ( isSkippable(line) ) {
                continue;
            }
            if (line.startsWith( detectedPrefix )) {
                lines.add(line.substring(detectedPrefix.length()).trim());
            } else {
                lines.add(line.trim());
            }
        }
        lines = null;
        Map<ProjectModule, List<String>> shortResult = new LinkedHashMap<>();
        result.forEach( ( k,v ) -> {
            if (k.getName().contains(":") || v.isEmpty()) return;
            //detect version number:
            //first line in module has module version across module name and type of output (jar) like below
            //[INFO] oap:oap-ws-sso-api:jar:18.13.0.32
            String firstLine = v.get(0);
            String str = k.getName() + ":jar:";
            int pos = firstLine.indexOf(str);
            if ( pos>0 ) k.setVersion(firstLine.substring(pos+str.length()));
            shortResult.put(k,v);
        });
        return shortResult;
    }

    public abstract boolean isJarMarker(String line);

    public abstract boolean isPomMarker(String line);

    public abstract ProjectModule detectProjectModule(String line);

    public abstract boolean isSkippable(String line);

    /**
     * When doing an install at the same time on a multi-module project, one can get this kind of output:
     * <pre>
     * +- active project artifact:
     *     artifact = active project artifact:
     *     artifact = active project artifact:
     *     artifact = active project artifact:
     *     artifact = active project artifact:
     *     artifact = active project artifact:
     *     artifact = active project artifact:
     *     artifact = active project artifact:
     *     artifact = com.acme.org:foobar:jar:1.0.41-SNAPSHOT:compile;
     *     project: MavenProject: com.acme.org:foobar:1.0.41-SNAPSHOT @ /opt/jenkins/home/jobs/foobar/workspace/trunk/foobar/pom.xml;
     *     project: MavenProject: com.acme.org:foobar:1.0.41-SNAPSHOT @ /opt/jenkins/home/jobs/foobar/workspace/trunk/foobar/pom.xml;
     *     project: MavenProject: com.acme.org:foobar:1.0.41-SNAPSHOT @ /opt/jenkins/home/jobs/foobar/workspace/trunk/foobar/pom.xml;
     *     project: MavenProject: com.acme.org:foobar:1.0.41-SNAPSHOT @ /opt/jenkins/home/jobs/foobar/workspace/trunk/foobar/pom.xml;
     *     project: MavenProject: com.acme.org:foobar:1.0.41-SNAPSHOT @ /opt/jenkins/home/jobs/foobar/workspace/trunk/foobar/pom.xml;
     *     project: MavenProject: com.acme.org:foobar:1.0.41-SNAPSHOT @ /opt/jenkins/home/jobs/foobar/workspace/trunk/foobar/pom.xml;
     *     project: MavenProject: com.acme.org:foobar:1.0.41-SNAPSHOT @ /opt/jenkins/home/jobs/foobar/workspace/trunk/foobar/pom.xml;
     *     project: MavenProject: com.acme.org:foobar:1.0.41-SNAPSHOT @ /opt/jenkins/home/jobs/foobar/workspace/trunk/foobar/pom.xml
     * </pre>
     */
    protected String extractActiveProjectArtifact() {
        String artifact = null;
        //start at next line and consume all lines containing "artifact =" or "project: "; record the last line containing "artifact =".
        boolean artifactFound = false;
        while(this.lineIndex < this.lines.size() - 1) {
            String tempLine = this.lines.get(this.lineIndex + 1);
            boolean artifactLine = !artifactFound && tempLine.contains("artifact = ");
            boolean projectLine = artifactFound && tempLine.contains("project: ");
            if(artifactLine || projectLine) {
                if(tempLine.contains("artifact = ") && ! tempLine.contains("active project artifact:")) {
                    artifact = StringUtils.substringBefore(StringUtils.substringAfter(tempLine, "artifact = "), ";");
                    artifactFound = true;
                }
                this.lineIndex++;
            } else {
                break;
            }
        }
        return artifact;
    }

}