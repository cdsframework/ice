# Contextual Conditions

**Applicability:** ICE FHIR API (FHIR R6) and direct ICE SOAP/vMR contextual-condition observations.

This reference lists the supported IVCI contextual condition codes and their equivalent ICE disease and
disease-immunity-source meanings. FHIR support is available as of ICE 2.59.1.

The `$immds-forecast` operation accepts these as repeating `observation` input parameters. Each contextual condition `Observation`
must include `resourceType: "Observation"`, `status: "final"`, a `code.coding` with one of the supported codes below, and
`valueDateTime` for the date the condition was documented, verified, or established. Use the IVCI code in the request; do not send
the mapped ICE disease or immunity source value in its place.

| IVCI code | Contextual condition                                                   | ICE disease mapping                            | ICE immunity source                       |
|-----------|------------------------------------------------------------------------|------------------------------------------------|-------------------------------------------|
| `018`     | Laboratory Evidence of Immunity or confirmation of Hepatitis A disease | SNOMED CT `40468003` — Viral hepatitis, type A | `PROOF_OF_IMMUNITY` — Proof of Immunity   |
| `019`     | Laboratory Evidence of Immunity or confirmation of Hepatitis B disease | SNOMED CT `66071002` — Type B viral hepatitis  | `PROOF_OF_IMMUNITY` — Proof of Immunity   |
| `020`     | Laboratory Evidence of Immunity for Measles                            | SNOMED CT `14189004` — Measles                 | `PROOF_OF_IMMUNITY` — Proof of Immunity   |
| `021`     | Laboratory Evidence of Immunity for Mumps                              | SNOMED CT `36989005` — Mumps                   | `PROOF_OF_IMMUNITY` — Proof of Immunity   |
| `022`     | Laboratory Evidence of Immunity for Rubella                            | SNOMED CT `36653000` — Rubella                 | `PROOF_OF_IMMUNITY` — Proof of Immunity   |
| `023`     | Laboratory Evidence of Immunity or confirmation of Varicella disease   | SNOMED CT `38907003` — Varicella               | `PROOF_OF_IMMUNITY` — Proof of Immunity   |
| `024`     | Healthcare provider verified history of or diagnosis of Varicella      | SNOMED CT `38907003` — Varicella               | `DISEASE_DOCUMENTED` — Disease Documented |

The IVCI coding system is `https://ivci.org/contextual-conditions/usa/cdc-cdsi`. Disease codes use `http://snomed.info/sct`; source
codes use `https://terminology.cdsframework.org/ice/disease-immunity-source`.

For FHIR requests, if an observation does not use a configured IVCI contextual-condition code, ICE omits it from the IMMDS forecast
input and returns an `OperationOutcome` warning. For the broader operation contract, see the
[FHIR R6 Implementation Guide](../implementation-guides/ICE-FHIR-R6-Implementation-Guide.md).

## Direct vMR observations

Send the IVCI code in `observationFocus` and the documentation date in `observationEventTime`. The vMR code system may be the
OID `2.16.840.1.113883.3.795.12.100.52` or the IVCI URI above. No disease-immunity `observationValue` is required:

```xml
<observationResult>
    <templateId root="2.16.840.1.113883.3.795.11.6.3.1"/>
    <id root="example-contextual-condition"/>
    <observationFocus code="024" codeSystem="2.16.840.1.113883.3.795.12.100.52"/>
    <observationEventTime low="20160101" high="20160101"/>
</observationResult>
```

Codes `018`–`024` determine a combined disease-and-source focus concept. Existing disease/source observations normalize to
that same concept before immunity processing; their accepted combinations remain supported. The observation date and the
source-specific evaluation and recommendation reasons retain their existing meaning. Unknown direct vMR codes do not confer
immunity; the FHIR warning behavior described above applies to FHIR requests.
