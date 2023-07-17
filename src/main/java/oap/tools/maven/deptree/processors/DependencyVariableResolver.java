package oap.tools.maven.deptree.processors;


import oap.tools.maven.deptree.core.DependencyNode;
import oap.tools.maven.deptree.processors.helpers.ArtifactVersionComparator;
import oap.tools.maven.deptree.processors.helpers.ArtifactVersionReplacer;
import oap.tools.maven.deptree.processors.helpers.EffectivePomProperty;
import oap.tools.maven.deptree.processors.helpers.Location;
import oap.tools.maven.deptree.processors.helpers.TagWhere;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * This class resolves variables for dependency in pom.xml file, if they are written as a variable, for instance
 * <dependency>
 *       <groupId>oap</groupId>
 *       <artifactId>oap-storage-mongo</artifactId>
 *       <version>${opastor}</version>
 * </dependency>
 *  We can see ${opastor} variable which is being resolved by maven processor.
 *  Effective pom shows it as '17.10.1.4' version (see below), how does it resolve?
 * <dependency>
 *       <groupId>oap</groupId>  <!-- oap:oap-stats-db-master:${oap-statsdb.project.version}, line 29 -->
 *       <artifactId>oap-storage-mongo</artifactId>  <!-- oap:oap-stats-db-master:${oap-statsdb.project.version}, line 30 -->
 *       <version>17.10.1.4</version>  <!-- oap:oap-stats-db-master:${oap-statsdb.project.version}, line 31 -->
 *       <scope>compile</scope>
 * </dependency>
 *
 * in effective pom.xml we can see across <version>17.10.1.4</version> html comment
 * <!-- oap:oap-stats-db-master:${oap-statsdb.project.version}, line 31 -->
 * according to original pom.xml, 31 line is a backreference to: <version>${opastor}</version>
 * to reveal where 'opastor' is defined let's climb up on pom.xml files
 * somewhere among pom.xml files we will finally see:
 * <properties>
 *     ...
 *     <opastor>17.10.1.4</opastor>
 *     ...
 * </properties>
 *
 * That processor generates map, which describes versions, locations for them and artifact.
 * artifact(groupId:artifactId:version) -> location(pom.file, line number, PROPERTY|VERSION)
 * for example
 * oap:oap-statsdb-mongo:17.10.1.4 -> /stats-db-master/pom.xml; 31; VARIABLE (like "<opastor>17.10.1.4</opastor>")
 * oap:oap-statsdb-mongo:18.11.2.1 -> /stats-db-master/pom.xml; 33; VERSION (like "<version>18.11.2.1</version>")
 *
 * USAGE: Just run 'readPom(root)' method. then call 'resolve(artifact)'
 */
public class DependencyVariableResolver {
    private Map<String, Set<Location>> locationsByArtifacts = new HashMap();
    private Map<String, Set<EffectivePomProperty>> artifactsToFiles = new HashMap<>();
    private Map<String, String> latestVersionByArtifact = new TreeMap<>();
    private Set<String> processed = new HashSet<>();

    /**
     * Returns all locations of given artifact in form 'groupId:artifactId:jar:version'
     * @param artifact
     * @return
     */
    public Set<Location> resolve(String artifact) {
        return locationsByArtifacts.get(artifact);
    }

    /**
     * Walks through artifact with given "groupId:artifactId" and consumes each
     * @param groupAndArtifact
     * @param consumer
     */
    public ConsumeResult forGroupAndArtifact(String groupAndArtifact, BiConsumer<String, Location> consumer) {
        ConsumeResult[] result = new ConsumeResult[1];
        result[0] = ConsumeResult.NOT_FOUND;
        TreeMap<String, Set<Location>> sortedMap = new TreeMap<>();
        sortedMap.putAll( locationsByArtifacts );
        sortedMap.forEach( (key, value) -> {
            if (key.startsWith(groupAndArtifact)) {
                result[0] = ConsumeResult.CONSUMED;
                if (value.isEmpty()) result[0] = ConsumeResult.EMPTY;
                else value.forEach( loc -> consumer.accept(key, loc));
            }
        });
        return result[0];
    }

    public static enum ConsumeResult {
        CONSUMED, EMPTY, NOT_FOUND;
    }

