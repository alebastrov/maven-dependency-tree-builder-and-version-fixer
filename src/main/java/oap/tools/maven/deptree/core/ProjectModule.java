package oap.tools.maven.deptree.core;

import java.util.Objects;

public class ProjectModule {
    private String name;
    private String version;

    public ProjectModule(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectModule that = (ProjectModule) o;
        return Objects.equals(name, that.name) && Objects.equals(version, that.version);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, version);
    }

    @Override
    public String toString() {
        return "ProjectModule{" +
                "name='" + name + '\'' +
                ", version='" + version + '\'' +
                '}';
    }
}
