package oap.tools.maven.deptree.processors;

import oap.tools.maven.deptree.processors.helpers.ArtifactVersionReplacer;
import oap.tools.maven.deptree.processors.helpers.EffectivePomProperty;
import oap.tools.maven.deptree.processors.helpers.Location;
import oap.tools.maven.deptree.processors.helpers.TagWhere;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathFactory;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static oap.tools.maven.deptree.processors.DependencyVariableResolver.getDocumentFromEffectivePom;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
public class DependencyVariableResolverTest {
    private final XPathFactory xpathFactory = XPathFactory.newInstance();
    @Spy
    private DependencyVariableResolver resolver = new DependencyVariableResolver();

    @Test
    public void testFindVariables() throws IOException {
        Map<String, Set<EffectivePomProperty>> variables = new HashMap<>();
        Map<String, String> artifacts = resolver.scanPoms(pathOfTestResource(getClass(), "1.txt").getParent(), variables);

        assertThat(artifacts).hasSize(22).containsKeys("oap:oap-ws-testing", "oap:oap-ws-sso-api-default");
        assertThat(variables.values()).hasSize(5);
        variables.forEach( (key, value) -> {
            if (key.endsWith("/oap/pom.xml")) {
                assertThat(value).hasSize(50).contains(
                    new EffectivePomProperty("<some.weird.variable>0.0.8-build1234</some.weird.variable>  <!-- oap:oap:${oap.project.version}, line 117 -->"),
                    new EffectivePomProperty("<other.odd.variable>1.8.3</other.odd.variable>  <!-- oap:oap:${other.odd.variable}, line 118 -->")
                );
            }
            if (key.endsWith("/oap-ws/pom.xml")) {
                assertThat(value).hasSize(21).contains(new EffectivePomProperty("<oap.deps.oap.version>18.11.5.23</oap.deps.oap.version> <!-- oap:oap-ws:1, line 144 -->"));
            }
            if (key.endsWith("/oap-ws/oap-ws-account-social/pom.xml")) {
                assertThat(value).hasSize(3).containsExactlyInAnyOrder(
                        new EffectivePomProperty("<maven.compiler.source>18</maven.compiler.source>  <!-- oap:oap-ws-account-social:1, line 39 -->"),
                        new EffectivePomProperty("<project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>  <!-- oap:oap-ws-account-social:2, line 40 -->"),
                        new EffectivePomProperty("<not-used>not used at all</not-used>  <!-- oap:oap-ws-account-social:3, line 41 -->")
                );
            }
            if (key.endsWith("/oap/oap-fs/pom.xml")) {
                assertThat(value).hasSize(2).containsExactlyInAnyOrder(
                        new EffectivePomProperty("<oap.deps.akka-stream_2.12.version>2.6.19</oap.deps.akka-stream_2.12.version>  <!-- oap:oap-fs:4, line 38 -->"),
                        new EffectivePomProperty("<oap.deps.aws-java-sdk-simpleworkflow.version>1.12.286</oap.deps.aws-java-sdk-simpleworkflow.version>  <!-- oap:oap-fs:5, line 39 -->")
                );
            }
        });
    }

    @Test
    public void getArtifact1() {
        Path path = pathOfTestResource(getClass(), "/oap/oap-alert-slack/pom.xml");
        var loc = resolver.createLocation("oap:oap-alert-slack:${oap.project.version}, line 44", path, 44);

        assertThat(loc.getPathToPom()).isEqualTo(path);
        assertThat(loc.getLineNumber()).isEqualTo(44);
        assertThat(loc.getVariableName()).isEqualTo("oap.project.version");
        assertThat(loc.getWhere()).isEqualTo(TagWhere.VARIABLE);
    }

    @Test
    public void getArtifact2() {
        Path path = pathOfTestResource(getClass(), "/oap/oap-alert-slack/pom.xml");
        var loc = resolver.createLocation("oap:oap-alert-slack:16.11.2, line 7", path, 7);

        assertThat(loc.getPathToPom()).isEqualTo(path);
        assertThat(loc.getLineNumber()).isEqualTo(7);
        assertThat(loc.getVariableName()).isNull();
        assertThat(loc.getWhere()).isEqualTo(TagWhere.VERSION);
    }

