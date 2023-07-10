package oap.tools.maven.deptree.processors;

/**
 * This class resolves variables for dendency in pom.xml file, if they are written as a variable, for instance
 * <dependency>
 *       <groupId>oap</groupId>
 *       <artifactId>oap-storage-mongo</artifactId>
 *       <version>${opastor}</version>
 * </dependency>
 *  We can see ${opastor} variable which is being resolved by maven processor.
 *  Effective pom shows it as '17.10.1.4' version (see below), how does it resolve?
 * <dependency>
 *       <groupId>oap</groupId>  <!-- oap:oap-stats-db-master:${oap-statsdb.project.version}, line 29 -->
 *       <artifactId>oap-storage-mongo</artifactId>  <!-- oap:oap-stats-db-master:${oap-statsdb.project.version}, line 30 -->
 *       <version>17.10.1.4</version>  <!-- oap:oap-stats-db-master:${oap-statsdb.project.version}, line 31 -->
 *       <scope>compile</scope>
 * </dependency>
 *
 * in effective pom.xml we can see across <version>17.10.1.4</version> html comment
 * <!-- oap:oap-stats-db-master:${oap-statsdb.project.version}, line 31 -->
 * according to original pom.xml, 31 line is a backreference to: <version>${opastor}</version>
 * to reveal where 'opastor' is defined let's climb up on pom.xml files
 * somewhere among pom.xml files we will finally see:
 * <properties>
 *     ...
 *     <opastor>17.10.1.4</opastor>
 *     ...
 * </properties>
 *
 * That processor generates map, which describes versions, locations for them and artifact.
 * artifact(groupId:artifactId:version) -> pom.file, line number, PROPERTY|VERSION
 * for example
 * oap:oap-statsdb-mongo:17.10.1.4 -> /stats-db-master/pom.xml; 31; PROPERTY (like "<opastor>17.10.1.4</opastor>")
 * oap:oap-statsdb-mongo:18.11.2.1 -> /stats-db-master/pom.xml; 33; VERSION (like "<version>18.11.2.1</version>")
 */
public class DependencyVariableResolver {
}
