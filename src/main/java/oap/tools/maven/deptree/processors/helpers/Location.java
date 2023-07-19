package oap.tools.maven.deptree.processors.helpers;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Represents the place where changes must be applied.
 * There are 2 options:
 * - TagWhere.VERSION means that desired version to be changed is located in <version>XXX</version>
 * - TagWhere.VARIABLE means that desired version to be changed is located in <properties><varName>XXX</varName></properties>
 */
public class Location {
    private Path pathToPom;
    private int lineNumber;
    private TagWhere where;
    private String variableName;

    public Location(Path pathToPom, int lineNumber, TagWhere where) {
        this.setPathToPom(pathToPom);
        this.setLineNumber(lineNumber);
        this.setWhere(where);
    }

    public Path getPathToPom() {
        return pathToPom;
    }

    public int getLineNumber() {
        return lineNumber;
    }

    public TagWhere getWhere() {
        return where;
    }

    public String getVariableName() {
        return variableName;
    }

    @Override
    public String toString() {
        return "Location{" +
                getPathToPom() +
                (getLineNumber() > 0 ? ", line: " + getLineNumber() : "") +
                ", in tag " + getWhere() +
                (getVariableName() != null ? ", variable: " + getVariableName() : "") +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Location location = (Location) o;
        return getLineNumber() == location.getLineNumber() && Objects.equals(getPathToPom(), location.getPathToPom()) && getWhere() == location.getWhere() && Objects.equals(getVariableName(), location.getVariableName());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getPathToPom(), getLineNumber(), getWhere(), getVariableName());
    }

    public void setVariableName(String variableName) {
        this.variableName = variableName;
    }

    public void setPathToPom(Path pathToPom) {
        this.pathToPom = pathToPom;
    }

    public void setLineNumber(int lineNumber) {
        this.lineNumber = lineNumber;
    }

    public void setWhere(TagWhere where) {
        this.where = where;
    }
}
