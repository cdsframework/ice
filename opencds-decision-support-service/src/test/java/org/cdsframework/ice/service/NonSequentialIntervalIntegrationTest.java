package org.cdsframework.ice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import org.cdsframework.fhir.Extension;
import org.cdsframework.fhir.PlanDefinition;
import org.cdsframework.ice.config.CdsEngineProperties;
import org.cdsframework.ice.config.IceProperties;
import org.cdsframework.ice.supportingdata.BaseDataEvaluationReason;
import org.cdsframework.ice.supportingdata.ICESupportingDataConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.kie.api.KieBase;
import org.kie.api.KieServices;
import org.kie.api.event.rule.AfterMatchFiredEvent;
import org.kie.api.event.rule.DefaultAgendaEventListener;
import org.kie.api.runtime.KieSession;
import org.opencds.vmr.v1_0.internal.Demographics;
import org.opencds.vmr.v1_0.internal.EvalTime;
import org.opencds.vmr.v1_0.internal.EvaluatedPerson;
import org.opencds.vmr.v1_0.internal.SubstanceAdministrationEvent;
import org.opencds.vmr.v1_0.internal.concepts.ImmunizationConcept;
import org.opencds.vmr.v1_0.internal.datatypes.CD;
import org.opencds.vmr.v1_0.internal.datatypes.IVLDate;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import lombok.RequiredArgsConstructor;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = { IceProperties.class, CdsEngineProperties.class },
                      initializers = ConfigDataApplicationContextInitializer.class)
@TestPropertySource(properties = "spring.config.import=classpath:application.yml,"
        + "classpath:data/knowledgeCommon/org.cdsframework.ice/ice-supporting-data/iceSupportingData.yml,"
        + "classpath:data/knowledgeModule/org.nyc.cir.ice/ice-supporting-data/iceSupportingData.yml")
