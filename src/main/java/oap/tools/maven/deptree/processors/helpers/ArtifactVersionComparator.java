package oap.tools.maven.deptree.processors.helpers;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Compares two versions of artifact and gives latest one, for instance
 * 14 < 15.0.17 < 16.99.999 < 17.1.12 < 17.5 < 18
 * Note: special case 17.4.4 < 17.4.4-SNAPSHOT < 17.4.5-SNAPSHOT
 */
public class ArtifactVersionComparator implements Comparator<String> {
    private static final ArtifactVersionComparator INSTANCE = new ArtifactVersionComparator();

    @Override
    public int compare(String o1, String o2) {
        if (o1 == null && o2 == null) return 0;
        if (o1 == null) return 1;
        if (o2 == null) return -1;

        String[] v1 = o1.split("\\.");
        String[] v2 = o2.split("\\.");
        for (int i=0; i < Math.min(v1.length, v2.length); i++) {
            v1[i] = v1[i].replaceAll("\\D++","");
            v2[i] = v2[i].replaceAll("\\D++","");
            Integer ver1 = Integer.parseInt(v1[i]);
            Integer ver2 = Integer.parseInt(v2[i]);
            if (ver1 != ver2) return ver1.compareTo(ver2);
        }
        //special case
        return v1.length - v2.length;
    }

    public static ArtifactVersionComparator getInstance() {
        return INSTANCE;
    }

    public static void main(String[] args) {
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
        versions.add("14");
        versions.sort(ArtifactVersionComparator.getInstance());
        System.err.println(versions);
    }
}
