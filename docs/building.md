# Building ICE from Source

Use Java 25 and Maven 3.9 as specified by the existing project build guidance. Clone the
[ICE repository](https://github.com/cdsframework/ice), choose the desired revision, and run from the repository root:

```bash
mvn clean install
```

The build uses the repository's `local-repo` as well as configured Maven repositories. The service module produces
`opencds-decision-support-service/target/opencds-decision-support-service.war`. See
[Installation and Deployment](installation.md) for running it and [Runtime Configuration](configuration/runtime-configuration.md)
for settings; changing the source `application.yml` is not required to build with the defaults.

For development, after installing the reactor modules, run the service from `opencds-decision-support-service/`:

```bash
MAVEN_OPTS="-Xms512m -Xmx2g" mvn spring-boot:run
```

The `ICE_COMPILE_RULES=true` environment variable activates the rules compilation profile. A build without this setting does not
establish that the rules compiled. Set it when rule compilation is needed:

```bash
ICE_COMPILE_RULES=true mvn clean install
```
