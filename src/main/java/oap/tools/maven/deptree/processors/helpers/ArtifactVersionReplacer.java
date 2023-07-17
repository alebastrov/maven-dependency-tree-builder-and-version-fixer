package oap.tools.maven.deptree.processors.helpers;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Result;
import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static oap.tools.maven.deptree.processors.DependencyVariableResolver.scanNodes;

/**
 * This class takes a location of artifact and replaces its version with given version.
 * USAGE:
 *  - openForModifications()
 *  - replace()
 *  ...
 *  - replace()
 *  - close()
 */
public class ArtifactVersionReplacer implements Closeable, AutoCloseable {
    /**
     * If true the replacer will also leave original pom in .bak file
     */
    private boolean leaveOriginalPom = true;
    /**
     * If true the replacer will update pom minor version across with artifact version updating
     */
    private boolean updatePomMinorVersion = true;
    private Document doc;
    private XPath xpath;
    private final Path pathToPom;
    private boolean ready = false;

    public Set<String> minorVersionOfProjectInPomModified = new HashSet<>();

    public ArtifactVersionReplacer(Path pathToPom) {
        this.pathToPom = pathToPom;
    }

    public static void main(String[] args) throws Exception {
        Location variable = new Location(
                Path.of("/Users/mac/tmp/checkoutTest/oap-ws/oap-ws-openapi-maven-plugin/pom.xml"),
                52,
                TagWhere.VARIABLE
        );
        variable.setVariableName("oap.deps.maven-plugin-annotations.version");


        Location version = new Location(
                Path.of("/Users/mac/tmp/checkoutTest/oap/oap-stdlib/pom.xml"),
                114,
                TagWhere.VERSION
        );
        var replacer = new ArtifactVersionReplacer(variable.getPathToPom());
        replacer.replace("org.apache.maven.plugin-tools:maven-plugin-annotations:jar:3.4", variable, "3.9.0");
        replacer.close();
    }

    public synchronized void openForModifications() throws Exception {
        if (ready) throw new IllegalArgumentException("You cannot call openForModifications twice");
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        DocumentBuilder db = dbf.newDocumentBuilder();

        doc = db.parse(pathToPom.toFile());
        doc.setXmlStandalone(true);
        XPathFactory xpathFactory = XPathFactory.newInstance();
        xpath = xpathFactory.newXPath();
        ready = true;
    }

    public synchronized Element replace(String artifact, Location location, String newVersion) {
        if (!ready) throw new IllegalStateException("Call openForModifications first");
        Element[] result = new Element[1];
        scanNodes(doc, "version", node -> {
            if (updatePomMinorVersion && node.getParentNode().getNodeName().equals("project")) {
                //modify minor version
                String version = node.getTextContent().trim();
                Matcher matcher = Pattern.compile("(.*\\D)(\\d++)(\\D*)").matcher(version);
                if (!matcher.find()) {
                    //<project>
                    //   <version>{$xxxvar}</version>
                    //<properties>
                    //   <xxxvar>1.1.1-SNAPSHOT</xxxvar>
                    replaceVariableInPropertiesWithIncrementing(getVariableName(version));
                    return;
                }
                int verNumber = Integer.parseInt(matcher.group(2)) + 1;
                version = matcher.group(1) + verNumber + matcher.group(3);
                node.setTextContent(version);
                result[0] = node;
                return;
            }
            if (updatePomMinorVersion && node.getParentNode().getNodeName().equals("parent")) {
                String version = null;
                try {
                    version = evaluateNode(xpath, "version/text()", node);
                    String variableName = getVariableName(version);
                    if (variableName == null) {
                        //<parent>
                        //    <groupId>oap</groupId>
                        //    <artifactId>oap-ws-parent</artifactId>
                        //    <version>12.1.2.4</version>
                        //</parent>
                        //we do not have to modify it
                    } else {
                        result[0] = goUpAndIncrementMinorVersionInPomVariable(pathToPom, variableName);
                    }
                } catch (XPathExpressionException e) {
                    throw new RuntimeException(e);
                }
            }
        });
        if (location == null) return result[0];

        replaceVersionForDependency(artifact, location, newVersion);
        return result[0];
    }

    Element replaceVersionForDependency(String artifact, Location location, String newVersion) {
        Element[] result = new Element[1];
        if (location.getWhere() == TagWhere.VERSION) {
            //look for <dependencies>...<dependency>....<version>XXXX</version>
            scanNodes(doc, "version", node -> {
                //check parent is <properties>
                if (node.getParentNode().getNodeName().equals("dependency")) {
                    try {
                        String groupId = evaluateNode(xpath, "groupId/text()", node);
                        String artifactId = evaluateNode(xpath, "artifactId/text()", node);
                        String version = evaluateNode(xpath, "version/text()", node);
                        if ((groupId+":"+artifactId+":"+version).equals(artifact) ||
                            (groupId+":"+artifactId+":jar:"+version).equals(artifact)) {
                            scanNodes(node.getParentNode().getChildNodes(), nodeToReplace->{
                                if (nodeToReplace.getNodeName().equals("version")) {
                                    nodeToReplace.setTextContent(newVersion);
                                    result[0] = nodeToReplace;
                                }
                            });
                        }
                    } catch (XPathExpressionException e) {
                        throw new RuntimeException(e);
                    }
                }
            });
        } else {
            //look for <properties>...<variable>XXXX</variable>
            scanNodes(doc, location.getVariableName(), node -> {
                //check parent is <properties>
                if(node.getParentNode().getNodeName().equals("properties")) {
                    node.setTextContent(newVersion);
                    result[0] = node;
                }
            });
        }
        return result[0];
    }