    /**
     * scans all pom files and generates map like below,
     * oap:oap-maven-plugin -> path1
     * oap:oap-dictionary-maven -> path2
     *
     * @param rootFolder
     */
    public Map<String, String> scanPoms(Path rootFolder, Map<String, Set<EffectivePomProperty>> variables) throws IOException {
        Map<String, String> result = new HashMap<>();
        Files.walkFileTree(rootFolder, new SimpleFileVisitor<>() {
                    @Override
                    public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                        if (file.toString().endsWith("effective.pom.txt")) {
                            String pomPath = file.getParent().toAbsolutePath().toString();
                            readPropertiesUpToRoot(variables, pomPath, result);
                        }
                        return FileVisitResult.CONTINUE;
                    }
        });
        return result;
    }

    private void readPropertiesUpToRoot(Map<String, Set<EffectivePomProperty>> variables, String pomPath, Map<String, String> artifactsToFiles) {
        String pomFilePath = pomPath + "/pom.xml";
        File file = new File(pomFilePath);
        if (!file.exists() || file.isDirectory()) return;
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            DocumentBuilder db = dbf.newDocumentBuilder();

            Document doc = db.parse(pomFilePath);
            Element document = doc.getDocumentElement();
            document.normalize();

            XPathFactory xpathFactory = XPathFactory.newInstance();
            XPath xpath = xpathFactory.newXPath();

            String groupId = (String) xpath.compile("/project/groupId/text()").evaluate(doc, XPathConstants.STRING);
            String artifactId = (String) xpath.compile("/project/artifactId/text()").evaluate(doc, XPathConstants.STRING);
            if (groupId.isEmpty()) {
                groupId = (String) xpath.compile("/project/parent/groupId/text()").evaluate(doc, XPathConstants.STRING);
            }
            if (artifactId.isEmpty()) {
                artifactId = (String) xpath.compile("/project/parent/artifactId/text()").evaluate(doc, XPathConstants.STRING);
            }
            if (!processed.add( groupId + ":" + artifactId)) return;
            scanNodes(doc, "project", elementProject -> {
                scanNodes(elementProject, "properties", elementProperties -> {
                    Set<EffectivePomProperty> vars = variables.computeIfAbsent(pomFilePath, k -> new LinkedHashSet<>());
                    scanNodes(elementProperties, null, property -> {
                        EffectivePomProperty prop = new EffectivePomProperty();
                        prop.setName(property.getTagName().trim());
                        prop.setValue(property.getTextContent().trim());
                        prop.setLine("<"+prop.getName()+">"+prop.getValue()+"</"+prop.getName()+">");
                        vars.add(prop);
                    });
                });
            });
            artifactsToFiles.put(groupId+":"+artifactId, pomFilePath);
            readPropertiesUpToRoot(variables, new File(pomPath).getParent(), artifactsToFiles);
        } catch (Exception ex){
            throw new RuntimeException( ex );
        }
    }

    /**
     * Main point of class.
     * Reads a pom file and creates a location for it, put that location into map.
     *
     * @param rootFolder
     */
    public void readPom(Path rootFolder) throws IOException {
        var linksToPoms = scanPoms(rootFolder, artifactsToFiles);
        List<EffectivePomProperty> allProperties = new ArrayList();
        Files.walkFileTree(rootFolder, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if(file.toString().contains("/target/") || file.toString().contains("/src/")){
                    System.out.println("Skipping effective pom.xml file for " + file.toString());
                    return FileVisitResult.CONTINUE;
                }
                if (file.toString().endsWith("effective.pom.txt")) {
                    System.out.println("Reading effective pom.xml file for " + file.toString());

                    Tuple<Document, Element> documentElementTuple = getDocumentFromEffectivePom(file.toString());
                    try {
                        Document doc = documentElementTuple.getFirst();
                        XPathFactory xpathFactory = XPathFactory.newInstance();
                        XPath xpath = xpathFactory.newXPath();

                        NodeList properties = (NodeList) xpath.compile("/project/properties/*").evaluate(doc, XPathConstants.NODESET);
                        AtomicInteger counter = new AtomicInteger();
                        scanNodes(properties, propertyNode -> {
                            var property = new EffectivePomProperty();
                            property.setName(getTextFromXpath(xpath, "name()", propertyNode));
                            property.setValue(getTextFromXpath(xpath, "text()", propertyNode));
                            String comment = getTextFromXpath(xpath, "../comment()["+counter.incrementAndGet()+"]", propertyNode);
                            property.setLine("<"+property.getName()+">" + property.getValue() + "</"+property.getName()+"> <!-- " + comment + " -->");
                            if (comment.contains(", line")) property.setLineNumber(Integer.parseInt(comment.split(", line")[1].trim()));
                            allProperties.add(property);
                        });

                        NodeList dependencies = (NodeList) xpath.compile("/project/dependencies/dependency").evaluate(doc, XPathConstants.NODESET);
                        scanNodes(dependencies, dependencyNode -> {
                            String groupId = getTextFromXpath(xpath, "groupId/text()", dependencyNode);
                            String artifactId = getTextFromXpath(xpath, "artifactId/text()", dependencyNode);
                            String version = getTextFromXpath(xpath, "version/text()", dependencyNode);
                            String commentLineForVersion = getTextFromXpath(xpath, "comment()[3]", dependencyNode);
                            DependencyNode dependency = new DependencyNode(groupId, artifactId, "jar", null, version, null, null, false);
                            if (commentLineForVersion.length() > 0) dependency.setCommentLineForVersion(commentLineForVersion);

                            var path = Path.of(file.getParent().toAbsolutePath().toString() + "/pom.xml");
                            int lineNumber = Integer.parseInt(dependency.getCommentLineForVersion().split(",\\s++line\\s++")[1]);
                            var location = getArtifact(dependency.getCommentLineForVersion(), path, lineNumber);
                            String[] artifact = dependency.getCommentLineForVersion().split(":");
                            location.setPathToPom(Path.of(linksToPoms.get(artifact[0] + ":" + artifact[1])));
                            Set<Location> locations = locationsByArtifacts.computeIfAbsent(dependency.getArtifactCanonicalForm(), k -> new LinkedHashSet<>());
                            locations.add(location);
                        });

                    } catch (Exception ex) {
                        throw new RuntimeException(ex);
                    }

                    // resolving here - is a location to var in <property> or in <version>
                    locationsByArtifacts.forEach( (key, list)-> {
                        for (Location value : list) {
                            if (value.getWhere() == TagWhere.VARIABLE) {
                                //need additional resolving in original pom
                                String row = getLineWithVersionTag(value.getPathToPom(), value.getLineNumber());
                                if (row.contains("<version>${") && row.contains("}</version>")) {
                                    String variable = row.replaceAll(".*?<version>\\$\\{([^}<]++)\\}</version>.*", "$1");
                                    value.setVariableName(variable);
                                } else {
                                    value.setWhere(TagWhere.VERSION);
                                }
                            }
                        }
                    });
                }
                return FileVisitResult.CONTINUE;
            }
        });

        // resolving phase 2 here - climb up to find <property> for variables
        locationsByArtifacts.forEach( (key, list)-> {
            Set<Location> uniqueLocations = new HashSet<>();
            for (Location value : list) {
                if (value.getWhere() == TagWhere.VARIABLE) {
                    Tuple<String, Set<EffectivePomProperty>> propertySet = getPropertySet(value.getPathToPom().toString());

                    Optional<EffectivePomProperty> variable = propertySet.getSecond()
                            .stream()
                            .filter( effectivePomProperty -> effectivePomProperty.getName().equals(value.getVariableName()))
                            .findFirst();
                    if (variable.isPresent()) {
                        value.setPathToPom(Path.of(propertySet.getFirst()));
                        value.setLineNumber(0);
                        uniqueLocations.add(value);
                    }
                }
                else {
                    uniqueLocations.add(value);
                }
            }
            locationsByArtifacts.put(key, uniqueLocations);
        });
        //collect versions of artifact
        Map<String, List<String>> versionsByArtifact = new HashMap<>();
        locationsByArtifacts.forEach((key,value) -> {
            String[] artifact = key.split(":");
            List<String> versions = versionsByArtifact.computeIfAbsent(artifact[0] + ":" + artifact[1], k -> new ArrayList<>());
            versions.add(artifact[3]);
        });
        //collect latest versions
        versionsByArtifact.forEach((key,value) -> {
            if (!value.isEmpty()) {
                value.sort(ArtifactVersionComparator.getInstance());
                latestVersionByArtifact.put(key, value.get(value.size() - 1));
            }
        });
        System.out.println("======================= latest artifacts ========================");
        latestVersionByArtifact.forEach((key,value) -> {
            System.out.println("Latest:\t" + key + ":" + value);
        });
        System.out.println("====================== duplicated artifacts ======================");
        locationsByArtifacts.forEach((key,value)->{
            if (value.size() > 1) {
                value.forEach( loc -> System.out.println("Duplicated: " + key + " -> " + loc));
            }
        });
        Map<String, List<Tripple>> modificationsByFile = new HashMap<>();
        System.out.println("====================== not latest artifacts ======================");
        locationsByArtifacts.forEach((key,value)->{
                value.forEach( loc -> {
                    String[] artifact = key.split(":");
                    String version = latestVersionByArtifact.get(artifact[0]+":"+artifact[1]);
                    if( !key.split(":")[3].equals(version)) {
                        System.out.println("Update artifact: " + key + " to version "+version+" at " + loc);
                        List<Tripple> locs = modificationsByFile.computeIfAbsent(loc.getPathToPom().toString(), k -> new ArrayList<>());
                        Tripple tripple = new Tripple();
                        tripple.newVersion = version;
                        tripple.artifact = key;
                        tripple.location = loc;
                        locs.add(tripple);
                    }
                });
        });
        System.out.println("======================= updating artifacts =======================");
        Set<String> modifiedPomMinorVersions = new HashSet<>();
        modificationsByFile.forEach((key,value) -> {
            var replacer = new ArtifactVersionReplacer(Path.of(key));
            replacer.minorVersionOfProjectInPomModified = modifiedPomMinorVersions;
            try {
                replacer.openForModifications();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            value.forEach(t -> {
                try {
                    replacer.replace(t.artifact, t.location, t.newVersion);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            try {
                replacer.close();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            System.out.println("Updated "+ key + " with " + value.size() + " modifications");
        });
        System.out.println("===================== variables for artifacts ====================");
        locationsByArtifacts.forEach((key,value)->{
            if (key.contains("lombok")) {
                value.forEach( loc -> System.out.println("Resolved: " + key + " -> " + loc));
            }
        });
        System.out.println("=============================== done =============================");
    }

    public static String getTextFromXpath(XPath xpath, String expression, Element root) {
        try {
            String evaluated = (String) xpath.compile(expression).evaluate(root, XPathConstants.STRING);
            return evaluated.trim();
        } catch (XPathExpressionException e) {
            throw new RuntimeException("Expression " + expression + " failed.", e);
        }
    }

    static class Tripple {
        String artifact;
        String newVersion;
        Location location;
    }

    static class Tuple<T,V> {
        private final T first;
        private final V second;

        public Tuple(T first, V second) {
            this.first = first;
            this.second = second;
        }

        public T getFirst() {
            return first;
        }

        public V getSecond() {
            return second;
        }
    }

    private Tuple<String, Set<EffectivePomProperty>> getPropertySet(String path) {
        String pathWhereFound = path;
        Set<EffectivePomProperty> result = artifactsToFiles.get(path);
        while(result == null) {
            File parentFile = new File(path).getParentFile();
            if (parentFile == null) break;
            path = parentFile +"/pom.xml";
            pathWhereFound = path;
            result = artifactsToFiles.get(path);
            path = parentFile.getAbsolutePath();
        }
        return new Tuple<>(pathWhereFound, result);
    }

    private static final Pattern VALID_XML_TAG = Pattern.compile("\\s*+<([^>]++)>([^<]++)</\\1>\\s*+(<!--.*?-->)?\\s*+");
    /** Reads file and gets the row (single or several) which has given number
     * If row does not contain valid XML element, it reads next lines till the tag is closed
     * For instance for given file and line 3 it returns <version>${oap.deps.lombok}</version>
     * 1:   <groupId>org.projectlombok</groupId>
     * 2:   <artifactId>lombok</artifactId>
     * 3:   <version>
     * 4:       ${oap.deps.lombok}
     * 5:   </version>
     *
     * @param pathToPom
     * @param lineNumber
     * @return
     */
    private String getLineWithVersionTag(Path pathToPom, int lineNumber) {
        StringBuilder result = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream( pathToPom.toFile() ), "UTF-8"));) {
            String line;
            int lineCounter = 0;
            while ((line = br.readLine()) != null) {
                lineCounter++;
                if (lineCounter == lineNumber) {
                    //check if line contains valid XML fragment
                    Matcher matcher = VALID_XML_TAG.matcher(line.trim());
                    if (matcher.find()) return line;
                    result.append(line.trim());
                }
                //looking for closing tag
                if (lineCounter > lineNumber) {
                    int index = line.trim().indexOf("</version>");
                    if (index >= 0) {
                        result.append(line.trim().substring(0, index +"</version>".length()));
                        break;
                    }
                    result.append(line.trim());
                }
            }
        } catch (IOException ex) {
            throw new RuntimeException("Cannot read file: "+pathToPom.toString(), ex);
        }
        return result.toString();
    }

    /**
     * Returns a first XML tag name from given line,
     * for instance for line <version html="1234"><td>fdfdfd</td>....
     * it returns 'version'
     * @param line
     * @return
     */
    private String getFirstXmlTag(String line) {
        StringBuilder tag = new StringBuilder();
        boolean startTag = false;
        for(char c : line.toCharArray()) {
            if (c == '<') {
                startTag = true;
                continue;
            }
            if (startTag && c == '>') {
                startTag = false;
                continue;
            }
            if (startTag && c == ' ') {
                startTag = false;
                continue;
            }
            if (startTag) tag.append(c);
        }
        return tag.toString();
    }

    /**
     * Resolves
     * oap:oap-stats-db-master:${oap-statsdb.project.version}, line 20
     *
     * @param line
     * @param path
     * @param lineNumber
     * @return resolved artifact 'oap:oap-stats-db-master:17.2.4.1'
     */
    private Location getArtifact(String line, Path path, int lineNumber) {
        String[] elements = line.split(":");
        String var = elements[2].replaceAll(",\\s++line\\s++\\d++", "");
        TagWhere tagWhere = TagWhere.VERSION;
        if (var.startsWith("${") && var.endsWith("}")) {
            tagWhere = TagWhere.VARIABLE;
        }
        return new Location(path, lineNumber, tagWhere);
    }

    public static void scanNodes(Document element, String tag, Consumer<Element> consumer) {
        NodeList propsNodes = element.getElementsByTagName(tag);
        scanNodes(propsNodes, consumer);
    }

    /**
     *
     * @param element
     * @param tag
     * @param consumer
     * @return true if nodes were processed, otherwise returns false
     */
    public static boolean scanNodes(Element element, String tag, Consumer<Element> consumer) {
        NodeList propsNodes = tag == null
                ? element.getChildNodes()
                : element.getElementsByTagName(tag);
        scanNodes(propsNodes, consumer);
        return propsNodes.getLength() > 0;
    }

    public static boolean scanNodes(NodeList nodes, Consumer<Element> consumer) {
        for (int temp = 0; temp < nodes.getLength(); temp++) {
            Node nNode = nodes.item(temp);
            if (nNode.getNodeType() == Node.ELEMENT_NODE) {
                Element elem = (Element) nNode;
                consumer.accept(elem);
            }
        }
        return nodes.getLength() > 0;
    }

    public static Tuple<Document, Element> getDocumentFromEffectivePom(String pathToPom) {
        Document doc = null;
        Element document = null;
        String xml = null;
        try {
            byte[] bytes = Files.readAllBytes(Path.of(pathToPom));
            String nonXml = new String(bytes, StandardCharsets.UTF_8);
            int start = nonXml.indexOf("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
            int end = nonXml.indexOf("</projects>");
            if (end < 0) {
                end = nonXml.indexOf("</project>");
                xml = nonXml.substring(start, end + "</project>".length());
            } else {
                xml = nonXml.substring(start, end + "</projects>".length());
            }
            ByteArrayInputStream bais = new ByteArrayInputStream(xml.getBytes());
            InputSource inputSource = new InputSource(bais);
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            DocumentBuilder db = dbf.newDocumentBuilder();

            doc = db.parse(inputSource);
            document = doc.getDocumentElement();
            document.normalize();
            return new Tuple<>(doc, document);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    public static void main(String[] args) throws IOException {
//        GitHelper.walkAndRunMavenCommands(Path.of("/Users/mac/tmp/checkoutTest/"));

        DependencyVariableResolver resolver = new DependencyVariableResolver();
        resolver.readPom(Path.of("/Users/mac/tmp/checkoutTest/"));

//        resolver.forGroupAndArtifact("", (key,value)->{
//            System.err.println(key + " -> " + value);
//        });
    }

}
