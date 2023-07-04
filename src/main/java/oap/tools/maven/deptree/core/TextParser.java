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

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TextParser extends AbstractLineBasedParser {

    public DependencyNode parseWithOneRoot(Reader reader) throws ParseException {
        List<DependencyNode> roots = parse(reader);
        DependencyNode root = new DependencyNode("parent",
        "parent",
        "pom",
        null,
        null,
        "compile",
        null,
        true);
        roots.forEach( child -> root.addChildNode(child) );
        return root;
    }
    public List<DependencyNode> parse(Reader reader) throws ParseException {
        final List<DependencyNode> nodes = new ArrayList<>();
        try {
            Map<ProjectModule, List<String>> moduleListMap = splitLines(reader);
            moduleListMap.values().forEach( list -> {
                this.lines = new ArrayList<>(list);
                this.lineIndex = 0;
                if(!lines.isEmpty()) {
                    DependencyNode node = parseInternal(0);
                    nodes.add(node);
                }
            });

        } catch (IOException e) {
            throw new ParseException(e);
        }
        //combine into parent

        return nodes;
    }

    private DependencyNode parseInternal(final int depth){

        //current node
        final DependencyNode node = this.parseLine();

        this.lineIndex++;

        //children
        while (this.lineIndex < this.lines.size() && this.computeDepth(this.lines.get(this.lineIndex)) > depth) {
            final DependencyNode child = this.parseInternal(depth + 1);
            if(node != null) {
                node.addChildNode(child);
            }
        }
        return node;

    }

    private int computeDepth(final String line) {
        return getArtifactIndex(line)/3;
    }

    /**
     * sample lineIndex structure:
     * <pre>|  |  \- org.apache.activemq:activeio-core:test-jar:tests:3.1.0:compile</pre>
     * @return
     */
    private DependencyNode parseLine() {
        String line = this.lines.get(this.lineIndex);
        String artifact;
        if(line.contains("active project artifact:")) {
            artifact = extractActiveProjectArtifact();
        } else {
            artifact = extractArtifact(line);
        }
        return parseArtifactString(artifact);
    }

    private String extractArtifact(String line) {
        return line.substring(getArtifactIndex(line));
    }

    private int getArtifactIndex(final String line) {
        for (int i = 0; i < line.length(); i++) {
            final char c = line.charAt(i);
            switch (c){
                case ' '://whitespace, standard and extended
                case '|'://standard
                case '+'://standard
                case '\\'://standard
                case '-'://standard
                case '³'://extended
                case 'Ã'://extended
                case 'Ä'://extended
                case 'À'://extended
                    continue;
                default:
                    return i;
            }
        }
        return -1;
    }

    /**
     * if line like below - the next lines should be processed
     * [INFO] --- maven-dependency-plugin:2.8:tree ...
     * the end marker - empty line like below
     * [INFO]
     */
    private boolean skippable = true;

    Pattern subModulePattern = Pattern.compile(".*?-------------------------<(\\s[^ ]+:[^ ]+)\s>-------------------------$");
    Pattern startPattern = Pattern.compile(".*?---\\smaven-dependency-plugin:\\d+\\.\\d+:tree\\s+(.*)");
    /**
     * each nodule is generated with lines like below
     * [INFO]
     * [INFO] -------------------------< oap:oap-ws-sso-api >-------------------------
     * main module is generated with line below, where head name is 'oap-ws' after @ character
     * [INFO] --- maven-dependency-plugin:2.8:tree (default-cli) @ oap-ws ---
     *
     * @param line
     * @return projectModule containing 'oap:oap-ws-sso-api'
     */
    @Override
    public ProjectModule detectProjectModule(String line) {
        //check for sub-module
        Matcher subModuleMatcher = subModulePattern.matcher(line);
        if (subModuleMatcher.matches()) {
            String headerName = subModuleMatcher.group(1).trim();
            return new ProjectModule(headerName);
        }
        Matcher startMatcher = startPattern.matcher(line);
        if (startMatcher.matches()) {
            String headerName = startMatcher.group(1).split("@")[1].replace("---","").trim();
            return new ProjectModule(headerName);
        }
        return null;
    }

    @Override
    public boolean isSkippable(String line) {
        if ( startPattern.matcher(line).matches() ) {
            skippable = false;
            return true;
        }
        if ( !skippable ) {
            if (line.matches(".*?\s++$")) {
                skippable = true;
            }
        }
        return skippable;
    }

    boolean isPomMarker = false;
    boolean isJarMarker = false;
    /**
     * non-parent modules have line before
     * --------------------------------[ pom ]---------------------------------
     * i.e. all lines before this might be ignored at all
     * @param line
     * @return
     */
    public boolean isPomMarker(String line) {
        if (line.contains("--------------------------------[ pom ]---------------------------------")) {
            isPomMarker = true;
        }
        return isPomMarker;
    }

    public boolean isJarMarker(String line) {
        if (line.contains("--------------------------------[ jar ]---------------------------------")) {
            isJarMarker = true;
        }
        return isJarMarker;
    }


}