    //<parent>
    //    <groupId>oap</groupId>
    //    <artifactId>oap-ws-parent</artifactId>
    //    <version>${oap-ws.project.version}</version>
    //</parent>
    private Element goUpAndIncrementMinorVersionInPomVariable(Path pathToPom, String variableName) {
        if (pathToPom.toString().endsWith("pom.xml")) {
            pathToPom = pathToPom.getParent();
        }
        var replacer = createParentReplacer(pathToPom);
        Element result = null;
        try {
            replacer.minorVersionOfProjectInPomModified = minorVersionOfProjectInPomModified;
            replacer.openForModifications();
            result = replacer.replaceMinorVersion(variableName);
            closeInnerReplacer(replacer);
            if(replacer.minorVersionOfProjectInPomModified.isEmpty()) {
                result = goUpAndIncrementMinorVersionInPomVariable(pathToPom.getParent(), variableName);
            }
            return result;
        } catch (Exception e) {
            throw new RuntimeException("Cannot locate a variable " + variableName, e);
        }
    }

    void closeInnerReplacer(ArtifactVersionReplacer replacer) throws IOException {
        replacer.close();
    }

    ArtifactVersionReplacer createParentReplacer(Path pathToPom) {
        return new ArtifactVersionReplacer(getParentPomPath(pathToPom));
    }

    Path getParentPomPath(Path pathToPom) {
        return Path.of(pathToPom.getParent().toString() + "/pom.xml");
    }

    Element replaceMinorVersion(String variableName) {
        if (!updatePomMinorVersion) return null;
        Element[] result = new Element[1];
        //replace in project/properties/xxxVariable
        scanNodes(doc, variableName, propertyNode -> {
            if (propertyNode.getParentNode().getNodeName().equals("properties")) {
                String version = propertyNode.getTextContent().trim();
                Matcher matcher = Pattern.compile("(.*\\D)(\\d++)(\\D*)").matcher(version);
                if (!matcher.find()) {
                    throw new RuntimeException("Unknown value: " + version + " in variable " + variableName + " in " + pathToPom);
                }
                int verNumber = Integer.parseInt(matcher.group(2)) + 1;
                version = matcher.group(1) + verNumber + matcher.group(3);
                if (!minorVersionOfProjectInPomModified.add(pathToPom.toString())) return;
                System.out.println("Incrementing project version in '" + variableName + "' " + propertyNode.getTextContent() + " => " + version + " *1");
                propertyNode.setTextContent(version);
                result[0] = propertyNode;
            }
        });
        return result[0];
    }

    String getVariableName(String version) {
        if (version.startsWith("${") && version.endsWith("}")) {
            return version.replaceFirst("\\$\\{([^}]++)\\}", "$1");
        }
        return null;
    }

    Element replaceVariableInPropertiesWithIncrementing(String variableName) {
        NodeList dependencies = null;
        Element[] result = new Element[1];
        try {
            dependencies = (NodeList) xpath.compile("/project/properties/"+variableName).evaluate(doc, XPathConstants.NODESET);
            scanNodes(dependencies, propertyNode -> {
                if (!minorVersionOfProjectInPomModified.add(pathToPom.toString())) return;
                String version = propertyNode.getTextContent().trim();
                Matcher matcher = Pattern.compile("(.*\\D)(\\d++)(\\D*)").matcher(version);
                if (!matcher.find()) {
                    throw new RuntimeException("Unknown state.... for "+variableName+" in " + pathToPom.toString());
                }
                int verNumber = Integer.parseInt(matcher.group(2)) + 1;
                version = matcher.group(1) + verNumber + matcher.group(3);
                System.out.println("Incrementing project version in '" + variableName + "' " + propertyNode.getTextContent() + " => " + version + " *2");
                propertyNode.setTextContent(version);
                result[0] = propertyNode;
            });
        } catch (XPathExpressionException e) {
            throw new RuntimeException(e);
        }
        return result[0];
    }

    @Override
    public synchronized void close() throws IOException {
        if (!ready) throw new IllegalStateException("You have to call openForModifications first");
        if (leaveOriginalPom) {
            //copy original pom to .bak
            Path copied = Paths.get(pathToPom.toString() + ".bak");
            Files.copy(pathToPom, copied, StandardCopyOption.REPLACE_EXISTING);
        }
        //write back pom.xml
        try {
            Transformer transformer = TransformerFactory.newInstance().newTransformer();
            Result output = new StreamResult(pathToPom.toFile());
            Source input = new DOMSource(doc);
            transformer.transform(input, output);
        } catch (TransformerException e) {
            throw new IOException(e);
        }
        ready = false;
    }

    private String evaluateNode(XPath xpath, String expression, Element node) throws XPathExpressionException {
        return (String) xpath.compile(expression).evaluate(node.getParentNode(), XPathConstants.STRING);
    }
}
