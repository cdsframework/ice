# Series and Season Overrides

These runtime properties customize immunization series and seasons defined in
ICE. They are bound to the `ice` configuration prefix and are defined in
`org.cdsframework.ice.config.IceProperties`.

Series and season overrides are service-wide configuration, not request
options. They are independent of `enable-dose-override-feature`; that flag
controls only request-supplied administered-dose validity overrides. ICE binds
the configured series and season override maps separately and applies them
when constructing the effective schedule. Because schedules are preloaded and
cached, changing configured override maps normally requires schedule
reconstruction or a service restart.

Overrides can be supplied through `application.yml`, command-line arguments, or
the environment-based mechanisms described in
[Environment-based configuration](#environment-based-configuration).

## Structure and formats

- Series overrides are keyed by a series identifier, such as
  `HPV_2_DOSE_SERIES`.
- Season overrides are keyed by a season identifier, such as
  `RSV_20242025_SEASON`.
- Dose-level overrides are keyed by a 1-based dose number.
- Vaccine-level overrides inside a dose are keyed by a vaccine CVX code, such
  as `213`.
- Dose interval overrides are keyed by a `(from-dose, to-dose)` pair of 1-based
  dose numbers.

Durations—ages and intervals—use ICE time strings such as `9y-4d` (9 years
minus four days), `6m` (6 months), `30d` (30 days), and `2w` (2 weeks). Dates
use ISO `YYYY-MM-DD` format. Recurring month-and-day values use `MM-DD` format.

## Complete YAML example

```yaml
ice:
  series-overrides:
    HPV_2_DOSE_SERIES:
      number-of-doses-in-series: 3
      recurring-doses-after-series-complete: false
      seasons:
        - RSV_20242025_SEASON
      dose-overrides:
        1:
          absolute-minimum-age: 9y-4d
          minimum-age: 9y
          earliest-recommended-age: 9y
          earliest-recommended-date: 2026-08-01
          absolute-maximum-age: 27y
          series-vaccine-overrides:
            '62':
              preferred: true
              allowable-minimum-age-of-use: 9y
      dose-interval-overrides:
        1:
          2:
            absolute-minimum-interval: 30d
            minimum-interval: 12w
            earliest-recommended-interval: 16w
            latest-recommended-interval: 6m
  season-overrides:
    RSV_20242025_SEASON:
      start-date: 2024-08-01
      recommendation-start-date: 2024-09-01
      end-date: 2025-03-31
    RSV_DEFAULT_SEASON:
      default-start-month-and-day: 08-01
      default-stop-month-and-day: 03-31
```

## Series-level overrides

Configure series-wide properties under
`ice.series-overrides.<SERIES_ID>`.

Source files:
`opencds-decision-support-service/src/main/resources/data/seriesPlanDefinitions/*.yml`

| Property                                | Type           | Description                                                                                                                            |
|-----------------------------------------|----------------|----------------------------------------------------------------------------------------------------------------------------------------|
| `number-of-doses-in-series`             | Integer        | The total number of doses required to complete the primary series.                                                                     |
| `recurring-doses-after-series-complete` | Boolean        | If `true`, the series continues to recommend additional doses, such as boosters or annual doses, after the primary series is complete. |
| `seasons`                               | List of String | Replaces the list of season identifiers associated with the series. Each value must match a season known to ICE.                       |

Command-line examples:

```bash
--ice.series-overrides.COVID_19_AUG_2025_LT_2_SERIES.recurring-doses-after-series-complete=true
--ice.series-overrides.HPV_2_DOSE_SERIES.number-of-doses-in-series=3
--ice.series-overrides.RSV_INFANT_SERIES.seasons[0]=RSV_20242025_SEASON
--ice.series-overrides.RSV_INFANT_SERIES.seasons[1]=RSV_DEFAULT_SEASON
```

## Dose overrides

Dose-level overrides modify age constraints and recommended dates for a
specific dose within a series. Configure them under
`ice.series-overrides.<SERIES_ID>.dose-overrides.<DOSE_NUMBER>`.

Source files:
`opencds-decision-support-service/src/main/resources/data/seriesPlanDefinitions/*.yml`

| Property                    | Type                | Description                                                                                                                  |
|-----------------------------|---------------------|------------------------------------------------------------------------------------------------------------------------------|
| `absolute-minimum-age`      | Duration            | The lowest age at which this dose is considered valid. Administrations before this age result in an `invalid` evaluation.    |
| `minimum-age`               | Duration            | The earliest age at which the dose can be recommended for administration, used for `Earliest Date`.                          |
| `earliest-recommended-age`  | Duration            | The age at which the dose is routinely recommended, used for `Earliest Recommended Date`.                                    |
| `earliest-recommended-date` | Date (`YYYY-MM-DD`) | A fixed date for the earliest recommendation, used for `Earliest Recommended Date` if `earliest-recommended-age` is not set. |
| `absolute-maximum-age`      | Duration            | The maximum age at which this dose is considered valid. Administrations after this age result in an `invalid` evaluation.    |

Command-line examples:

```bash
--ice.series-overrides.HPV_2_DOSE_SERIES.dose-overrides.1.earliest-recommended-age=9y
--ice.series-overrides.HPV_2_DOSE_SERIES.dose-overrides.1.absolute-minimum-age=9y
--ice.series-overrides.HPV_2_DOSE_SERIES.dose-overrides.1.absolute-maximum-age=27y
--ice.series-overrides.COVID_19_AUG_2025_LT_2_SERIES.dose-overrides.1.earliest-recommended-date=2025-08-01
```

Do not confuse these configured dose-property overrides with the
request-supplied administered-dose validity override controlled by
`enable-dose-override-feature`. That request behavior is described in
[Runtime Configuration](runtime-configuration.md).

### Example: Recommend HPV beginning at age 9

To configure the first HPV dose to be recommended beginning at age 9, set the
earliest recommended age for dose 1 in both HPV series:

```yaml
ice:
  series-overrides:
    HPV_2_DOSE_SERIES:
      dose-overrides:
        1:
          earliest-recommended-age: 9y
    HPV_3_DOSE_SERIES:
      dose-overrides:
        1:
          earliest-recommended-age: 9y
```

This changes the recommended age without changing the minimum age or other
series properties. These overrides apply service-wide. Restart ICE after
changing the configuration so the schedules are reconstructed.

Preserve the override in your deployment configuration when upgrading ICE, and
verify it against the new release's guidance and expected forecasts.

## Vaccine-specific dose overrides

Vaccine-level overrides apply to a specific vaccine, identified by CVX code,
when used to satisfy a specific dose in a series. Configure them under
`ice.series-overrides.<SERIES_ID>.dose-overrides.<DOSE_NUMBER>.series-vaccine-overrides.<CVX_CODE>`.

Source files:
`opencds-decision-support-service/src/main/resources/data/seriesPlanDefinitions/*.yml`

| Property                       | Type     | Description                                                                                                        |
|--------------------------------|----------|--------------------------------------------------------------------------------------------------------------------|
| `preferred`                    | Boolean  | If `true`, this vaccine is prioritized when recommending which product to use for this dose.                       |
| `allowable-minimum-age-of-use` | Duration | The vaccine-specific minimum age; if this vaccine is administered before this age, the dose is considered invalid. |

Command-line examples:

```bash
--ice.series-overrides.COVID_19_AUG_2025_LT_2_SERIES.dose-overrides.1.series-vaccine-overrides.213.allowable-minimum-age-of-use=6m
--ice.series-overrides.HPV_2_DOSE_SERIES.dose-overrides.1.series-vaccine-overrides.62.preferred=true
```

## Interval overrides

Dose interval overrides modify constraints between two specific doses in a
series. Configure them under
`ice.series-overrides.<SERIES_ID>.dose-interval-overrides.<FROM_DOSE>.<TO_DOSE>`,
where both dose numbers are 1-based. The doses need not be adjacent; for
example, `1.3` overrides the interval from dose 1 to dose 3. An override must
name a dose pair that the series plan definition already configures.

Source files:
`opencds-decision-support-service/src/main/resources/data/seriesPlanDefinitions/*.yml`

| Property                        | Type     | Description                                                                                          |
|---------------------------------|----------|------------------------------------------------------------------------------------------------------|
| `absolute-minimum-interval`     | Duration | The minimum required time between the from dose and the to dose for the to dose to be valid.         |
| `minimum-interval`              | Duration | The minimum interval used to recommend the next dose as early as possible, used for `Earliest Date`. |
| `earliest-recommended-interval` | Duration | The routine interval between doses, used for `Earliest Recommended Date`.                            |
| `latest-recommended-interval`   | Duration | The interval after which the next dose is considered overdue, used for `Latest Recommended Date`.    |

Command-line examples:

```bash
--ice.series-overrides.COVID_19_AUG_2025_LT_2_SERIES.dose-interval-overrides.1.2.absolute-minimum-interval=30d
--ice.series-overrides.HPV_3_DOSE_SERIES.dose-interval-overrides.2.3.minimum-interval=12w
--ice.series-overrides.HPV_3_DOSE_SERIES.dose-interval-overrides.2.3.earliest-recommended-interval=16w
--ice.series-overrides.HEP_B_ADULT_3_DOSE_SERIES.dose-interval-overrides.1.3.absolute-minimum-interval=16w
```

ICE validates intervals at startup and does not start when a series plan
definition or override contains an invalid interval. An interval is invalid
when its from dose is not before its to dose, when either dose is outside the
series, or when a related action names an `action-id` that is not a dose in the
same plan definition. The to dose may be one past the last dose in the series,
which constrains the next dose after the series; for example, the one-dose
influenza series sets an interval from dose 1 to dose 2. A dose pair may appear in more than one interval
constraint when the constraints agree; constraints that give one interval
different values for the same dose pair are rejected.

Some vaccine group rules evaluate an interval themselves, and an override of
that interval does not change evaluation. The HPV 3-dose series rules evaluate
the absolute minimum interval from dose 1 to dose 3 by the date of dose 3, so
`HPV_3_DOSE_SERIES.dose-interval-overrides.1.3.absolute-minimum-interval` has no
effect.

## Season overrides

ICE automatically creates annual influenza and infant RSV seasons. If you use standard dates, no configuration changes
are needed. To customize one season, use its annual identifier under `ice.season-overrides`. For example, use
`20262027_INFLUENZA_SEASON` for influenza or `RSV_20262027_SEASON` for infant RSV in 2026–2027.

ICE creates these seasons from the original supporting data before applying overrides. An override changes only the
season it names. Configure each year that needs custom dates separately. See the
[2026–2027 RSV example and upgrade guidance](#season-determination-logic).

Use absolute dates for an individual season. Recurring default seasons such as `RSV_DEFAULT_SEASON` use month and day
values. Changing a default season does not change the dates of generated seasons.

Source file:
`opencds-decision-support-service/src/main/resources/data/knowledgeModule/org.nyc.cir.ice/ice-supporting-data/supportedSeasons.yml`

| Property                      | Type                | Description                                                                                         |
|-------------------------------|---------------------|-----------------------------------------------------------------------------------------------------|
| `start-date`                  | Date (`YYYY-MM-DD`) | The start date of the season. Doses administered before this date in a seasonal series are invalid. |
| `recommendation-start-date`   | Date (`YYYY-MM-DD`) | The first recommended forecast date in the season. It does not change the earliest date.            |
| `end-date`                    | Date (`YYYY-MM-DD`) | The end date of the season. Doses administered after this date in a seasonal series are invalid.    |
| `default-start-month-and-day` | `MM-DD`             | The recurring start month and day for the default season.                                           |
| `default-stop-month-and-day`  | `MM-DD`             | The recurring stop month and day for the default season.                                            |

The recommendation start date must fall between the season start and end dates, inclusive. When it is omitted, ICE uses the season
start date as the effective recommendation boundary. It moves only the recommended date: the earliest date can be as early as the
season start date. It does not change season membership or the validity of a dose administered between the season start and
recommendation start dates. Recommendation start dates are not supported for default seasons.

Command-line examples:

```bash
--ice.season-overrides.RSV_20242025_SEASON.start-date=2024-08-01
--ice.season-overrides.RSV_20242025_SEASON.recommendation-start-date=2024-09-01
--ice.season-overrides.RSV_20242025_SEASON.end-date=2025-03-31
--ice.season-overrides.RSV_DEFAULT_SEASON.default-start-month-and-day=08-01
--ice.season-overrides.RSV_DEFAULT_SEASON.default-stop-month-and-day=03-31
```

## Environment-based configuration

### Individual environment variables

Spring Boot removes hyphens and uses underscores for property hierarchy
separators when binding environment variables. Remove all underscores from the
series or season identifier in the variable name, including those in vaccine
group names (`COVID_19` becomes `COVID19`; `HEP_A` becomes `HEPA`). Keep the
underscores separating property levels.

ICE resolves these case-insensitive aliases to the original identifiers. Existing
YAML and command-line identifiers with underscores remain supported. Unknown or
ambiguous aliases are rejected. Configure each series or season using only one
identifier form; mixing canonical and alias keys for the same override is rejected.

```bash
# Change a series-wide property.
ICE_SERIESOVERRIDES_HPV2DOSESERIES_NUMBEROFDOSESINSERIES=3
ICE_SERIESOVERRIDES_HEPA2DOSECHILDADULTSERIES_RECURRINGDOSESAFTERSERIESCOMPLETE=true

# Change one dose property in a series.
ICE_SERIESOVERRIDES_HPV2DOSESERIES_DOSEOVERRIDES_1_EARLIESTRECOMMENDEDAGE=9y

# Change an interval between two doses.
ICE_SERIESOVERRIDES_HPV2DOSESERIES_DOSEINTERVALOVERRIDES_1_2_MINIMUMINTERVAL=12w

# Change a product-specific property for a dose.
ICE_SERIESOVERRIDES_HPV2DOSESERIES_DOSEOVERRIDES_1_SERIESVACCINEOVERRIDES_62_PREFERRED=true

# Set fixed dates for a season.
ICE_SEASONOVERRIDES_RSV20242025SEASON_STARTDATE=2024-08-01
ICE_SEASONOVERRIDES_RSV20242025SEASON_RECOMMENDATIONSTARTDATE=2024-09-01
ICE_SEASONOVERRIDES_RSV20242025SEASON_ENDDATE=2025-03-31
ICE_SEASONOVERRIDES_COVID19AUG2026SEASON_RECOMMENDATIONSTARTDATE=2026-09-02

# Set recurring month/day boundaries for a season.
ICE_SEASONOVERRIDES_RSVDEFAULTSEASON_DEFAULTSTARTMONTHANDDAY=08-01
ICE_SEASONOVERRIDES_RSVDEFAULTSEASON_DEFAULTSTOPMONTHANDDAY=03-31
```

### `SPRING_APPLICATION_JSON`

Set `SPRING_APPLICATION_JSON` to a JSON document with the same structure as the
YAML configuration. This example changes the first-dose recommended age in both
HPV series:

```bash
SPRING_APPLICATION_JSON='{
  "ice": {
    "series-overrides": {
      "HPV_2_DOSE_SERIES": {"dose-overrides": {"1": {"earliest-recommended-age": "9y"}}},
      "HPV_3_DOSE_SERIES": {"dose-overrides": {"1": {"earliest-recommended-age": "9y"}}}
    },
    "season-overrides": {
      "RSV_DEFAULT_SEASON": {
        "default-start-month-and-day": "08-01",
        "default-stop-month-and-day": "03-31"
      }
    }
  }
}'
```

The whole document is one value, so all environment-supplied overrides must be
combined into a single `SPRING_APPLICATION_JSON` variable.

### Additional configuration file

Mount a YAML file containing the overrides, such as a Kubernetes ConfigMap, and
point `SPRING_CONFIG_ADDITIONAL_LOCATION` at it:

```bash
SPRING_CONFIG_ADDITIONAL_LOCATION=optional:file:/config/ice-overrides.yml
```

The file uses the same structure as the
[Complete YAML example](#complete-yaml-example), and its values take precedence
over the packaged `application.yml`.

## Season determination logic

ICE materializes missing annual seasons for RSV and influenza before applying seasonal overrides. Each missing season after the
first explicit season inherits the unmodified values of the latest preceding explicit season, with its dates and identifier advanced
into the appropriate year. Default seasons are not inheritance templates. COVID-19 and H1N1 do not participate in this generation.

At startup, ICE generates every annual season through the final supported season, which ends in 2100, so every override target and
every season an evaluation can use is validated once. Before rules run, each evaluation receives its own copies of the series and
of the seasons it needs. For RSV and influenza these are the default seasons and the contiguous seasons from the one in effect on
the earliest of the evaluation date and the administration dates of vaccines targeting that vaccine group, through the season
after the one in effect on the latest of those dates, which next-season forecasts use. A date in a season's off-season is in effect
for that season. Administrations of vaccines for other vaccine groups do not affect the RSV or influenza seasons selected, and other
vaccine groups receive all of their seasons. The shared cached schedule is not modified.

Generated seasons may not end after 2100. Dates later than that do not fail the evaluation; the season rules below describe how
they are handled. An override keyed by a season after 2100 that the supporting data does not define does not reference a supported
season and is rejected at startup, as is an override that moves a generated season's end past 2100. Explicitly defined seasons are
exempt from this limit: one that ends after 2100 is kept and can be overridden.

For example, an override keyed by `RSV_20262027_SEASON` can configure a season absent from the source YAML:

```yaml
ice:
  season-overrides:
    RSV_20262027_SEASON:
      start-date: 2026-09-01
      recommendation-start-date: 2026-10-01
      end-date: 2027-03-31
```

This override affects only 2026-2027. The next season inherits its own values from the applicable explicit source season. The same
rule applies when an override targets an explicitly defined season: its overridden values do not become templates for later years.

**Upgrading from ICE 2.61.1** — Earlier versions could use the dates of the last defined season to project later seasons.
If you relied on overrides for `20152016_INFLUENZA_SEASON` or `RSV_20242025_SEASON` to change later years, add an override
for each year that needs custom dates. Changing the recurring default season also does not change generated seasons.

After generation and overrides, ICE validates the effective dates at startup. Absolute season ranges may have gaps but cannot
overlap, including at an inclusive boundary. Recommendation start must be within the season; if it is absent, its effective value
is the season start. Invalid configurations fail rather than altering adjacent season dates. Evaluations only select from the
validated seasons, so a configuration that passes startup validation does not fail an evaluation.

Season selection then follows these rules:

1. **Direct selection:** Current evaluations and historical administrations use the individually defined season associated with
   their
   series. Generated seasons participate in the same rules as explicit seasons. They inherit their explicit template's series
   associations; nonseasonal series, including the RSV adult series, remain nonseasonal.
2. **Off-season handling:** Where permitted, the earlier season's off-season ends the day before the next season's effective start,
   including any override to that start, unless that day is a year or more past the recurring default boundary; the off-season then
   ends at that boundary, so it never bridges multiple undefined years. This does not extend the actual start/end dates used to
   determine dose validity. When no next season exists, the existing recurring default boundary remains available for off-season
   handling.
   The earliest date never falls in an off-season: an earliest date falling after the season end but before the next season's
   start is moved to that start, not to the next season's recommendation start. A recommended date falling after the season end
   but before the next season's recommendation start, whether in the off-season or between the next season's start and its
   recommendation start, is moved to that recommendation start. The two dates are checked independently. This applies to every
   seasonal vaccine group, including RSV, and dose validity continues to use the season's actual dates.
3. **Historical defaults:** For RSV and influenza, default projection applies before the first explicit season or when no explicit
   season exists. It does not bypass a generated or overridden season in later years. Other vaccine groups retain their existing
   default behavior. Historical projections and their forecasts retain annual boundaries across gaps before the first explicit
   season.
4. **After the final supported season:** The final supported season is the last season of the vaccine group: the generated season
   ending in 2100, or a later explicitly defined season when one follows it. For RSV and influenza, no season applies to a date
   after the final supported season and its off-season, and default projection does not resume. An administration on such a date is
   placed in the final supported season's
   series and evaluated by the same outside-season rules as any other dose outside its season. Influenza doses are Invalid with
   reason `OUTSIDE_FLU_VAC_SEASON`. RSV infant series doses follow the existing RSV rules: a dose given to a patient younger than
   8 months is Valid with reason `OUTSIDE_SEASON`. An evaluation date after the final supported season produces no seasonal
   series, so the vaccine group returns no seasonal forecast. Within the final supported season there is no next-season forecast:
   a series complete for that season, or one whose next dose falls due after the season ends, is Not Recommended rather than
   recommended for a season ICE does not generate. Nonseasonal
   series, including the RSV adult series, are unaffected.

The general rules in `org.cdsframework^ICE^1.0.0.drl` prepare the request-owned `SeasonalConfiguration` and select current and past
seasons. Java supporting-data loading establishes generated series associations; `TargetSeasons` derives off-season boundaries.
The prior-season projection rules formerly in `CandidateSeriesInitialization.drl` are no longer used.