@EnableConfigurationProperties({ IceProperties.class, CdsEngineProperties.class })
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class NonSequentialIntervalIntegrationTest
{
    private record Administration(String cvx,
                                  LocalDate date)
    {
    }

    private record Result(List<TargetSeries> selectedSeries,
                          List<String> firedRules)
    {
        TargetDose dose(final String group, final String id)
        {
            return selectedSeries.stream()
                    .filter(series -> group.equals(series.getVaccineGroup()))
                    .flatMap(series -> series.getTargetDoses().stream())
                    .filter(dose -> id.equals(dose.getDoseId()))
                    .findFirst()
                    .orElseThrow();
        }
    }

    private static final String HEP_B_SERIES_CODE = "HEP_B_ADULT_3_DOSE_SERIES";
    private static final String KNOWLEDGE_BASE_URL = "https://terminology.cdsframework.org/PlanDefinition/ice-forecast";

    private static PlanDefinition.RelatedAction intervalConstraint(final int fromDoseNumber, final int toDoseNumber,
            final String intervalType, final String value)
    {
        return PlanDefinition.RelatedAction.builder()
                .actionId("dose-%d".formatted(fromDoseNumber))
                .targetId("dose-%d".formatted(toDoseNumber))
                .extension(Extension.builder()
                        .url("https://terminology.cdsframework.org/ice/StructureDefinition/ice-dose-interval-constraint")
                        .extension(Extension.builder().url(intervalType).valueString(value).build())
                        .build())
                .build();
    }

    private static void assertHepBSeries(final Result result, final String expectedSeriesName)
    {
        assertThat(result.selectedSeries()).filteredOn(series -> "VACCINE_GROUP_CONCEPT.HEP_B".equals(series.getVaccineGroup()))
                .singleElement()
                .extracting(TargetSeries::getSeriesName)
                .isEqualTo(expectedSeriesName);
    }

    private static void assertDoseStatus(final TargetDose dose, final int expectedDoseNumber, final DoseStatus expectedStatus)
    {
        assertThat(dose.getDoseNumberInSeries()).isEqualTo(expectedDoseNumber);
        assertThat(dose.getStatus()).isEqualTo(expectedStatus);
        if (expectedStatus == DoseStatus.INVALID)
            assertThat(dose.getInvalidReasons()).contains(
                    BaseDataEvaluationReason._BELOW_MINIMUM_INTERVAL_EVALUATION_REASON.getCdsListItemName());
    }

    private final IceProperties iceProperties;
    private final CdsEngineProperties cdsEngineProperties;
    private KieBase rules;

    @BeforeAll
    void loadCompleteRuleModel()
    {
        rules = KieServices.get().getKieClasspathContainer().newKieBase(null);
        assertThat(rules.getProcess("PrimaryProcess")).isNotNull();
    }

    @Test
    void firstDoseInNewSeasonChecksLastDoseNumberTwoFromPreviousSeason()
    {
        final Result result = evaluate(LocalDate.of(2013, 1, 1), LocalDate.of(2015, 7, 4),
                List.of(new Administration("141", LocalDate.of(2015, 6, 1)), new Administration("141", LocalDate.of(2015, 6, 28)),
                        new Administration("141", LocalDate.of(2015, 7, 3))));

        final TargetDose currentDose = result.dose("VACCINE_GROUP_CONCEPT.INFLUENZA", "dose-2");
        assertThat(result.dose("VACCINE_GROUP_CONCEPT.INFLUENZA", "dose-1").getDoseNumberInSeries()).isEqualTo(2);
        assertThat(currentDose.getDoseNumberInSeries()).isEqualTo(1);
        assertThat(currentDose.getStatus()).isEqualTo(DoseStatus.INVALID);
        assertThat(currentDose.getInvalidReasons()).contains(
                BaseDataEvaluationReason._BELOW_MINIMUM_INTERVAL_EVALUATION_REASON.getCdsListItemName());
        assertThat(result.firedRules()).contains(
                "Influenza: 24 day absolute minimum interval between target dose 1 in current seasonal series and most recent shot from a prior season");
    }

    // Characterizes the existing rules: at 24 days or more the influenza-specific rule does not apply, so the common
    // prior-season interval rule evaluates the dose.
    @Test
    void firstDoseInNewSeasonReachesCommonPriorSeasonIntervalRuleAtTwentySixDays()
    {
        final Result result = evaluate(LocalDate.of(2013, 1, 1), LocalDate.of(2015, 7, 4),
                List.of(new Administration("141", LocalDate.of(2015, 5, 10)), new Administration("141", LocalDate.of(2015, 6, 7)),
                        new Administration("141", LocalDate.of(2015, 7, 3))));

        final TargetDose currentDose = result.dose("VACCINE_GROUP_CONCEPT.INFLUENZA", "dose-2");
        assertThat(result.dose("VACCINE_GROUP_CONCEPT.INFLUENZA", "dose-1").getDoseNumberInSeries()).isEqualTo(2);
        assertThat(currentDose.getDoseNumberInSeries()).isEqualTo(1);
        assertThat(currentDose.getStatus()).isEqualTo(DoseStatus.VALID);
        assertThat(result.firedRules()).contains(
                        "HistoryEvaluation: Evaluate minimum interval between first shot in seasonal series and most recent shot from a prior season")
                .doesNotContain(
                        "Influenza: 24 day absolute minimum interval between target dose 1 in current seasonal series and most recent shot from a prior season");
    }

    @Test
    void heplisavExceptionSuppressesNonSequentialHepBConstraint()
    {
        final LocalDate first = LocalDate.of(2025, 1, 1);
        final Result result = evaluate(LocalDate.of(1990, 1, 1), first.plusDays(57),
                List.of(new Administration("43", first), new Administration("189", first.plusDays(28)),
                        new Administration("189", first.plusDays(56))));

        assertThat(result.dose("VACCINE_GROUP_CONCEPT.HEP_B", "dose-2").getStatus()).isEqualTo(DoseStatus.VALID);
        assertThat(result.firedRules()).contains(
                "Hep B: Suppress check of the absolute minimum interval between doses when evaluating a CVX 189 if HEPLISAV-B Exception applies");
        assertThat(result.selectedSeries()).filteredOn(series -> "VACCINE_GROUP_CONCEPT.HEP_B".equals(series.getVaccineGroup()))
                .singleElement()
                .satisfies(series ->
                {
                    assertThat(series.isSeriesComplete()).isTrue();
                    assertThat(series.getRecommendationStatus()).isEqualTo(RecommendationStatus.NOT_RECOMMENDED);
                    assertThat(series.getFinalRecommendationDate()).isNull();
                });
    }

    @ParameterizedTest
    @CsvSource({ "107, INVALID", "108, VALID" })
    void hepBAdultThirdDoseChecksNonSequentialIntervalBoundary(final int daysFromFirstDose, final DoseStatus expectedStatus)
    {
        final LocalDate first = LocalDate.of(2025, 1, 1);
        final Result result = evaluate(LocalDate.of(1990, 1, 1), first.plusDays(200),
                List.of(new Administration("43", first), new Administration("43", first.plusDays(28)),
                        new Administration("43", first.plusDays(daysFromFirstDose))));

        assertHepBSeries(result, "SUPPORTED_SERIES.HEP_B_ADULT_3_DOSE_SERIES");
        assertDoseStatus(result.dose("VACCINE_GROUP_CONCEPT.HEP_B", "dose-2"), 3, expectedStatus);
        assertThat(result.firedRules()).contains("HistoryEvaluation.evaluateVaccineGroupNonSequentialMinimumInterval");
    }

    @ParameterizedTest
    @CsvSource({ "100, INVALID", "110, VALID" })
    void hepBAdultReplacementThirdDoseChecksIntervalFromFirstDose(final int daysFromFirstDose, final DoseStatus expectedStatus)
    {
        final LocalDate first = LocalDate.of(2025, 1, 1);
        final Result result = evaluate(LocalDate.of(1990, 1, 1), first.plusDays(200),
                List.of(new Administration("43", first), new Administration("43", first.plusDays(28)),
                        new Administration("43", first.plusDays(90)), new Administration("43", first.plusDays(daysFromFirstDose))));

        assertHepBSeries(result, "SUPPORTED_SERIES.HEP_B_ADULT_3_DOSE_SERIES");
        assertDoseStatus(result.dose("VACCINE_GROUP_CONCEPT.HEP_B", "dose-2"), 3, DoseStatus.INVALID);
        assertDoseStatus(result.dose("VACCINE_GROUP_CONCEPT.HEP_B", "dose-3"), 3, expectedStatus);
        assertThat(result.firedRules()).contains("Hep B: Enough is Enough Rule");
    }

    @ParameterizedTest
    @CsvSource({ "107, INVALID", "108, VALID" })
    void hepBChildFourthDoseChecksNonSequentialIntervalBoundaryAfterSeriesSwitch(final int daysFromFirstDose,
            final DoseStatus expectedStatus)
    {
        final LocalDate first = LocalDate.of(2020, 6, 1);
        final Result result = evaluate(LocalDate.of(2015, 1, 1), first.plusDays(200),
                List.of(new Administration("08", first), new Administration("08", first.plusDays(28)),
                        new Administration("08", first.plusDays(60)), new Administration("08", first.plusDays(daysFromFirstDose))));

        assertHepBSeries(result, "SUPPORTED_SERIES.HEP_B_4_DOSE_CHILD_ADOLESCENT_SERIES");
        assertDoseStatus(result.dose("VACCINE_GROUP_CONCEPT.HEP_B", "dose-2"), 3, DoseStatus.VALID);
        assertDoseStatus(result.dose("VACCINE_GROUP_CONCEPT.HEP_B", "dose-3"), 4, expectedStatus);
    }

    @Test
    void hepBAbsoluteMinimumIntervalOverrideRelaxesNonSequentialConstraint()
    {
        final IceProperties properties = new IceProperties();
        BeanUtils.copyProperties(iceProperties, properties);
        properties.setSeriesOverrides(Map.of(HEP_B_SERIES_CODE, new IceProperties.SeriesOverride(null,
                Map.of(1, Map.of(3, new IceProperties.SeriesDoseIntervalOverride("80d", null, null, null))), null, null, null)));
        final LocalDate first = LocalDate.of(2025, 1, 1);
        final Result result = evaluate(LocalDate.of(1990, 1, 1), first.plusDays(200),
                List.of(new Administration("43", first), new Administration("43", first.plusDays(28)),
                        new Administration("43", first.plusDays(95))), properties);

        assertHepBSeries(result, "SUPPORTED_SERIES.HEP_B_ADULT_3_DOSE_SERIES");
        assertDoseStatus(result.dose("VACCINE_GROUP_CONCEPT.HEP_B", "dose-2"), 3, DoseStatus.VALID);
    }

    @ParameterizedTest
    @ValueSource(ints = { -1, 0 })
    void twinrixThirdDoseChecksNonSequentialIntervalBoundary(final int daysFromMinimum)
    {
        final LocalDate first = LocalDate.of(2025, 1, 31);
        final LocalDate third = first.plusMonths(6).minusDays(4).plusDays(daysFromMinimum);
        final Result result = evaluate(LocalDate.of(1990, 1, 1), third.plusDays(1),
                List.of(new Administration("104", first), new Administration("104", first.plusMonths(1)),
                        new Administration("104", third)));

        final TargetDose dose = result.dose("VACCINE_GROUP_CONCEPT.HEP_A", "dose-2");
        assertThat(dose.getDoseNumberInSeries()).isEqualTo(3);
        assertThat(dose.getStatus()).isEqualTo(daysFromMinimum < 0 ? DoseStatus.INVALID : DoseStatus.VALID);
        if (daysFromMinimum < 0)
            assertThat(dose.getInvalidReasons()).contains(
                    BaseDataEvaluationReason._BELOW_MINIMUM_INTERVAL_EVALUATION_REASON.getCdsListItemName());
        else
            assertThat(dose.getInvalidReasons()).doesNotContain(
                    BaseDataEvaluationReason._BELOW_MINIMUM_INTERVAL_EVALUATION_REASON.getCdsListItemName());
        assertThat(result.firedRules()).contains("HistoryEvaluation.evaluateVaccineGroupNonSequentialMinimumInterval");
    }

    @Test
    void convertedMenBSeriesForecastUsesIntervalFromFirstDose()
    {
        final LocalDate first = LocalDate.of(2025, 1, 1);
        final Result result = evaluate(LocalDate.of(2008, 1, 1), first.plusMonths(1).plusDays(1),
                List.of(new Administration("162", first), new Administration("162", first.plusMonths(1))));

        assertThat(result.selectedSeries()).filteredOn(
                        series -> "VACCINE_GROUP_CONCEPT.MENINGOCOCCAL_B".equals(series.getVaccineGroup()))
                .singleElement()
                .satisfies(series ->
                {
                    assertThat(series.getSeriesName()).isEqualTo("SUPPORTED_SERIES.MEN_BF_HBP_3_DOSE_SERIES");
                    assertThat(series.getFinalEarliestDate()).isEqualTo(first.plusMonths(6));
                    assertThat(series.getFinalRecommendationDate()).isEqualTo(first.plusMonths(6));
                });
    }

    // Characterize main's age-specific rules: setOverdueDate stores the last recommended day before the overdue interval.
    @ParameterizedTest
    @CsvSource({ "2010-01-02, 2026-02-28", "2010-01-01, 2025-08-28", "2008-01-01, 2025-08-28" })
    void hpvThirdDosePreservesOverdueDateBasedOnAgeAtFirstDose(final LocalDate birth, final LocalDate expectedOverdueDate)
    {
        final LocalDate first = LocalDate.of(2025, 1, 1);
        final Result result = evaluate(birth, first.plusMonths(1).plusDays(1),
                List.of(new Administration("165", first), new Administration("165", first.plusMonths(1))));

        assertThat(result.selectedSeries()).filteredOn(series -> "VACCINE_GROUP_CONCEPT.HPV".equals(series.getVaccineGroup()))
                .singleElement()
                .satisfies(series ->
                {
                    assertThat(series.getSeriesName()).isEqualTo("SUPPORTED_SERIES.HPV_3_DOSE_SERIES");
                    assertThat(series.getFinalEarliestDate()).isEqualTo(first.plusMonths(5));
                    assertThat(series.getFinalRecommendationDate()).isEqualTo(first.plusMonths(6));
                    assertThat(series.getFinalOverdueDate()).isEqualTo(expectedOverdueDate);
                });
    }

    @ParameterizedTest
    @ValueSource(
            strings = { "absoluteMinimumInterval", "minimumInterval", "earliestRecommendedInterval", "latestRecommendedInterval" })
    void supportingDataRejectsConflictingDuplicateConstraints(final String intervalType)
    {
        final List<PlanDefinition.RelatedAction> intervals =
                List.of(intervalConstraint(1, 2, intervalType, "400d"), intervalConstraint(1, 2, intervalType, "500d"));

        assertThatThrownBy(() -> loadSupportingData("dose-2", intervals, null)).isInstanceOf(
                InconsistentConfigurationException.class).hasMessageContaining("Conflicting %s".formatted(intervalType));
    }

    @ParameterizedTest
    @CsvSource({ "2, 2, ascending order", "3, 1, ascending order", "1, 5, outside Series" })
    void supportingDataRejectsInvalidDosePairs(final int fromDoseNumber, final int toDoseNumber, final String message)
    {
        final PlanDefinition.RelatedAction interval = intervalConstraint(fromDoseNumber, toDoseNumber, "minimumInterval", "28d");

        assertThatThrownBy(() -> loadSupportingData("dose-3", List.of(interval), null)).isInstanceOf(
                InconsistentConfigurationException.class).hasMessageContaining(message);
    }

    @ParameterizedTest
    @ValueSource(strings = { "typo", "dsoe-1" })
    void supportingDataRejectsUnresolvedIntervalActionId(final String actionId)
    {
        final PlanDefinition.RelatedAction original = intervalConstraint(1, 3, "absoluteMinimumInterval", "80d");
        final PlanDefinition.RelatedAction interval =
                new PlanDefinition.RelatedAction(actionId, original.targetId(), original.relationship(), original.extension());

        assertThatThrownBy(() -> loadSupportingData("dose-3", List.of(interval), null)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown action-id '%s'".formatted(actionId))
                .hasMessageContaining("action 'dose-3'");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void supportingDataDefaultsMissingIntervalActionIdToPreviousDose(final String actionId)
    {
        final PlanDefinition.RelatedAction original = intervalConstraint(2, 3, "latestRecommendedInterval", "100d");
        final PlanDefinition.RelatedAction interval =
                new PlanDefinition.RelatedAction(actionId, original.targetId(), original.relationship(), original.extension());
        final ICESupportingDataConfiguration configuration = loadSupportingData("dose-3", List.of(interval), null);
        final DoseRule secondDose = configuration.getSupportedSeries()
                .getCopyOfAllSeriesRules()
                .stream()
                .filter(series -> "SUPPORTED_SERIES.%s".formatted(HEP_B_SERIES_CODE).equals(series.getSeriesName()))
                .findFirst()
                .orElseThrow()
                .getSeriesDoseRuleByDoseNumber(2);

        assertThat(secondDose.getLatestRecommendedInterval(2, 3).getTimePeriodStringRepresentation()).isEqualTo("100d");
    }

    @Test
    void supportingDataRejectsIntervalOverrideForMissingPair()
    {
        final Map<String, IceProperties.SeriesOverride> overrides = Map.of(HEP_B_SERIES_CODE, new IceProperties.SeriesOverride(null,
                Map.of(1, Map.of(4, new IceProperties.SeriesDoseIntervalOverride(null, "4m", null, null))), null, null, null));

        assertThatThrownBy(() -> loadSupportingData("dose-3", List.of(), overrides)).isInstanceOf(
                InconsistentConfigurationException.class).hasMessageContaining("does not reference an existing dose interval");
    }

    @Test
    void supportingDataOverridesOnlyMatchingDosePair()
    {
        final Map<String, IceProperties.SeriesOverride> overrides = Map.of(HEP_B_SERIES_CODE, new IceProperties.SeriesOverride(null,
                Map.of(1, Map.of(3, new IceProperties.SeriesDoseIntervalOverride(null, "4m", null, "13m+4w"))), null, null, null));
        final ICESupportingDataConfiguration configuration = loadSupportingData("dose-3", List.of(), overrides);
        final DoseRule firstDose = configuration.getSupportedSeries()
                .getCopyOfAllSeriesRules()
                .stream()
                .filter(series -> "SUPPORTED_SERIES.%s".formatted(HEP_B_SERIES_CODE).equals(series.getSeriesName()))
                .findFirst()
                .orElseThrow()
                .getSeriesDoseRuleByDoseNumber(1);

        assertThat(firstDose.getAbsoluteMinimumInterval(1, 2).getTimePeriodStringRepresentation()).isEqualTo("24d");
        assertThat(firstDose.getMinimumInterval(1, 2).getTimePeriodStringRepresentation()).isEqualTo("28d");
        assertThat(firstDose.getEarliestRecommendedInterval(1, 2).getTimePeriodStringRepresentation()).isEqualTo("28d");
        assertThat(firstDose.getLatestRecommendedInterval(1, 2)).isNull();
        assertThat(firstDose.getAbsoluteMinimumInterval(1, 3).getTimePeriodStringRepresentation()).isEqualTo("16w-4d");
        assertThat(firstDose.getMinimumInterval(1, 3).getTimePeriodStringRepresentation()).isEqualTo("4m");
        assertThat(firstDose.getEarliestRecommendedInterval(1, 3).getTimePeriodStringRepresentation()).isEqualTo("6m");
        assertThat(firstDose.getLatestRecommendedInterval(1, 3).getTimePeriodStringRepresentation()).isEqualTo("13m+4w");
    }

    private ICESupportingDataConfiguration loadSupportingData(final String actionId,
            final List<PlanDefinition.RelatedAction> additionalIntervals, final Map<String, IceProperties.SeriesOverride> overrides)
    {
        final IceProperties properties = new IceProperties();
        BeanUtils.copyProperties(iceProperties, properties);
        properties.setSeriesOverrides(overrides);

        final SupportingDataService original = new SupportingDataService(cdsEngineProperties, properties);
        final String moduleId = original.getKmIdFromKnowledgeBaseUrl(KNOWLEDGE_BASE_URL);
        final CdsEngineProperties.KnowledgeBaseDefinition module = original.getSupportingKnowledgeBaseByKmId(moduleId);
        final PlanDefinition definition = module.planDefinitions().get(HEP_B_SERIES_CODE);
        assertThat(definition).isNotNull();
        final List<PlanDefinition.Action> actions = definition.action().stream().map(action ->
        {
            if (!actionId.equals(action.id()))
                return action;

            final List<PlanDefinition.RelatedAction> related = new ArrayList<>(action.relatedAction());
            related.addAll(additionalIntervals);
            return new PlanDefinition.Action(action.id(), action.title(), related, action.extension());
        }).toList();
        final PlanDefinition modified =
                new PlanDefinition(definition.id(), definition.resourceType(), definition.meta(), definition.url(),
                        definition.identifier(), definition.version(), definition.name(), definition.title(), definition.type(),
                        definition.status(), definition.library(), actions, definition.extension());
        final Map<String, PlanDefinition> definitions = new HashMap<>(module.planDefinitions());
        definitions.put(HEP_B_SERIES_CODE, modified);
        final CdsEngineProperties engineProperties = new CdsEngineProperties();
        engineProperties.setKnowledgeBaseDefinitionMap(Map.of(KNOWLEDGE_BASE_URL,
                new CdsEngineProperties.KnowledgeBaseDefinition(module.knowledgeBasePlanDefinition(), definitions, Map.of(),
                        module.codeSystems(), module.outboundCodeSystemMap()), iceProperties.getIceBaseKnowledgeBase(),
                original.getSupportingKnowledgeBaseByKmId(original.getBaseKnowledgeBaseId())));
        final SupportingDataService supportingData = new SupportingDataService(engineProperties, properties);

        return new ICESupportingDataConfiguration(original.getBaseKnowledgeBaseId(), List.of(moduleId), supportingData);
    }

    private Result evaluate(final LocalDate birth, final LocalDate evaluationDate, final List<Administration> administrations)
    {
        return evaluate(birth, evaluationDate, administrations, iceProperties);
    }

    private Result evaluate(final LocalDate birth, final LocalDate evaluationDate, final List<Administration> administrations,
            final IceProperties properties)
    {
        final SupportingDataService supportingData = new SupportingDataService(cdsEngineProperties, properties);
        final Schedule schedule = new Schedule("interval-regression", supportingData.getBaseKnowledgeBaseId(),
                List.of(supportingData.getKmIdFromKnowledgeBaseUrl(KNOWLEDGE_BASE_URL)), supportingData);
        try (final KieSession session = rules.newKieSession())
        {
            final List<String> firedRules = new ArrayList<>();
            session.addEventListener(new DefaultAgendaEventListener()
            {
                @Override
                public void afterMatchFired(final AfterMatchFiredEvent event)
                {
                    firedRules.add(event.getMatch().getRule().getName());
                }
            });
            session.getEnvironment().set("org.jbpm.rule.task.waitstate", true);
            session.setGlobal("schedule", schedule);
            session.setGlobal("evalTime", evaluationDate);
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
            final EvaluatedPerson person = new EvaluatedPerson();
            person.setId("interval-test-patient");
            final Demographics demographics = new Demographics();
            demographics.setBirthTime(birth);
            final CD gender = new CD();
            gender.setCode("M");
            demographics.setGender(gender);
            person.setDemographics(demographics);
            session.insert(person);
            final EvalTime evalTime = new EvalTime();
            evalTime.setEvalTimeValue(evaluationDate);
            session.insert(evalTime);
            for (int index = 0; index < administrations.size(); index++)
            {
                final Administration administration = administrations.get(index);
                final SubstanceAdministrationEvent event = new SubstanceAdministrationEvent();
                event.setId("dose-" + index);
                final IVLDate date = new IVLDate();
                date.setLow(administration.date());
                date.setHigh(administration.date());
                event.setAdministrationTimeInterval(date);
                final Vaccine vaccine = schedule.getICESupportingDataConfiguration()
                        .getSupportedVaccines()
                        .getVaccineItem("SUPPORTED_VACCINES." + administration.cvx())
                        .getVaccine();
                final ImmunizationConcept concept = new ImmunizationConcept();
                concept.setId("concept-" + index);
                concept.setConceptTargetId(event.getId());
                concept.setOpenCdsConceptCode(vaccine.getCdsConceptName());
                session.insert(event);
                session.insert(concept);
            }
            session.startProcess("PrimaryProcess");
            assertThat(session.fireAllRules(10000)).isLessThan(10000);
            assertThat(session.getProcessInstances()).isEmpty();
            assertThat(HistoryEvaluationValidationState.hasValidationStatus(session.getObjects(),
                    HistoryEvaluationValidationState.ValidationStatus.PASSED)).isTrue();
            return new Result(session.getObjects(TargetSeries.class::isInstance)
                    .stream()
                    .map(TargetSeries.class::cast)
                    .filter(TargetSeries::isSelectedSeries)
                    .toList(), firedRules);
        }
    }
}
