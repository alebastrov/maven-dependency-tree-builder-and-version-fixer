package oap.tools.maven.deptree.processors.helpers;

import oap.tools.maven.deptree.processors.DependencyVariableResolver;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Result;
import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static oap.tools.maven.deptree.processors.DependencyVariableResolver.scanNodes;

/**
 * This class takes a location of artifact and replaces its version with given version
 */
public class ArtifactVersionReplacer {
    /**
     * If true the replacer will also leave original pom in .bak file
     */
    private boolean leaveOriginalPom = true;
    /**
     * If true the replacer will update pom minor version across with artifact version updating
     */
    private boolean updatePomMinorVersion = true;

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
        new ArtifactVersionReplacer().replace("org.apache.maven.plugin-tools:maven-plugin-annotations:jar:3.4", variable, "3.9.0");
    }

    public void replace(String artifact, Location location, String newVersion) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        DocumentBuilder db = dbf.newDocumentBuilder();

        Document doc = db.parse(location.getPathToPom().toFile());
        doc.setXmlStandalone(true);
        XPathFactory xpathFactory = XPathFactory.newInstance();
        XPath xpath = xpathFactory.newXPath();
        scanNodes(doc, "version", node -> {
            if (updatePomMinorVersion && node.getParentNode().getNodeName().equals("project")) {
                //modify minor version
                String version = node.getTextContent().trim();
                Matcher matcher = Pattern.compile("(.*\\D)(\\d++)(\\D*)").matcher(version);
                if (!matcher.find()) {
                    throw new IllegalArgumentException("Invalid project/version content for "+location.getPathToPom().toString());
                }
                int verNumber = Integer.parseInt(matcher.group(2)) + 1;
                version = matcher.group(1) + verNumber + matcher.group(3);
                node.setTextContent(version);
                return;
            }
            if (updatePomMinorVersion && node.getParentNode().getNodeName().equals("parent")) {
                //<parent>
                //    <groupId>oap</groupId>
                //    <artifactId>oap-ws-parent</artifactId>
                //    <version>${oap-ws.project.version}</version>
                //</parent>
                //go up to to find valid location
                System.err.println("Modifying parent version via variable is not supported yet");
            }
        });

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
                }
            });
        }
        if (leaveOriginalPom) {
            //copy original pom to .bak
            Path copied = Paths.get(location.getPathToPom().toString() + ".bak");
            Path originalPath = location.getPathToPom();
            Files.copy(originalPath, copied, StandardCopyOption.REPLACE_EXISTING);
        }
        //write back pom.xml
        Transformer transformer = TransformerFactory.newInstance().newTransformer();
        Result output = new StreamResult(location.getPathToPom().toFile());
        Source input = new DOMSource(doc);
        transformer.transform(input, output);
    }

    private String evaluateNode(XPath xpath, String expression, Element node) throws XPathExpressionException {
        return (String) xpath.compile(expression).evaluate(node.getParentNode(), XPathConstants.STRING);
    }
}
