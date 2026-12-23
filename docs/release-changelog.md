# ICE Release Changelog

This changelog describes changes relevant to ICE implementers and operators. For changes to the documentation itself,
see the [Documentation Revision History](revision-history.md).

Release notes are also available at https://cdsframework.atlassian.net/wiki/spaces/ICE/pages/78479371/Release+Notes

## 2.62.1 — December 23, 2026

### Actions for Implementers

- **External configuration** — Remove the `|1.0.0` suffix from bundled knowledge-base URLs in local configuration overrides.
  See [Knowledge-base configuration](configuration/runtime-configuration.md#knowledge-base-configuration-in-ice-2621).
- **FHIR knowledge-base versions:** The forecast operation accepts the versionless knowledge-base canonical, `|latest`,
  the running ICE version, or the legacy `|1.0.0` alias. Other versions of a configured knowledge base return an
  unsupported-version response. The response reports the running ICE version without the former `ICE_` prefix. Review
  clients that parse the engine version or route requests by knowledge-base version. See the
  [FHIR R6 Implementation Guide](implementation-guides/ICE-FHIR-R6-Implementation-Guide.md#knowledge-base-version).
- **FHIR supplemental text:** FHIR responses use the specific coded supplemental-reason representation regardless of
  `supplemental-text-mode`. SOAP/vMR continues to use the configured mode. Review FHIR clients that consume the previous
  generic `SUPPLEMENTAL_TEXT` representation. See [Output Configuration](configuration/output-configuration.md#supplemental-text).
- **Vaccine display names:** Supported vaccine concepts use CDC CVX short descriptions for `display`, with curated ICE
  labels available as `customName` properties where configured. Review clients that rely on vaccine display text. See the
  [vaccine endpoint guidance](implementation-guides/ICE-API-Client-Integration-Guide.md#supporting-data-client).
- **Schedule authorities:** When enabled, schedule authorities are returned only when the assessment date is the ICE
  server's current date. See [Output Configuration](configuration/output-configuration.md#vaccine-group-rules-artifact-and-schedule-authorities).
- **Series and season overrides:** Individual environment variables can use series and season identifier aliases with
  the identifier's underscores removed. Canonical identifiers remain supported in YAML and JSON. Unknown, ambiguous, or
  duplicate aliases are rejected. See [Series and Season Overrides](configuration/series-and-season-overrides.md).
- **Custom influenza and infant RSV dates** — If you use standard season dates, no configuration changes are needed.
  If you relied on custom dates for the 2015–2016 influenza season or the 2024–2025 infant RSV season carrying forward,
  [configure each later season](configuration/series-and-season-overrides.md#season-overrides) that needs custom dates.
  ICE will not start if seasons within the same vaccine group overlap.
- **Season codes** — If your system uses a fixed list of season codes, update it to accept the new annual influenza
  and infant RSV codes. See [Season Codes](reference/season.md).
- **Season and interval validation** — Unsupported override targets and invalid or conflicting dose intervals can
  prevent startup. See
  [Season determination logic](configuration/series-and-season-overrides.md#season-determination-logic) and
  [Interval overrides](configuration/series-and-season-overrides.md#interval-overrides).

### Vaccine Group Changes

#### COVID-19

- Corrected seasonal routing, prior-dose handling, and interval and forecast-date calculations, including cases with
  different vaccine products and doses in earlier seasons.
- When the only attempts at target dose 1 in the seasonal 2–64 series were invalid before age 65, ICE evaluates the
  next dose given at age 65 or older in the same season as target dose 1 in the 65-and-older series. Earlier
  evaluations are retained.
- Corrected historical product-specific and skip-dose rule conditions. See the clinical schedule for the applicable
  season and product rules.

#### DTP, Hepatitis A, and Hepatitis B

- Corrected DTP prior-antigen checks and series-specific exception handling.
- Corrected Hepatitis A and B series selection and revalidation, including Twinrix and Heplisav-B histories. ICE now
  retains `VACCINE_NOT_ALLOWED_FOR_THIS_DOSE` when it is the only invalid reason in the affected Hepatitis B case.
- Non-adjacent dose intervals can be configured in series plans and overridden for an existing dose pair, subject to
  the documented vaccine-group exceptions.

#### Influenza and RSV

- When season output is enabled, results identify the applicable season, such as 2026–2027. You can customize dates
  for an individual influenza or infant RSV season without editing supporting data or waiting for a new ICE release.
- Added season recommendation start dates and corrected next-season forecast boundaries. An earliest date in the
  off-season moves to the next season's start; a recommended date before its recommendation start moves to that start.
  See [Season determination logic](configuration/series-and-season-overrides.md#season-determination-logic).
- Corrected influenza prior-season selection and interval handling, RSV and influenza season-boundary history checks,
  and RSV series-completion and booster conditions.

#### Meningococcal B, Hib, and Pneumococcal

- Corrected MenB series-switch validation for mixed or invalid histories and preserved the intended Hib series-selection
  history guard.
- For patients aged 24 or older who started but did not complete a MenB series, ICE now returns a conditional
  recommendation with reason `HIGH_RISK` instead of forecasting the next dose. Patients aged 24 or older with no
  MenB doses on record already received this recommendation. When supplemental text is enabled, ICE now includes
  it for both groups.
- Corrected same-day vaccine processing guards and pneumococcal product precedence within the applicable series.
- Corrected PCV21 identification and PCV7 age-dependent interval handling. Corrected pneumococcal recommendation
  reason handling for applicable completed-series scenarios.

#### MMR

- Added supplemental text to the existing evaluation for MMR doses administered outside the routine series.

#### Mpox and Polio

- Corrected Mpox series-completion and booster conditions and made Polio completion and booster conditions distinct.

### General Rules and Core Service

- When series information is enabled, ICE omits season output outside configured output dates while retaining the
  series. See [Season Output Dates](reference/season.md#season-output-dates).
- Corrected immunity handling to count distinct diseases with effective evidence, including future-dated and duplicate
  observations. Direct vMR observations can now use supported contextual-condition codes; existing disease/source inputs
  remain supported. See [Contextual Conditions](reference/contextual-conditions.md).
- Made series selection more consistent across seasonal and nonseasonal candidates and corrected how doses remaining
  are associated with the displayed series.
- Corrected shared rule conditions, evaluation guards, and forecast status handling.
- Hardened XML parsing for vMR requests and configuration; DOCTYPE declarations are rejected and external entity
  resolution is disabled.
- Preserved supplied administration times and offsets in vMR evaluation output when the interval can remain ordered.

### FHIR Interface

- FHIR contextual conditions use the same immunity concepts as equivalent legacy vMR observations. Supporting-data
  requests use the updated knowledge-base canonical and version handling.

## 2.61.1 — November 12, 2026

### Actions for Implementers

#### Series output configuration

The `output-series-information` setting has been removed. ICE rejects it at startup when configured globally or for a
knowledge base. Replace it at the same configuration level with both of the following settings, using values that match
the desired output:

```yaml
output-series-information-for-evaluations: true
output-series-information-for-recommendations: true
```

Both settings default to `false`. To preserve output previously enabled by `output-series-information: true`, enable
both. When `output-number-of-doses-remaining` is enabled, the effective recommendation series setting must be `true`
for each affected knowledge base; ICE rejects incompatible settings at startup. An explicit global setting overrides
the corresponding knowledge-base value.

The removed environment variable `ICE_OUTPUTSERIESINFORMATION` must also be replaced. See
[Output Configuration](configuration/output-configuration.md#series-information-and-doses-remaining) for the new
environment variables, output combinations, and SOAP/vMR and FHIR examples.

#### FHIR R6 response changes

FHIR clients should update their response parsing for the revised R6 structures. Evaluation and recommendation
`series` and optional `season` are `CodeableConcept` objects. `seriesDoses` represents the selected series size;
recommendation `seriesDosesRemaining` carries the remaining dose count. `targetDisease` is an array of disease
concepts, and schedule authorities use native `authority` references on recommendation entries. Review configuration and
representative responses before upgrading. SOAP/vMR payload construction for series output is unchanged.

See the [FHIR R6 Implementation Guide](implementation-guides/ICE-FHIR-R6-Implementation-Guide.md) and
[Output Configuration](configuration/output-configuration.md) for details and examples.

#### FHIR contextual-condition code system

FHIR clients submitting contextual-condition observations should update `code.coding.system` from
`http://ivci.org/CodeSystem/contextual-condition` to `https://ivci.org/contextual-conditions/usa/cdc-cdsi`.
See [Contextual Conditions](reference/contextual-conditions.md) for supported codes.

#### Series and season overrides

Individual `ICE_SERIESOVERRIDES_*` and `ICE_SEASONOVERRIDES_*` environment variables shown in earlier documentation do
not bind reliably to these overrides. Use `SPRING_APPLICATION_JSON` or an additional YAML configuration file supplied
through `SPRING_CONFIG_ADDITIONAL_LOCATION` instead. Existing YAML-based overrides remain supported. Review and test any
environment-based overrides, including HPV age settings, when upgrading. This corrects the documentation; it does not
change ICE's runtime binding behavior.

See [Series and Season Overrides](configuration/series-and-season-overrides.md) for configuration details.

### Vaccine Group Changes

#### COVID-19

For the seasonal COVID-19 series for ages 2–64, ICE now retains target-dose-1 supplemental interval guidance when the
recommendation becomes `CONDITIONAL` with reason `CLINICAL_PATIENT_DISCRETION`. Previously, output status
filtering could omit this guidance. The forecast criteria and recommended intervals are unchanged.

#### Hepatitis B

ICE adds support for CVX 193 (Hep A-Hep B, adolescent/pediatric, non-US; Twinrix Jr) for
Hepatitis B evaluation. The Hepatitis A component does not count toward the Hepatitis A series.

- Adds CVX 193 as a non-preferred vaccine in the Hepatitis B child/adolescent series. Doses are subject to the applicable
  evaluation rules, including age and interval requirements.
- Evaluates a CVX 193 dose administered at age 18 years or older as invalid for Hepatitis B due to insufficient antigen.

For adults with no qualifying Hepatitis B dose, the 3-dose adult series returns the date of birth as the earliest and
recommended dates for dose 1, replacing the 19th birthday. The absolute minimum age for evaluating dose 1 remains
19 years. Series selection and doses 2 and 3 are unchanged.

#### MMR

MMR administrations assigned to target dose 2 and given at age 19 or older are evaluated using the
standard validity rules rather than automatically classified as `ACCEPTED` with reason `EXTRA_DOSE` solely because of age.
The existing adult forecasting rules, under which the series may be considered complete with one dose, are unchanged.

#### Meningococcal ACWY

- CVX 32 is removed from the MenACWY series allowed-vaccine list. Doses administered on or before September 30, 2017
  are evaluated as `ACCEPTED` with reason `VACCINE_NOT_PART_OF_THIS_SERIES` and do not count toward the series. Doses
  administered after that date are invalid with reason `VACCINE_NOT_ALLOWED`. The cutoff uses the administered vaccine's
  end date.
- The minimum valid age for CVX 203 (MenQuadfi) is lowered from 2 years minus 4 days to 6 weeks minus 4 days.
- The one-dose series-completion rule now includes the four-day grace period before the 16th birthday. A qualifying
  valid dose administered at age 16 years minus 4 days through the day before the 19th birthday can complete the series
  when it is the only administered dose in that series. The grace period applies in evaluation and forecasting.

#### Meningococcal B

Corrected an issue affecting some patient histories containing both Bexsero and Trumenba. In these cases, ICE could fail
to select the appropriate MenB series after converting the Bexsero two-dose series to a three-dose series, resulting in
empty clinical output. ICE now selects the series and returns evaluations and forecasts for these histories.

Affected histories contain a Trumenba dose (CVX 162 or 316) and a Bexsero dose (CVX 163), with Bexsero as the most recent
dose, where history evaluation converted the Bexsero two-dose series to the three-dose series before series selection.

#### Pneumococcal

Updated adult risk-based supplemental text to distinguish routine vaccination beginning at age 50 from recommendations
for adults ages 19–49 with certain risk factors.

#### RSV

Corrected the selected series and season displayed with a recommendation when an adult has an infant RSV vaccination
history. ICE now displays the series that produced the recommendation instead of potentially selecting the infant
series or pairing the adult series with the infant season. Dose evaluations continue to show the infant series and its
season when applicable. The issue affected patients assessed at age 20 months or older who had an RSV dose given at infant
age; both the infant and adult series were selected, and the series reported with the recommendation could vary between
otherwise identical requests.

RSV CVX codes 304, 314, and 315 are now identified as unspecified formulations. This allows the existing same-day
duplicate-dose rules to evaluate an unspecified RSV dose alongside a formulation-specific dose given on the same day.
Previously, the duplicate-dose rule did not apply to these codes, so the evaluation of such a same-day pair depended on
processing order.

### General Rules

- When a dose is invalid because it was administered after the vaccine's configured CVX end date, ICE
  retains `VACCINE_NOT_ALLOWED` and omits the redundant `VACCINE_NOT_ALLOWED_FOR_THIS_DOSE` reason when both apply. The dose
  remains invalid, and other applicable reasons may still be returned.
- ICE adds support for routing a vaccine dose that may be considered by more than one vaccine group and validates that
  the same dose component does not remain in multiple groups after history evaluation. The current Varicella rule removes
  CVX 121 from Varicella evaluation; the supported-vaccine reference lists it under Zoster. This prepares for future rule
  work and does not add CVX 121 to the Varicella supported-vaccine list.
- Same-day vaccine components are ordered deterministically during processing. This addresses dependence on request order;
  individual clinical outcomes should be validated using the applicable regression scenarios. The issue affected histories
  with more than one vaccine component administered on the same date, where reordering those administrations in the request
  could change which component was processed first.

### Core Service and Configuration

- Updated Spring Boot from 4.1.1 to 4.1.2 and refreshed supporting dependencies.
- Restored complete CVX vaccine display names truncated during the YAML migration and corrected several display-label
  errors, including missing formulation details and vaccine product information.
- ICE now fails startup if a required rules package cannot be loaded; previously, it could log the failure and continue.
- When rule sources are present on the classpath, the knowledge loader uses them instead of a leftover precompiled model.
- The service includes OpenTelemetry support. The bundled configuration sets trace sampling probability to `1.0` and
  disables OTLP metrics export. Actual telemetry export depends on the deployment configuration.

### FHIR Interface

- Updated FHIR R6 series, season, dose-count, target-disease, and schedule-authority representations. When an evaluated
  component lacks disease mapping, ICE uses the vaccine group's diseases and logs a warning rather than failing the response.
- Refined `OperationOutcome` issue classification and warning detection based on issue severity.
