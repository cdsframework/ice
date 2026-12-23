# Installation and Deployment

This guide describes the current source tree. Check the documentation and requirements for the specific release you deploy.
ICE requires Java 25. Use Tomcat 11 for external deployment. This branch uses Spring Boot 4.2, which requires a Servlet 6.1 or
later container; Tomcat 10.1 implements Servlet 6.0 and does not meet that requirement. See the
[Spring Boot system requirements](https://docs.spring.io/spring-boot/4.2/system-requirements.html) and
[Tomcat version specifications](https://tomcat.apache.org/whichversion.html).

Choose an [ICE download](https://downloads.cdsframework.org/), the [Docker image](https://hub.docker.com/r/hlnconsulting/ice),
or a [WAR built from source](building.md). The downloads page provides checksums; verify the artifact using its matching checksum.
Current releases are offered as executable WARs. Some older releases also provide ZIP distributions; consult the release's
instructions and inspect its contents before extracting it into Tomcat's `webapps` directory.

## Configuration and memory

See [Runtime Configuration](configuration/runtime-configuration.md) for `application.yml`, environment variables, and upgrade
information. Defaults are packaged with the service. External configuration allows settings to be changed without rebuilding.

The previous installation guidance suggested `-Xms512m -Xmx2560m` for Tomcat; the README recommended at least 2 GB of memory
for all deployment methods. These are starting points, not verified capacity requirements. Size the heap and total process or
container memory for your workload and monitor usage. Container limits must leave room beyond the Java heap.

## Deploy a WAR to Tomcat

1. Install Tomcat 11 with Java 25 and stop it before deploying.
2. Copy the downloaded or built WAR to Tomcat's `webapps` directory as `opencds-decision-support-service.war`. The filename
   determines the context path; use this name for the URLs below.
3. Configure the service and JVM as needed, then start Tomcat.

ICE logs to the console by default; Tomcat installations commonly capture console output in `catalina.out`. Configure rotation
and retention for the actual output destination to preserve disk space.

## Run the executable WAR

From the service module after [building](building.md), run:

```bash
java -Xms512m -Xmx2g -jar target/opencds-decision-support-service.war
```

For a downloaded WAR, substitute its path. Alternatively, extract the built WAR and run its Spring Boot launcher from the
extracted directory:

```bash
mkdir -p ice-app
cd ice-app
jar -xf ../target/opencds-decision-support-service.war
java -Xms512m -Xmx2g org.springframework.boot.loader.launch.WarLauncher
```

Standalone ICE listens on port 8080 by default and writes logs to standard output. Set `server.port` in external
`application.yml` or use another Spring Boot configuration mechanism to change the port. Configure log collection and retention
for your environment.

## Docker

The [Docker Hub page](https://hub.docker.com/r/hlnconsulting/ice) lists image tags and image-specific options. For example:

```bash
docker pull hlnconsulting/ice:latest
docker run --log-opt max-size=100m --log-opt max-file=5 --rm -d -p 32775:8080 --name ice hlnconsulting/ice:latest
docker logs -f ice
docker stop ice
```

The example maps host port 32775 to container port 8080 and configures Docker log rotation. Use an appropriate release tag and
logging driver for your deployment. Supply runtime environment variables using `docker run -e`; `TZ` sets the container timezone.

## SOAP endpoint and integration

With the default context path, the SOAP endpoint is
`http://<hostname>:<port>/opencds-decision-support-service/evaluate` and its WSDL is available at the same URL with `?wsdl`
appended. Use HTTPS when configured. The host, port, proxy prefix, and Tomcat context name depend on the deployment; for the Docker
example above, use host port 32775.

See the [Implementation Guides](implementation-guides/_Implementation-overview.md) for SOAP/vMR, the experimental FHIR R6 API,
and client integration.
