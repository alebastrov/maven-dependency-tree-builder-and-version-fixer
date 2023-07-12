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
import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static oap.tools.maven.deptree.processors.DependencyVariableResolver.scanNodes;

/**
 * This class takes a location of artifact and replaces it version with given version
 */
public class ArtifactVersionReplacer {

    public static void main(String[] args) throws Exception {
        Location variable = new Location(
                Path.of("/Users/mac/tmp/checkoutTest/oap/oap-stdlib/pom.xml"),
                40,
                TagWhere.VARIABLE
        );
        variable.setVariableName("oap.lombok.version");


        Location version = new Location(
                Path.of("/Users/mac/tmp/checkoutTest/oap/oap-stdlib/pom.xml"),
                114,
                TagWhere.VERSION
        );
        new ArtifactVersionReplacer().replace("org.projectlombok:lombok:1.18.16", version, "1.18.28");
    }

    public void replace(String artifact, Location location, String newVersion) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        DocumentBuilder db = dbf.newDocumentBuilder();

        Document doc = db.parse(location.getPathToPom().toFile());
//        Element document = doc.getDocumentElement();
//        document.normalize();
        XPathFactory xpathFactory = XPathFactory.newInstance();
        XPath xpath = xpathFactory.newXPath();

        if (location.getWhere() == TagWhere.VERSION) {
            //look for <dependencies>...<dependency>....<version>XXXX</version>
            scanNodes(doc, "version", node -> {
                //check parent is <properties>
                if(node.getParentNode().getNodeName().equals("dependency")) {
                    try {
                        String groupId = evaluateNode(xpath, "groupId/text()", node);
                        String artifactId = evaluateNode(xpath, "artifactId/text()", node);
                        String version = evaluateNode(xpath, "version/text()", node);
                        if ((groupId+":"+artifactId+":"+version).equals(artifact)) {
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
        //write back pom.xml
        Transformer transformer = TransformerFactory.newInstance().newTransformer();
        Result output = new StreamResult(Path.of(location.getPathToPom().toString()+".bak").toFile());
        Source input = new DOMSource(doc);
        transformer.transform(input, output);
    }

    private String evaluateNode(XPath xpath, String expression, Element node) throws XPathExpressionException {
        return (String) xpath.compile(expression).evaluate(node.getParentNode(), XPathConstants.STRING);
    }
}
