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