    @Test
    public void testReadPoms() throws Exception {
        doNothing().when(resolver).modifyPomWithUpdatedVersions(anyMap());
        doReturn(false).when(resolver).pomShouldBeIgnored(anyString());

        resolver.readAndModifyPoms(pathOfTestResource(getClass(), "/oap/oap-alert-slack/effective.pom.txt").getParent());

        Map<String, String> latest = resolver.getLatestVersionByArtifact();
        assertThat(latest).hasSize(5);
        assertThat(latest.get("com.github.flowctrl:slack-api")).isEqualTo("v1.2.0.RELEASE");
        assertThat(latest.get("oap:oap-alert-slack")).isEqualTo("18.11.5.24");
        assertThat(latest.get("oap:oap-stdlib")).isEqualTo("18.11.5.24");
        assertThat(latest.get("org.projectlombok:lombok")).isEqualTo("1.18.28");
        assertThat(latest.get("org.slf4j:slf4j-api")).isEqualTo("2.0.7");

        assertThat(resolver.getAlreadyProcessed()).hasSize(1);
        assertThat(resolver.getAlreadyProcessed().toArray(new String[0])[0]).endsWith("/oap/oap-alert-slack/effective.pom.txt");

        assertThat(resolver.getProcessedArtifacts()).hasSize(2);
        assertThat(resolver.getProcessedArtifacts()).contains("oap:oap", "oap:oap-alert-slack");

        assertThat(resolver.getLocationsByArtifacts()).hasSize(5);
        assertThat(resolver.getLocationsByArtifacts().get("oap:oap-stdlib:jar:18.11.5.24")).isEmpty();
        List<Location> actual = new ArrayList<>(resolver.getLocationsByArtifacts().get("org.projectlombok:lombok:jar:1.18.28"));
        assertThat(actual).hasSize(1);
        assertThat(actual.get(0).getVariableName()).isEqualTo("oap.deps.lombok.version");
        assertThat(actual.get(0).getWhere()).isEqualTo(TagWhere.VARIABLE);
    }

    @Test
    public void getLineWithVersionTagInSingleRow() {
        var version = resolver.getLineWithVersionTag(pathOfTestResource(getClass(), "/oap/oap-jpath/pom.xml"), 25);
        assertThat(version).isEqualTo("<version>30gr-SNAPSHOT</version>");
    }

    @Test
    public void getLineWithVersionTagInSeveralRows() {
        var version = resolver.getLineWithVersionTag(pathOfTestResource(getClass(), "/oap/oap-jpath/pom.xml"), 30);
        assertThat(version).isEqualTo("<version>30.gr.FINAL</version>");
    }

    @Test
    public void modifyShouldChangePom2Modifications() throws Exception {
        var replacer = mock(ArtifactVersionReplacer.class);
        doReturn(replacer).when(resolver).createReplacer("/oap/oap-jpath/pom.xml");
        Map<String, List<DependencyVariableResolver.Tripple>> modificationsByFile = new HashMap<>();
        DependencyVariableResolver.Tripple tripple = createTripple();
        modificationsByFile.put("/oap/oap-jpath/pom.xml", List.of(tripple, tripple));

        resolver.modifyPomWithUpdatedVersions(modificationsByFile);

        InOrder inOrder = inOrder(replacer);
        inOrder.verify(replacer).openForModifications();
        inOrder.verify(replacer, times(2)).replace(tripple.artifact, tripple.location, tripple.newVersion);
        inOrder.verify(replacer).close();
        verifyNoMoreInteractions(replacer);
    }

    @Test
    public void putOrphanLocation() {
        Path pathToPom = pathOfTestResource(getClass(), "/oap/oap-template/pom.xml");
        DependencyVariableResolver.Tuple<Document, Element> documentElementTuple = getDocumentFromEffectivePom(pathToPom.toFile().toString());

        Document doc = documentElementTuple.getFirst();
        XPath xpath = xpathFactory.newXPath();

        var loc = resolver.putOrphanLocation(pathToPom, documentElementTuple, xpath);

        assertThat(loc).isNotNull();
        assertThat(loc.getPathToPom().toString()).endsWith("/oap/oap-template/pom.xml");
        assertThat(loc.getLineNumber()).isEqualTo(56);
        assertThat(loc.getWhere()).isEqualTo(TagWhere.VERSION);
        assertThat(loc.getVariableName()).isNull();
    }

    @Test
    public void evaluateVariableProjectVersion() {
        Path pathToPom = pathOfTestResource(getClass(), "/oap/oap-template/pom.xml");
        Set<Location> uniqueLocations = new HashSet<>();
        Location loc = new Location(pathToPom, 123, TagWhere.VARIABLE);
        loc.setVariableName("project.version");

        resolver.evaluateVariable(uniqueLocations, loc, pathToPom.toString());

        assertThat(loc.getLineNumber()).isZero();
    }

    @Test
    public void evaluateVariableSamePom() {
        Path pathToPom = pathOfTestResource(getClass(), "/oap/oap-template/pom.xml");
        Set<Location> uniqueLocations = new HashSet<>();
        Location loc = new Location(pathToPom, 123, TagWhere.VARIABLE);
        loc.setVariableName("some.weird.variable");
        Set<EffectivePomProperty> pomProperties = new HashSet<>();
        pomProperties.add(new EffectivePomProperty("<some.weird.variable>0.0.8-build1234</some.weird.variable>  <!-- oap:oap:${oap.project.version}, line 117 -->"));
        resolver.artifactsToFiles.put(pathOfTestResource(getClass(), "/oap/oap-template/pom.xml").toString(), pomProperties);

        var found = resolver.evaluateVariable(uniqueLocations, loc, pathToPom.toString());

        assertThat(found).isTrue();
        assertThat(loc.getPathToPom().toString()).endsWith("/oap/oap-template/pom.xml");
        assertThat(loc.getLineNumber()).isZero();
        assertThat(loc.getVariableName()).isEqualTo("some.weird.variable");
        assertThat(loc.getWhere()).isEqualTo(TagWhere.VARIABLE);
        assertThat(uniqueLocations).hasSize(1);
    }

