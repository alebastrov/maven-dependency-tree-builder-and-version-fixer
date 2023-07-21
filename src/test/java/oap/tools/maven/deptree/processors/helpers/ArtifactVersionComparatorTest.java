package oap.tools.maven.deptree.processors.helpers;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

public class ArtifactVersionComparatorTest {

    @Test
    public void testCompare() {
        List versions = new ArrayList<>();

        versions.add("17.1.12");
        versions.add("15.0.17");
        versions.add("18");
        versions.add("11.1.1.5");
        versions.add("0.0.3-SNAPSHOT");
        versions.add("16.99.999");
        versions.add("13.1");
        versions.add("0.0.2-beta");
        versions.add("17.5");
        versions.add("0.0.1-beta");
        versions.add("12.1.1.5");
        versions.add("13.1");
        versions.add("3.23.3");
        versions.add("3.21ea268");
        versions.add("14");
        versions.sort(ArtifactVersionComparator.getInstance());

        assertThat(versions.toString()).isEqualTo("[0.0.1-beta, 0.0.2-beta, 0.0.3-SNAPSHOT, 3.21ea268, 3.23.3, 11.1.1.5, 12.1.1.5, 13.1, 13.1, 14, 15.0.17, 16.99.999, 17.1.12, 17.5, 18]");
    }

    @Test
    public void testCompare2() {
        List versions = new ArrayList<>();

        versions.add("3.23.3");
        versions.add("3.21ea268");

        versions.sort(ArtifactVersionComparator.getInstance());

        assertThat(versions.toString()).isEqualTo("[3.21ea268, 3.23.3]");
    }
}
