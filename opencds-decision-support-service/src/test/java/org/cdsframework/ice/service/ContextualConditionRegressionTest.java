package org.cdsframework.ice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import org.cdsframework.fhir.CodeSystemConcept;
import org.cdsframework.ice.config.CdsEngineProperties;
import org.cdsframework.ice.config.IceProperties;
import org.cdsframework.ice.supportingdata.ICEConceptType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.kie.api.KieBase;
import org.kie.api.KieServices;
import org.kie.api.runtime.KieSession;
import org.opencds.config.api.service.ConceptDeterminationMethodService;
import org.opencds.config.api.service.ConceptService;
import org.opencds.config.api.service.KnowledgeModuleService;
import org.opencds.config.mapper.util.RestConfigUtil;
import org.opencds.config.service.ConceptServiceImpl;
import org.opencds.vmr.v1_0.internal.Demographics;
import org.opencds.vmr.v1_0.internal.EvalTime;
import org.opencds.vmr.v1_0.internal.EvaluatedPerson;
import org.opencds.vmr.v1_0.internal.ObservationResult;
import org.opencds.vmr.v1_0.internal.ObservationValue;
import org.opencds.vmr.v1_0.internal.SubstanceAdministrationEvent;
import org.opencds.vmr.v1_0.internal.concepts.ImmunizationConcept;
import org.opencds.vmr.v1_0.internal.concepts.ObservationFocusConcept;
import org.opencds.vmr.v1_0.internal.datatypes.CD;
import org.opencds.vmr.v1_0.internal.datatypes.IVLDate;
import org.opencds.vmr.v1_0.mappings.in.BuildOpenCDSConceptLists;
import org.opencds.vmr.v1_0.mappings.in.FactLists;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = { IceProperties.class, CdsEngineProperties.class },
                      initializers = ConfigDataApplicationContextInitializer.class)
@TestPropertySource(properties = "spring.config.import=classpath:application.yml,"
        + "classpath:data/knowledgeCommon/org.cdsframework.ice/ice-supporting-data/iceSupportingData.yml,"
        + "classpath:data/knowledgeModule/org.nyc.cir.ice/ice-supporting-data/iceSupportingData.yml")
