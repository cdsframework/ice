# Runtime Configuration

This page describes service-wide configuration for ICE. Runtime
configuration applies to every forecast handled by the service instance.

## Configuration mechanisms

Starting with ICE 2.52, `ice.properties` and `opencds.properties` are no longer used. Settings formerly in
`ice.properties` are configured through Spring Boot, including `application.yml`. The packaged defaults are in
[application.yml](../../opencds-decision-support-service/src/main/resources/application.yml). Review the settings when upgrading;
leave unfamiliar settings at their defaults.

ICE properties are bound to the top-level `ice` configuration prefix and are
defined in `org.cdsframework.ice.config.IceProperties`. They can be supplied
through any Spring Boot configuration mechanism, including `application.yml`,
environment variables, and command-line arguments. Restart the service after
changing runtime configuration.

Spring Boot maps configuration-property hierarchy separators (`.`) to
underscores, removes hyphens from each property name, and uppercases the
result. For example:

```text
ice.enable-unsupported-vaccines-group
```

maps to:

```bash
ICE_ENABLEUNSUPPORTEDVACCINESGROUP=true
```

List settings use comma-separated environment-variable values:

```bash
ICE_VACCINEGROUPEXCLUSIONS=ANTHRAX,CHOLERA
ICE_VACCINEGROUPINCLUSIONS=INFLUENZA,RSV
```

## Knowledge-base configuration in ICE 2.62.1

If you override the bundled forecast settings, remove the `|1.0.0` suffix from the canonical key under
`ice.knowledge-bases` and from `ice.ice-base-knowledge-base`. Keep the brackets around a URL used as a YAML map key.
For example, to enable evaluation series output for the forecast knowledge base, use the following configuration.

```yaml
ice:
  ice-base-knowledge-base: https://terminology.cdsframework.org/ice/PlanDefinition/common-ice-forecast
  knowledge-bases:
    '[https://terminology.cdsframework.org/PlanDefinition/ice-forecast]':
      output-series-information-for-evaluations: true
```

