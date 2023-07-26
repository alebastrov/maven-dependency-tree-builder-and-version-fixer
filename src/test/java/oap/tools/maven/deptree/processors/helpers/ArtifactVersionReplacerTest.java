package oap.tools.maven.deptree.processors.helpers;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mockito;
import org.w3c.dom.Element;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verifyNoMoreInteractions;


public class ArtifactVersionReplacerTest {

    @Test
    public void getVariableName() {
        var replacer = new ArtifactVersionReplacer(pathOfTestResource( getClass(), "pom1.xml" ));
        assertThat(replacer.getVariableName("abc")).isNull();
        assertThat(replacer.getVariableName("${abc}")).isEqualTo("abc");
    }

    @Test
    public void replaceMinorVersionInVariableInProperties() throws Exception {
        var replacer = new ArtifactVersionReplacer(pathOfTestResource( getClass(), "pom1.xml" ));
        replacer.openForModifications();
        Element found = replacer.replaceMinorVersion("oap-ws.project.version");
        assertThat(found).isNotNull();
        assertThat(found.getTextContent()).isEqualTo("18.13.0.40-SNAPSHOT");
    }

    @Test
    public void replaceMinorVersionInProjectVersion() throws Exception {
        var replacer = new ArtifactVersionReplacer(pathOfTestResource( getClass(), "pom2.xml" ));
        replacer.openForModifications();
        Element found = replacer.replaceMinorVersion("someVar");
        assertThat(found).isNotNull();
        assertThat(found.getTextContent()).isEqualTo("1.1-SNAPSHOT");
    }

    @Test
    public void replaceMinorVersionInParentProjectVariable() throws Exception {
        var replacer = spy(new ArtifactVersionReplacer(pathOfTestResource( getClass(), "pom.xml" )));
        doNothing().when(replacer).close();
        doNothing().when(replacer).closeInnerReplacer(any(ArtifactVersionReplacer.class));

        replacer.openForModifications();
        Element found = replacer.replace( "oap:oap-test:1.9", null, null);
        assertThat(found).isNotNull();
        assertThat(found.getTextContent()).isEqualTo("1.10");
        found.setTextContent("1.9");
    }

    @Test
    public void replaceMinorVersionInParentProjectVariable2() throws Exception {
        var replacer = spy(new ArtifactVersionReplacer(pathOfTestResource( getClass(), "pom5.xml" )));
        doNothing().when(replacer).close();
        doNothing().when(replacer).closeInnerReplacer(any(ArtifactVersionReplacer.class));

        replacer.openForModifications();
        Element found = replacer.replace( "oap:oap-test:1.9", null, null);
        assertThat(found).isNotNull();
        assertThat(found.getTextContent()).isEqualTo("0.0.100");
    }

    @Test
    public void replaceVariableInPropertiesWithIncrementing() throws Exception {
        var replacer = spy(new ArtifactVersionReplacer(pathOfTestResource( getClass(), "pom6.xml" )));
        doNothing().when(replacer).close();
        doNothing().when(replacer).closeInnerReplacer(any(ArtifactVersionReplacer.class));

        replacer.openForModifications();
        Element found = replacer.replaceVariableInPropertiesWithIncrementing("another.variable");

        assertThat(found).isNotNull();
        assertThat(found.getTextContent()).isEqualTo("1.4.3-build-1013");
    }

    @Test
    public void doNotReplaceMinorVersionInParentProjectVariable3() throws Exception {
        var replacer = spy(new ArtifactVersionReplacer(pathOfTestResource( getClass(), "pom6.xml" )));
        doNothing().when(replacer).close();
        doNothing().when(replacer).closeInnerReplacer(any(ArtifactVersionReplacer.class));

        replacer.openForModifications();
        Element found = replacer.replace( "oap:oap-test:1.9", null, null);
        assertThat(found).isNull();
    }

    @Test
    public void replaceMinorVersionInVariableInVersion() throws Exception {
        ArtifactVersionReplacer replacer = new ArtifactVersionReplacer(pathOfTestResource( getClass(), "pom4.xml" ));
        replacer.openForModifications();
        Element found = replacer.replaceMinorVersion("oap-ws.project.version");
        assertThat(found).isNotNull();
        assertThat(found.getTextContent()).matches("18\\.13\\.0\\.\\d++-SNAPSHOT");
    }

    @Test
    public void closeIsCalledViaTryWithResources() throws Exception {
        Path pathToPom = pathOfTestResource(getClass(), "pom4.xml");
        ArtifactVersionReplacer[] replacers = new ArtifactVersionReplacer[1];
        try( var replacer = spy(new ArtifactVersionReplacer(pathToPom)) ) {
            replacers[0] = replacer;
            replacer.openForModifications();
            replacer.replaceMinorVersion("oap-ws.project.version");
        }

        InOrder inOrder = Mockito.inOrder(replacers[0]);
        inOrder.verify(replacers[0]).openForModifications();
        inOrder.verify(replacers[0]).replaceMinorVersion("oap-ws.project.version");
        inOrder.verify(replacers[0]).close();
        verifyNoMoreInteractions(replacers[0]);
    }

    public static Path pathOfTestResource( Class<?> contextClass, String resource ) {
        try {
            String path = contextClass.getCanonicalName().replaceAll("\\.","/");
            return Path.of(contextClass.getClassLoader().getResource( path + "/" + resource).toURI());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