@EnableConfigurationProperties({ IceProperties.class, CdsEngineProperties.class })
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ContextualConditionRegressionTest
{
    private record DoseResult(String series,
                              String group,
                              int number,
                              DoseStatus status,
                              List<String> validReasons,
                              List<String> invalidReasons,
                              List<String> acceptedReasons,
                              List<String> notEvaluatedReasons)
    {
    }

    private record Result(List<String> immunity,
                          List<String> forecasts,
                          List<DoseResult> doses)
    {
    }

    private static final LocalDate EVALUATION_DATE = LocalDate.of(2026, 1, 1);
    private static final String IVCI_OID = "2.16.840.1.113883.3.795.12.100.52";

    private static CD code(final String system, final String value)
    {
        final CD code = new CD();
        code.setCodeSystem(system);
        code.setCode(value);
        return code;
    }

    private static ObservationResult observation(final String id, final String system, final String code, final String source,
            final LocalDate date)
    {
        final ObservationResult observation = new ObservationResult();
        observation.setId(id);
        observation.setObservationFocus(code(system, code));
        final IVLDate time = new IVLDate();
        time.setLow(date);
        time.setHigh(date);
        observation.setObservationEventTime(time);
        if (source != null)
        {
            final ObservationValue value = new ObservationValue();
            value.setConcept(code("2.16.840.1.113883.3.795.12.100.8", source));
            observation.setObservationValue(value);
        }
        return observation;
    }

    @Autowired
    private CdsEngineProperties cdsEngineProperties;

    @Autowired
    private IceProperties iceProperties;

    private KieBase rules;
    private ConceptService concepts;

    @BeforeAll
    void loadRulesAndMappings() throws Exception
    {
        rules = KieServices.get().getKieClasspathContainer().newKieBase(null);
        final ConceptDeterminationMethodService methods = mock(ConceptDeterminationMethodService.class);
        try (final InputStream input = getClass().getResourceAsStream("/config/conceptDeterminationMethods/cdm.xml"))
        {
            assertThat(input).isNotNull();
            when(methods.getAll()).thenReturn(new RestConfigUtil().unmarshalCdms(input));
        }
        final KnowledgeModuleService modules = mock(KnowledgeModuleService.class);
        when(modules.getAll()).thenReturn(List.of());
        concepts = new ConceptServiceImpl(methods, modules);
    }

    @ParameterizedTest
    @CsvSource({ "018,40468003,HEP_A,PROOF_OF_IMMUNITY", "019,66071002,HEP_B,PROOF_OF_IMMUNITY",
            "020,14189004,MEASLES,PROOF_OF_IMMUNITY", "021,36989005,MUMPS,PROOF_OF_IMMUNITY",
            "022,36653000,RUBELLA,PROOF_OF_IMMUNITY", "023,38907003,VARICELLA,PROOF_OF_IMMUNITY",
            "024,38907003,VARICELLA,DISEASE_DOCUMENTED" })
    void directAndLegacyInputsProduceIdenticalImmunityAndForecasts(final String ivci, final String snomed, final String disease,
            final String source) throws Exception
    {
        // Characterize equivalence to the established legacy policy; no clinical policy changes.
        final LocalDate date = LocalDate.of(2016, 1, 1);
        final Result legacy = evaluate(List.of(observation("legacy", "2.16.840.1.113883.6.96", snomed, source, date)));
        assertThat(legacy.immunity()).containsExactly(
                "SUPPORTED_DISEASE_CONCEPT.%s|%s|EVALUATION_REASON_CONCEPT.%s|RECOMMENDATION_REASON_CONCEPT.%s".formatted(disease,
                        date, source, source));
        assertThat(legacy.forecasts()).isNotEmpty();
        final Result futureLegacy =
                evaluate(List.of(observation("legacy", "2.16.840.1.113883.6.96", snomed, source, EVALUATION_DATE.plusDays(1))));
        for (final String system : List.of(IVCI_OID, "http://ivci.org/CodeSystem/contextual-condition"))
        {
            final Result direct = evaluate(List.of(observation("direct", system, ivci, null, date)));
            assertThat(direct).isEqualTo(legacy);
            final Result futureDirect = evaluate(List.of(observation("direct", system, ivci, null, EVALUATION_DATE.plusDays(1))));
            assertThat(futureDirect).isEqualTo(futureLegacy);
            // A single MMR disease does not make the patient immune to the entire MMR series.
            if (!List.of("MEASLES", "MUMPS", "RUBELLA").contains(disease))
                assertThat(futureDirect.forecasts()).isNotEqualTo(direct.forecasts());
        }
    }

    @ParameterizedTest
    @CsvSource({ "018,40468003,PROOF_OF_IMMUNITY,83", "019,66071002,PROOF_OF_IMMUNITY,08", "020,14189004,PROOF_OF_IMMUNITY,05",
            "021,36989005,PROOF_OF_IMMUNITY,07", "022,36653000,PROOF_OF_IMMUNITY,06", "023,38907003,PROOF_OF_IMMUNITY,21",
            "024,38907003,DISEASE_DOCUMENTED,21", "020+021+022,14189004+36989005+36653000,PROOF_OF_IMMUNITY,03" })
    void directAndLegacyEvidenceProduceIdenticalDoseEvaluationsAcrossImmunityDate(final String ivciCodes, final String snomedCodes,
            final String source, final String cvx) throws Exception
    {
        // The maintained pre-evaluation immunity rule applies on and after the immunity date.
        final LocalDate immunityDate = LocalDate.of(2016, 1, 1);
        final List<ObservationResult> legacyObservations = Arrays.stream(snomedCodes.split("\\+"))
                .map(value -> observation(value, "2.16.840.1.113883.6.96", value, source, immunityDate))
                .toList();
        for (final int offset : List.of(-1, 0, 1))
        {
            final LocalDate administrationDate = immunityDate.plusDays(offset);
            final Result legacy = evaluate(legacyObservations, cvx, administrationDate);
            assertThat(legacy.doses()).as("CVX %s at immunity date offset %s", cvx, offset).isNotEmpty().allSatisfy(dose ->
            {
                assertThat(dose.status()).isEqualTo(offset < 0 ? DoseStatus.VALID : DoseStatus.ACCEPTED);
                assertThat(dose.invalidReasons()).isEmpty();
                assertThat(dose.notEvaluatedReasons()).isEmpty();
                if (offset < 0)
                    assertThat(dose.acceptedReasons()).isEmpty();
                else
                    assertThat(dose.acceptedReasons()).containsOnly("EVALUATION_REASON_CONCEPT." + source);
            });
            for (final String system : List.of(IVCI_OID, "http://ivci.org/CodeSystem/contextual-condition"))
            {
                final List<ObservationResult> directObservations = Arrays.stream(ivciCodes.split("\\+"))
                        .map(value -> observation(value, system, value, null, immunityDate))
                        .toList();
                assertThat(evaluate(directObservations, cvx, administrationDate)).as("IVCI %s using %s at immunity date offset %s",
                        ivciCodes, system, offset).isEqualTo(legacy);
            }
        }
    }

    @Test
    void combinedMmrEvidencePreservesForecastAndEvaluationDateBoundary() throws Exception
    {
        final List<ObservationResult> legacy =
                List.of(observation("measles", "2.16.840.1.113883.6.96", "14189004", "PROOF_OF_IMMUNITY", EVALUATION_DATE),
                        observation("mumps", "2.16.840.1.113883.6.96", "36989005", "PROOF_OF_IMMUNITY", EVALUATION_DATE),
                        observation("rubella", "2.16.840.1.113883.6.96", "36653000", "PROOF_OF_IMMUNITY", EVALUATION_DATE));
        final List<ObservationResult> direct = List.of(observation("measles", IVCI_OID, "020", null, EVALUATION_DATE),
                observation("mumps", IVCI_OID, "021", null, EVALUATION_DATE),
                observation("rubella", IVCI_OID, "022", null, EVALUATION_DATE));
        final Result result = evaluate(direct);
        assertThat(result).isEqualTo(evaluate(legacy));
        assertThat(result.immunity()).hasSize(3);
        assertThat(result.forecasts()).filteredOn(value -> value.startsWith("SUPPORTED_SERIES.MMR_2_DOSE_SERIES|"))
                .singleElement()
                .asString()
                .contains("|NOT_RECOMMENDED|")
                .contains("RECOMMENDATION_REASON_CONCEPT.PROOF_OF_IMMUNITY");
        final Result future = evaluate(List.of(observation("measles", IVCI_OID, "020", null, EVALUATION_DATE.plusDays(1)),
                observation("mumps", IVCI_OID, "021", null, EVALUATION_DATE.plusDays(1)),
                observation("rubella", IVCI_OID, "022", null, EVALUATION_DATE.plusDays(1))));
        assertThat(future.forecasts()).isEqualTo(evaluate(List.of()).forecasts());
    }

    @Test
    void mixedSourceMmrEvidenceMatchesAllLegacyEvidence() throws Exception
    {
        // ICE3-2199 asks whether SNOMED, ICD, and IVCI inputs can be combined for MMR.
        final List<ObservationResult> legacy =
                List.of(observation("measles", "2.16.840.1.113883.6.96", "14189004", "PROOF_OF_IMMUNITY", EVALUATION_DATE),
                        observation("mumps", "2.16.840.1.113883.6.96", "36989005", "PROOF_OF_IMMUNITY", EVALUATION_DATE),
                        observation("rubella", "2.16.840.1.113883.6.96", "36653000", "PROOF_OF_IMMUNITY", EVALUATION_DATE));
        final List<ObservationResult> mixed =
                List.of(observation("measles", "2.16.840.1.113883.6.96", "14189004", "PROOF_OF_IMMUNITY", EVALUATION_DATE),
                        observation("mumps", "2.16.840.1.113883.6.90", "B26.9", "PROOF_OF_IMMUNITY", EVALUATION_DATE),
                        observation("rubella", IVCI_OID, "022", null, EVALUATION_DATE));
        final Result result = evaluate(mixed);
        assertThat(result).isEqualTo(evaluate(legacy));
        assertThat(result.immunity()).hasSize(3);
        assertThat(result.forecasts()).filteredOn(value -> value.startsWith("SUPPORTED_SERIES.MMR_2_DOSE_SERIES|"))
                .singleElement()
                .asString()
                .contains("|NOT_RECOMMENDED|")
                .contains("RECOMMENDATION_REASON_CONCEPT.PROOF_OF_IMMUNITY");
    }

    @Test
    void everySupportedContextualConditionMapsToCombinedFocusConceptInBothSystems()
    {
        final List<CodeSystemConcept> supported =
                new SupportingDataService(cdsEngineProperties, iceProperties).lookupCodeSystemFromCanonicalUrl(
                        "https://terminology.cdsframework.org/PlanDefinition/ice-forecast|1.0.0",
                        ICEConceptType.CONTEXTUAL_CONDITION.getIceConceptTypeValue()).concept();
        assertThat(supported).isNotEmpty();
        for (final CodeSystemConcept concept : supported)
        {
            for (final String system : List.of(IVCI_OID, "http://ivci.org/CodeSystem/contextual-condition"))
            {
                final FactLists factLists = new FactLists();
                factLists.put(ObservationResult.class,
                        List.of(observation(concept.code(), system, concept.code(), null, EVALUATION_DATE)));
                final Map<Class<?>, List<?>> mapped = new HashMap<>();
                BuildOpenCDSConceptLists.buildConceptLists(concepts, factLists, mapped);
                assertThat(mapped.getOrDefault(ObservationFocusConcept.class, List.of())).as("IVCI %s using %s", concept.code(),
                                system)
                        .singleElement()
                        .extracting(focus -> ((ObservationFocusConcept) focus).getOpenCdsConceptCode())
                        .asString()
                        .matches("DISEASE_CONCEPT_[A-Z0-9_]+\\.(PROOF_OF_IMMUNITY|DISEASE_DOCUMENTED)");
            }
        }
    }

    @Test
    void unrelatedOrIncompleteEvidenceDoesNotConferImmunity() throws Exception
    {
        final Result empty = evaluate(List.of());
        assertThat(evaluate(List.of(observation("unknown", IVCI_OID, "999", null, EVALUATION_DATE)))).isEqualTo(empty);
        assertThat(evaluate(List.of(observation("wrong-system", "urn:wrong", "024", null, EVALUATION_DATE)))).isEqualTo(empty);
        assertThat(evaluate(List.of(observation("disease-only", "2.16.840.1.113883.6.96", "38907003", null, EVALUATION_DATE),
                observation("source-only", "urn:wrong", "unknown", "DISEASE_DOCUMENTED", EVALUATION_DATE)))).isEqualTo(empty);
    }

    @ParameterizedTest
    @CsvSource({ "40468003,HEP_A", "66071002,HEP_B", "14189004,MEASLES", "36989005,MUMPS", "36653000,RUBELLA" })
    void retainsLegacyDiseaseDocumentedCombinations(final String snomed, final String disease) throws Exception
    {
        assertThat(evaluate(List.of(observation("legacy", "2.16.840.1.113883.6.96", snomed, "DISEASE_DOCUMENTED",
                EVALUATION_DATE))).immunity()).singleElement().asString().startsWith("SUPPORTED_DISEASE_CONCEPT." + disease + "|");
    }

    private Result evaluate(final List<ObservationResult> observations) throws Exception
    {
        return evaluate(observations, null, null);
    }

    private Result evaluate(final List<ObservationResult> observations, final String cvx, final LocalDate administrationDate)
            throws Exception
    {
        final SupportingDataService supportingData = new SupportingDataService(cdsEngineProperties, iceProperties);
        final Schedule schedule = new Schedule("contextual-regression", supportingData.getBaseKnowledgeBaseId(),
                List.of(supportingData.getKmIdFromKnowledgeBaseUrl(
                        "https://terminology.cdsframework.org/PlanDefinition/ice-forecast|1.0.0")), supportingData);
        final EvaluatedPerson person = new EvaluatedPerson();
        person.setId("synthetic-patient");
        final Demographics demographics = new Demographics();
        demographics.setBirthTime(LocalDate.of(2010, 1, 1));
        demographics.setGender(code("2.16.840.1.113883.5.1", "M"));
        person.setDemographics(demographics);
        final FactLists factLists = new FactLists();
        factLists.put(ObservationResult.class, observations);
        final Map<Class<?>, List<?>> mapped = new HashMap<>();
        BuildOpenCDSConceptLists.buildConceptLists(concepts, factLists, mapped);
        try (final KieSession session = rules.newKieSession())
        {
            session.getEnvironment().set("org.jbpm.rule.task.waitstate", true);
            session.setGlobal("schedule", schedule);
            session.setGlobal("evalTime", EVALUATION_DATE);
            session.setGlobal("clientLanguage", "en");
            session.setGlobal("clientTimeZoneOffset", "+00:00");
            session.setGlobal("iceVersion", "test");
            session.setGlobal("namedObjects", new HashMap<String, Object>());
            session.setGlobal("assertions", new HashSet<String>());
            session.setGlobal("doseOverrideFeatureEnabled", false);
            session.setGlobal("outputEarliestOverdueDates", true);
            session.setGlobal("enableUnsupportedVaccinesGroup", false);
            session.setGlobal("outputNumberOfDosesRemaining", false);
            session.setGlobal("outputSeriesInformationForEvaluations", true);
            session.setGlobal("outputSeriesInformationForRecommendations", true);
            session.insert(person);
            if (cvx != null)
            {
                final SubstanceAdministrationEvent administration = new SubstanceAdministrationEvent();
                administration.setId("synthetic-administration");
                final IVLDate interval = new IVLDate();
                interval.setLow(administrationDate);
                interval.setHigh(administrationDate);
                administration.setAdministrationTimeInterval(interval);
                final Vaccine vaccine = schedule.getICESupportingDataConfiguration()
                        .getSupportedVaccines()
                        .getVaccineItem("SUPPORTED_VACCINES." + cvx)
                        .getVaccine();
                final ImmunizationConcept vaccineConcept = new ImmunizationConcept();
                vaccineConcept.setId("synthetic-vaccine-concept");
                vaccineConcept.setConceptTargetId(administration.getId());
                vaccineConcept.setOpenCdsConceptCode(vaccine.getCdsConceptName());
                session.insert(administration);
                session.insert(vaccineConcept);
            }
            final EvalTime evalTime = new EvalTime();
            evalTime.setEvalTimeValue(EVALUATION_DATE);
            session.insert(evalTime);
            observations.forEach(session::insert);
            mapped.values().forEach(values -> values.forEach(session::insert));
            session.startProcess("PrimaryProcess");
            assertThat(session.fireAllRules(10000)).isLessThan(10000);
            assertThat(session.getProcessInstances()).isEmpty();
            final List<String> immunity = session.getObjects(DiseaseImmunity.class::isInstance)
                    .stream()
                    .map(DiseaseImmunity.class::cast)
                    .map(value -> "%s|%s|%s|%s".formatted(value.getDisease(), value.getDateOfImmunity(),
                            value.getEvaluationReasonResult(), value.getRecommendationReasonResult()))
                    .sorted()
                    .toList();
            final List<String> forecasts = new ArrayList<>();
            session.getObjects(TargetSeries.class::isInstance)
                    .stream()
                    .map(TargetSeries.class::cast)
                    .filter(TargetSeries::isSelectedSeries)
                    .forEach(series -> forecasts.add(
                            "%s|%s|%s|%s|%s|%s".formatted(series.getSeriesName(), series.getRecommendationStatus(),
                                    series.getFinalEarliestDate(), series.getFinalRecommendationDate(),
                                    series.getFinalOverdueDate(), series.getFinalRecommendations()
                                            .stream()
                                            .map(Recommendation::getRecommendationReason)
                                            .sorted(Comparator.nullsFirst(Comparator.naturalOrder()))
                                            .toList())));
            final List<DoseResult> doses = session.getObjects(TargetSeries.class::isInstance)
                    .stream()
                    .map(TargetSeries.class::cast)
                    .filter(TargetSeries::isSelectedSeries)
                    .flatMap(series -> series.getTargetDoses()
                            .stream()
                            .map(dose -> new DoseResult(series.getSeriesName(), series.getVaccineGroup(),
                                    dose.getDoseNumberInSeries(), dose.getStatus(),
                                    dose.getValidReasons().stream().sorted().toList(),
                                    dose.getInvalidReasons().stream().sorted().toList(),
                                    dose.getAcceptedReasons().stream().sorted().toList(),
                                    dose.getNotEvaluatedReasons().stream().sorted().toList())))
                    .sorted(Comparator.comparing(DoseResult::toString))
                    .toList();
            return new Result(immunity, forecasts.stream().sorted().toList(), doses);
        }
    }
}
