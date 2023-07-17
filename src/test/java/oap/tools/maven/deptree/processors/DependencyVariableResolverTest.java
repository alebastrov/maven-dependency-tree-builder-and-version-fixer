package oap.tools.maven.deptree.processors;

import oap.tools.maven.deptree.processors.helpers.EffectivePomProperty;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

public class DependencyVariableResolverTest {
    private DependencyVariableResolver resolver = new DependencyVariableResolver();

    @Test
    public void testFindVariables() throws IOException {
        Map<String, Set<EffectivePomProperty>> variables = new HashMap<>();
        Map<String, String> artifacts = resolver.scanPoms(pathOfTestResource(getClass(), "1.txt").getParent(), variables);

        assertThat(artifacts).hasSize(22).containsKeys("oap:oap-ws-testing", "oap:oap-ws-sso-api-default");
        assertThat(variables.values()).hasSize(5);
        variables.forEach( (key,value) -> {
            if (key.endsWith("/oap/pom.xml")) {
                assertThat(value).hasSize(48);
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

    public static Path pathOfTestResource(Class<?> contextClass, String resource ) {
        try {
            String path = contextClass.getCanonicalName().replaceAll("\\.","/");
            return Path.of(contextClass.getClassLoader().getResource( path + "/" + resource).toURI());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