ICE looks up configuration keys directly. A versioned key with no matching plan definition can prevent startup.
The [FHIR request aliases](../implementation-guides/ICE-FHIR-R6-Implementation-Guide.md#knowledge-base-version)
apply to client requests. Leave the SOAP/vMR knowledge module version at `1.0.0`.

## Service-wide settings

The following configuration shows the top-level ICE settings and their
defaults. Output settings are explained in
[Output Configuration](output-configuration.md), schedule flags in
[Schedule Flags](schedule-flags.md), and series and season overrides in
[Series and Season Overrides](series-and-season-overrides.md).

```yaml
ice:
  output-earliest-and-overdue-dates: true
  enable-dose-override-feature: false
  output-supplemental-text: true
  output-number-of-doses-remaining: false
  output-series-information-for-evaluations: false
  output-series-information-for-recommendations: false
  output-vaccine-group-rules-artifact: false
  output-schedule-authorities: false
  enable-unsupported-vaccines-group: false
  vaccine-group-exclusions:
    - ANTHRAX
    - MOSQUITO_BORNE
    - CHOLERA
    - JAPANESE_ENCEPHALITIS
    - TYPHOID
    - YELLOW_FEVER
  disable-covid19-sep2023-dose-number-reset: false
  supplemental-text-mode: LEGACY

cds-engine:
  experimental-features:
    enable-fhir-r6: false
```

| Setting                                         | Default      | Effect                                                                                                                                                                                                                                                 |
|-------------------------------------------------|--------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `output-earliest-and-overdue-dates`             | `true`       | Includes earliest and overdue recommendation dates.                                                                                                                                                                                                    |
| `enable-dose-override-feature`                  | `false`      | Permit request-supplied administered-dose validity overrides.                                                                                                                                                                                          |
| `output-supplemental-text`                      | `true`       | Includes supplemental text in output.                                                                                                                                                                                                                  |
| `output-number-of-doses-remaining`              | `false`      | Includes recommendation doses remaining; requires recommendation series information.                                                                                                                                                                   |
| `output-series-information-for-evaluations`     | `false`      | Includes series information for substance administration evaluations.                                                                                                                                                                                  |
| `output-series-information-for-recommendations` | `false`      | Includes series information for recommendations.                                                                                                                                                                                                       |
| `output-vaccine-group-rules-artifact`           | `false`      | Include a vaccine-group Wiki URL in ICE SOAP/vMR API or ICE FHIR API (FHIR R6) output when configured. See [Output Configuration](output-configuration.md#vaccine-group-rules-artifact-and-schedule-authorities) to enable it and configure its scope. |
| `output-schedule-authorities`                   | `false`      | Includes schedule authorities; see [Output Configuration](output-configuration.md).                                                                                                                                                                    |
| `enable-unsupported-vaccines-group`             | `false`      | Enable the unsupported-vaccines group.                                                                                                                                                                                                                 |
| `vaccine-group-exclusions`                      | Listed above | Do not forecast the listed vaccine groups.                                                                                                                                                                                                             |
| `vaccine-group-inclusions`                      | Empty        | When provided, restrict forecasting to these vaccine groups.                                                                                                                                                                                           |
| `disable-covid19-sep2023-dose-number-reset`     | `false`      | Disable the September 2023 COVID-19 dose-number reset behavior.                                                                                                                                                                                        |
| `supplemental-text-mode`                        | `LEGACY`     | Selects `LEGACY`, `CODED`, or `BOTH` for SOAP/vMR; FHIR always uses `CODED`.                                                                                                                                                                           |
| `enable-fhir-r6`                                | `false`      | Enable the experimental FHIR R6 endpoint. This is a startup-only service setting under `cds-engine.experimental-features`, not a forecast request option or an `ice.*` property.                                                                       |

For the ICE settings, the defaults above are supplied by the bundled
knowledge base. Omitted global ICE overrides inherit the knowledge-base
value; an explicitly configured global value, including `false`, takes
precedence.

Enabling `output-number-of-doses-remaining` requires
`output-series-information-for-recommendations`. Startup validation rejects
any knowledge base whose effective configuration enables doses remaining
while recommendation series information is disabled.

The removed `output-series-information` setting is rejected at startup,
globally or per knowledge base. Configure
`output-series-information-for-evaluations` and
`output-series-information-for-recommendations` instead.

Do not set both `vaccine-group-exclusions` and
`vaccine-group-inclusions` unless the resulting restriction is intentional.

Equivalent environment variables for the settings in the YAML example are:

```bash
ICE_OUTPUTEARLIESTANDOVERDUEDATES=true
ICE_ENABLEDOSEOVERRIDEFEATURE=false
ICE_OUTPUTSUPPLEMENTALTEXT=true
ICE_OUTPUTNUMBEROFDOSESREMAINING=false
ICE_OUTPUTSERIESINFORMATIONFOREVALUATIONS=false
ICE_OUTPUTSERIESINFORMATIONFORRECOMMENDATIONS=false
ICE_OUTPUTVACCINEGROUPRULESARTIFACT=false
ICE_OUTPUTSCHEDULEAUTHORITIES=false
ICE_ENABLEUNSUPPORTEDVACCINESGROUP=false
ICE_VACCINEGROUPEXCLUSIONS=ANTHRAX,MOSQUITO_BORNE,CHOLERA,JAPANESE_ENCEPHALITIS,TYPHOID,YELLOW_FEVER
ICE_DISABLECOVID19SEP2023DOSENUMBERRESET=false
ICE_SUPPLEMENTALTEXTMODE=LEGACY
CDS_ENGINE_EXPERIMENTALFEATURES_ENABLEFHIRR6=false
```

These example values match the YAML configuration. See the linked
configuration pages for details about output settings, schedule flags, and
series or season overrides.

## Unsupported vaccines group

Set `enable-unsupported-vaccines-group=true` to include administered vaccines
that are not supported by the configured ICE schedule, provided the vaccine
has a corresponding concept in the ICE concepts configuration.

```bash
ICE_ENABLEUNSUPPORTEDVACCINESGROUP=true
```

ICE evaluates an eligible unsupported administration as `NOT_EVALUATED` with
reason `VACCINE_NOT_SUPPORTED`, under the Other vaccine group. It also returns
an Other-group recommendation with status `NOT_AVAILABLE` and reason
`NOT_SUPPORTED`. If no qualifying unsupported administration is present, the
Other group is omitted.

## Dose override feature

Set `enable-dose-override-feature=true` only when a client must use a request
value to force an administered dose to be evaluated as valid or invalid, such
as for a documented vaccine efficacy concern. The feature controls SOAP/vMR
`SubstanceAdministrationEvent.isValid` and the FHIR
`Immunization.isSubpotent` value that ICE maps to it. The override bypasses
ICE's ordinary evaluation logic for that dose, so it should be used cautiously.

```bash
ICE_ENABLEDOSEOVERRIDEFEATURE=true
```

For SOAP/vMR requests, set `isValid` on the submitted
`SubstanceAdministrationEvent`:

```xml
<isValid value="false"/>
```

For a combination vaccine, the override applies to all components;
component-specific overrides are not supported. ICE reports the applied result
with `DOSE_OVERRIDE_VALID` or `DOSE_OVERRIDE_INVALID` in the evaluation reason.

For FHIR R6, `Immunization.isSubpotent = true` maps to an invalid
administration. When dose override is enabled, clients can use that input to
have the administration treated as invalid.

Configured series-level, dose, dose interval, vaccine-specific dose, and season
overrides are independent of this feature flag. ICE binds those properties
separately and applies them when constructing the effective schedule. Because
schedules are preloaded and cached, changing those override maps normally
requires schedule reconstruction or a service restart. See
[Series and Season Overrides](series-and-season-overrides.md) for the
configuration properties and examples.

## ICE version in responses

ICE returns its version with every response. SOAP/vMR evaluations and
recommendations include `dataSourceType`; the `code` is the ICE version.
Starting with ICE 2.62.1, the version no longer includes the `ICE_` prefix.
Read the value from the running service, including any prerelease suffix.

```xml
<dataSourceType
        code="<release-version>"
        codeSystem="2.16.840.1.113883.3.795.5.4.12.1.2"
        codeSystemName="org.cdsframework source"/>
```

FHIR R6 responses return the version as the top-level `engineVersion`
`Parameters.parameter`:

```json
{
  "name": "engineVersion",
  "valueString": "<release-version>"
}
```
