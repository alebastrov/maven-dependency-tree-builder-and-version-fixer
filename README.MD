This utility analyzes output of 'mvn dependency:tree' for duplicates.

this is an example output
~~~
Dependency 'com.fasterxml.jackson.core:jackson-core' has many versions:
[2.15.2, 2.9.4, 2.11.1]
	2.9.4 -> com.microsoft.azure:azure-storage:8.0.0 -> io.xenoss.framework:xenoss-filex-client-azure-blob:18.11.2.4
	2.11.1 -> com.google.cloud:google-cloud-storage:1.113.0 -> io.xenoss.framework:xenoss-filex-client-gcs:18.11.2.4
	2.15.2 -> oap:oap-stdlib:18.11.5.20 -> io.xenoss.framework:xenoss-filex-api:18.11.2.4 -> io.xenoss.framework:xenoss-filex-client-s3:18.11.2.4
~~~
we can see here that the project is using 3 diferent versions of 'com.fasterxml.jackson.core:jackson-core'
2.9.4 is getting from 'io.xenoss.framework:xenoss-filex-client-azure-blob:18.11.2.4'
2.11.1 - io.xenoss.framework:xenoss-filex-client-gcs:18.11.2.4
2.15.2 - io.xenoss.framework:xenoss-filex-client-s3:18.11.2.4

i.e. though 'xenoss-filex-client-gcs' and 'xenoss-filex-client-s3' have same versions 18.11.2.4, 
they are having different transitive dependencies to 'jackson'

In order to get rid of hard-debugging errors in application we should use SAME versions of same dependency.

##how to get started
- run 'mvn dependency:tree > output.file' on top of project (root pom.xml)
- provide path of 'output.file' in Main.java and run it

## mvn dependency:resolve
[INFO] The following files have been resolved:
[INFO]    org.slf4j:slf4j-api:jar:1.7.36:test
[INFO]    org.assertj:assertj-core:jar:3.23.1:test
[INFO]    oap:oap-root-a:jar:1.0.0.15:compile
[INFO]    org.webjars:jquery:jar:3.6.1:test
[INFO]    net.bytebuddy:byte-buddy:jar:1.12.10:test
[INFO]    org.testng:testng:jar:7.7.1:test
[INFO]    oap:oap-child-b:jar:1.0.0.6:compile
[INFO]    com.beust:jcommander:jar:1.82:test

## mvn help:effective-pom -Dverbose
generates effective pom with all variables resolved, like
~~~
<dependency>
  <groupId>org.codehaus.plexus</groupId>
  <artifactId>plexus-utils</artifactId>
  <version>3.4.1</version>
</dependency>
~~~