    @Test
    public void evaluateVariableUpperLevelPom() {
        Path pathToPom = pathOfTestResource(getClass(), "/oap/oap-template/pom.xml");
        Set<Location> uniqueLocations = new HashSet<>();
        Location loc = new Location(pathToPom, 118, TagWhere.VARIABLE);
        loc.setVariableName("other.odd.variable");
        Set<EffectivePomProperty> upperLevelPomProperties = new HashSet<>();
        upperLevelPomProperties.add(new EffectivePomProperty("<other.odd.variable>0.0.8-build1234</other.odd.variable>  <!-- oap:oap:${other.odd.variable}, line 118 -->"));
        resolver.artifactsToFiles.put(pathOfTestResource(getClass(), "/oap/oap-template/pom.xml").toString(), new HashSet<>());
        resolver.artifactsToFiles.put(pathOfTestResource(getClass(), "/oap/pom.xml").toString(), upperLevelPomProperties);

        var found = resolver.evaluateVariable(uniqueLocations, loc, pathToPom.toString());

        assertThat(found).isTrue();
        assertThat(loc.getPathToPom().toString()).endsWith("/oap/pom.xml");
        assertThat(loc.getLineNumber()).isZero();
        assertThat(loc.getVariableName()).isEqualTo("other.odd.variable");
        assertThat(loc.getWhere()).isEqualTo(TagWhere.VARIABLE);
        assertThat(uniqueLocations).hasSize(1);
    }

    @Test
    public void evaluateVariableNoPomDefiningVariable() {
        Path pathToPom = pathOfTestResource(getClass(), "/oap/oap-template/pom.xml");
        Set<Location> uniqueLocations = new HashSet<>();
        Location loc = new Location(pathToPom, 118, TagWhere.VARIABLE);
        loc.setVariableName("not.defined.variable");
        Set<EffectivePomProperty> upperLevelPomProperties = new HashSet<>();
        resolver.artifactsToFiles.put(pathOfTestResource(getClass(), "/oap/oap-template/pom.xml").toString(), new HashSet<>());
        resolver.artifactsToFiles.put(pathOfTestResource(getClass(), "/oap/pom.xml").toString(), upperLevelPomProperties);

        var found = resolver.evaluateVariable(uniqueLocations, loc, pathToPom.toString());

        assertThat(found).isFalse();
        assertThat(loc.getLineNumber()).isZero();
        assertThat(loc.getWhere()).isEqualTo(TagWhere.VARIABLE);
        assertThat(uniqueLocations).isEmpty();
    }

    @Test
    public void setSequenceShouldInitializeComparator() {
        assertThat(resolver.getModuleNamesComparator()).isNull();

        resolver.setSequence( "b", "c", "z", "a" );

        assertThat(resolver.getModuleNamesComparator()).isNotNull();
        var toSort = new ArrayList<>(List.of( "y", "a", "b", "c", "z", "x" ));
        toSort.sort(resolver.getModuleNamesComparator());
        assertThat(toSort).hasSameElementsAs(List.of("b", "c", "z", "a", "y", "x" ));
    }

    @Test
    public void modifyShouldNotChangePom() {
        Map<String, List<DependencyVariableResolver.Tripple>> modificationsByFile = new HashMap<>();

        resolver.modifyPomWithUpdatedVersions(modificationsByFile);

        verify(resolver).modifyPomWithUpdatedVersions(modificationsByFile);
        verifyNoMoreInteractions(resolver);
    }

    @Test
    public void pomShouldBeIgnored() {
        assertThat(resolver.pomShouldBeIgnored("/target/")).isTrue();
        assertThat(resolver.pomShouldBeIgnored("/src/")).isTrue();
        assertThat(resolver.pomShouldBeIgnored("/resources/")).isTrue();

        assertThat(resolver.pomShouldBeIgnored("/taken/")).isFalse();
        assertThat(resolver.pomShouldBeIgnored(null)).isFalse();
        assertThat(resolver.pomShouldBeIgnored("")).isFalse();
    }

    private DependencyVariableResolver.Tripple createTripple() {
        DependencyVariableResolver.Tripple tripple = new DependencyVariableResolver.Tripple();
        tripple.location = new Location(pathOfTestResource(getClass(), "/oap/oap-jpath/pom.xml"), 242, TagWhere.VERSION);
        tripple.artifact = "org.xmas:mr.santa.claus";
        tripple.newVersion = "0.0.9";
        return tripple;
    }

    public static Path pathOfTestResource(Class<?> contextClass, String resource ) {
        try {
            String path = contextClass.getCanonicalName().replaceAll("\\.","/");
            return Path.of(contextClass.getClassLoader().getResource( path + "/" + resource).toURI());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
