package org.cdsframework.ice.supportingdata;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.xml.parsers.DocumentBuilderFactory;

import org.cdsframework.fhir.CodeSystem;
import org.cdsframework.fhir.CodeSystemConcept;
import org.cdsframework.fhir.CodeSystemConceptProperty;
import org.cdsframework.fhir.CodeableConcept;
import org.cdsframework.fhir.Coding;
import org.cdsframework.fhir.Extension;
import org.cdsframework.fhir.PlanDefinition;
import org.cdsframework.ice.config.CdsEngineProperties;
import org.cdsframework.ice.config.IceProperties;
import org.cdsframework.ice.service.InconsistentConfigurationException;
import org.cdsframework.ice.service.PlanDefinitionSeriesDataConsumer;
import org.cdsframework.ice.service.RecommendationStatus;
import org.cdsframework.ice.service.Schedule;
import org.cdsframework.ice.service.SupportingDataService;
import org.cdsframework.ice.service.TargetSeries;
import org.cdsframework.ice.service.Vaccine;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.kie.api.KieBase;
import org.kie.api.KieServices;
import org.kie.api.event.rule.DefaultRuleRuntimeEventListener;
import org.kie.api.event.rule.ObjectInsertedEvent;
import org.kie.api.runtime.KieSession;
import org.opencds.vmr.v1_0.internal.Demographics;
import org.opencds.vmr.v1_0.internal.EvalTime;
import org.opencds.vmr.v1_0.internal.EvaluatedPerson;
import org.opencds.vmr.v1_0.internal.datatypes.CD;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = { IceProperties.class, CdsEngineProperties.class },
                      initializers = ConfigDataApplicationContextInitializer.class)
@TestPropertySource(properties = {
        "spring.config.import=classpath:application.yml,classpath:data/knowledgeCommon/org.cdsframework.ice/ice-supporting-data/iceSupportingData.yml,classpath:data/knowledgeModule/org.nyc.cir.ice/ice-supporting-data/iceSupportingData.yml",
        "ice.schedule-flags[0]=HEP_B_EXTRA_DOSE_ACCEPTED_INSTEAD_OF_VALID",
        "ice.schedule-flags[1]=POLIO_EXTRA_DOSE_ACCEPTED_INSTEAD_OF_VALID" })
@EnableConfigurationProperties({ IceProperties.class, CdsEngineProperties.class })
public class FullSupportingDataLoadTest
{
    private static final String SUPPORTED_SERIES_CODE_SYSTEM_NAME = "SUPPORTED_SERIES";
    private static final String SUPPORTED_SCHEDULE_FLAGS_CODE_SYSTEM_NAME = "SUPPORTED_SCHEDULE_FLAGS";
    private static final String IMMUNIZATION_SUBPOTENT_REASON_CODE_SYSTEM = "IMMUNIZATION_SUBPOTENT_REASON";
    private static final String COVID_SEASON = "COVID_19_AUG_2026_SEASON";
    private static final LocalDate COVID_SEASON_START = LocalDate.of(2026, 8, 28);
    private static final LocalDate COVID_RECOMMENDATION_START = LocalDate.of(2026, 9, 2);
    private static final String ICE_FORECAST_KNOWLEDGE_BASE = "https://terminology.cdsframework.org/PlanDefinition/ice-forecast";
    private static final String CVX_OID = "2.16.840.1.113883.12.292";
    private static final String CONCEPT_DETERMINATION_METHODS_RESOURCE = "config/conceptDeterminationMethods/cdm.xml";
    private static KieBase kieBase;

    @BeforeAll
    static void loadRules()
    {
        kieBase = KieServices.get().getKieClasspathContainer().newKieBase(null);
        assertFalse(kieBase.getKiePackages()
                .stream()
                .flatMap(knowledgePackage -> knowledgePackage.getRules().stream())
                .anyMatch(rule -> rule.getName().contains("enforce the earliest-date floor") || rule.getName()
                        .contains("enforce the recommendation-date floor")));
    }

    private static String normalizeSeasonCode(final String code)
    {
        if (code == null)
            return "";

        final String trimmed = code.trim();
        final String prefix = "SUPPORTED_SEASON.";
        return trimmed.startsWith(prefix) ? trimmed.substring(prefix.length()) : trimmed;
    }

    private static String normalizeSeriesCode(final String code)
    {
        if (code == null)
            return "";

        final String trimmed = code.trim();
        final String prefix = "SUPPORTED_SERIES.";
        return trimmed.startsWith(prefix) ? trimmed.substring(prefix.length()) : trimmed;
    }

    private static Path findFhirSeasons() throws IOException
    {
        final Path moduleDirectory = Path.of("").toAbsolutePath();
        for (Path directory = moduleDirectory; directory != null; directory = directory.getParent())
        {
            final Path seasons = directory.resolve("fhir/ice/seasons.json");
            if (Files.isRegularFile(seasons))
                return seasons;
        }
        throw new IOException("Cannot locate maintained fhir/ice/seasons.json above %s".formatted(moduleDirectory));
    }

    private static boolean isCvx(final Coding coding)
    {
        return coding.system() != null && (coding.system().endsWith(CVX_OID) || "http://hl7.org/fhir/sid/cvx".equals(
                coding.system()));
    }

    private static Stream<CodeableConcept> streamCvxConcepts(final PlanDefinition planDefinition)
    {
        return Stream.concat(Optional.ofNullable(planDefinition.extension()).orElse(List.of()).stream(),
                        Optional.ofNullable(planDefinition.action())
                                .orElse(List.of())
                                .stream()
                                .flatMap(action -> Optional.ofNullable(action.extension()).orElse(List.of()).stream()))
                .flatMap(FullSupportingDataLoadTest::streamConcepts)
                .filter(concept -> Optional.ofNullable(concept.coding())
                        .orElse(List.of())
                        .stream()
                        .anyMatch(FullSupportingDataLoadTest::isCvx));
    }

    private static Stream<CodeableConcept> streamConcepts(final Extension extension)
    {
        return Stream.concat(Stream.ofNullable(extension.valueCodeableConcept()), Optional.ofNullable(extension.extension())
                .orElse(List.of())
                .stream()
                .flatMap(FullSupportingDataLoadTest::streamConcepts));
    }

    @Autowired
    private IceProperties iceProperties;
    @Autowired
    private CdsEngineProperties cdsEngineProperties;

    @ParameterizedTest
    @CsvSource({ "false,2026-08-28,2000-01-01", "false,2026-09-01,2000-01-01", "false,2026-09-02,2000-01-01",
            "false,2026-09-03,2000-01-01", "true,2026-08-28,2000-01-01", "true,2026-09-01,2000-01-01", "true,2026-09-02,2000-01-01",
            "true,2026-09-03,2000-01-01", "false,2026-08-28,1960-01-01", "false,2026-09-01,1960-01-01",
            "false,2026-09-02,1960-01-01", "false,2026-09-03,1960-01-01", "true,2026-08-28,1960-01-01",
            "true,2026-09-01,1960-01-01", "true,2026-09-02,1960-01-01", "true,2026-09-03,1960-01-01", "false,2026-08-28,2025-09-01",
            "false,2026-09-01,2025-09-01", "false,2026-09-02,2025-09-01", "false,2026-09-03,2025-09-01",
            "true,2026-08-28,2025-09-01", "true,2026-09-01,2025-09-01", "true,2026-09-02,2025-09-01",
            "true,2026-09-03,2025-09-01" })
    void covidSeasonTableBoundaryAppliesThroughCompleteRuleFlow(final boolean fhirTerminology, final LocalDate assessmentDate,
            final LocalDate birthDate) throws IOException
    {
        final SupportingDataService supportingDataService =
                new SupportingDataService(fhirTerminology ? withFhirSeasons() : cdsEngineProperties, iceProperties);
        final String nycKnowledgeModuleId = supportingDataService.getKmIdFromKnowledgeBaseUrl(
                "https://terminology.cdsframework.org/PlanDefinition/ice-forecast|1.0.0");
        final Schedule schedule =
                new Schedule("COVID-boundary-test", supportingDataService.getBaseKnowledgeBaseId(), List.of(nycKnowledgeModuleId),
                        supportingDataService);
        final List<org.cdsframework.ice.service.Season> seasons = schedule.getAllSeries()
                .stream()
                .map(org.cdsframework.ice.service.SeriesRules::getSeasons)
                .filter(Objects::nonNull)
                .flatMap(java.util.Collection::stream)
                .filter(season -> normalizeSeasonCode(season.getSeasonName()).equals(COVID_SEASON))
                .toList();
        assertFalse(seasons.isEmpty());
        seasons.forEach(season ->
        {
            assertEquals(COVID_SEASON_START, season.getFullySpecifiedSeasonStartDate());
            assertEquals(COVID_RECOMMENDATION_START, season.getFullySpecifiedSeasonRecommendationStartDate());
            assertTrue(season.dateIsApplicableToSeason(LocalDate.of(2026, 8, 31)));
        });

        final Demographics demographics = new Demographics();
        demographics.setBirthTime(birthDate);
        final CD gender = new CD();
        gender.setCode("F");
        demographics.setGender(gender);
        final EvaluatedPerson person = new EvaluatedPerson();
        person.setId("COVID-boundary-test-patient");
        person.setFocalPerson(true);
        person.setDemographics(demographics);
        final EvalTime evalTime = new EvalTime();
        evalTime.setEvalTimeValue(assessmentDate);
        try (final KieSession session = kieBase.newKieSession())
        {
            final List<TargetSeries> targetSeriesFacts = new ArrayList<>();
            session.addEventListener(new DefaultRuleRuntimeEventListener()
            {
                @Override
                public void objectInserted(final ObjectInsertedEvent event)
                {
                    if (event.getObject() instanceof final TargetSeries series)
                        targetSeriesFacts.add(series);
                }
            });
            session.setGlobal("evalTime", assessmentDate);
            session.setGlobal("schedule", schedule);
            session.setGlobal("assertions", new HashSet<>());
            session.setGlobal("namedObjects", new HashMap<>());
            session.setGlobal("iceVersion", "test");
            session.setGlobal("vaccineGroupExclusions", List.of());
            for (final String flag : List.of("outputEarliestOverdueDates", "outputNumberOfDosesRemaining",
                    "outputSeriesInformationForEvaluations", "outputSeriesInformationForRecommendations",
                    "outputScheduleAuthorities", "doseOverrideFeatureEnabled", "outputSupplementalText",
                    "outputVaccineGroupRulesArtifact", "enableUnsupportedVaccinesGroup", "disableCovid19DoseNumberReset"))
                session.setGlobal(flag, false);
            session.insert(person);
            session.insert(evalTime);
            session.startProcess("PrimaryProcess");

            final List<TargetSeries> forecasts = targetSeriesFacts.stream()
                    .filter(TargetSeries::isSelectedSeries)
                    .filter(series -> series.getTargetSeason() != null && normalizeSeasonCode(
                            series.getTargetSeason().getSeasonName()).equals(COVID_SEASON))
                    .toList();
            assertFalse(forecasts.isEmpty());
            forecasts.forEach(series ->
            {
                // ICE3-2227: the recommendation start holds back only the recommended date
                assertEquals(COVID_SEASON_START, series.getFinalEarliestDate());
                assertEquals(COVID_RECOMMENDATION_START, series.getFinalRecommendationDate());
                assertEquals(assessmentDate.isBefore(COVID_RECOMMENDATION_START)
                             ? RecommendationStatus.RECOMMENDED_IN_FUTURE
                             : RecommendationStatus.RECOMMENDED, series.getRecommendationStatus());
            });
        }
    }

    private CdsEngineProperties withFhirSeasons() throws IOException
    {
        final CodeSystem seasons;
        try (final InputStream input = Files.newInputStream(findFhirSeasons()))
        {
            seasons = JsonMapper.builder()
                    .findAndAddModules()
                    .enable(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS)
                    .build()
                    .readValue(input, CodeSystem.class);
        }
        final CdsEngineProperties properties = new CdsEngineProperties();
        final Map<String, CdsEngineProperties.KnowledgeBaseDefinition> definitions =
                new HashMap<>(cdsEngineProperties.getKnowledgeBaseDefinitionMap());
        final String knowledgeBase = "https://terminology.cdsframework.org/PlanDefinition/ice-forecast";
        final CdsEngineProperties.KnowledgeBaseDefinition original = definitions.get(knowledgeBase);
        final Map<String, CodeSystem> codeSystems = new HashMap<>(original.codeSystems());
        final CodeSystem runtimeSeasons = codeSystems.get("SUPPORTED_SEASON");
        // Keep the runtime's local name/OID while testing the maintained FHIR terminology properties and concepts.
        codeSystems.put("SUPPORTED_SEASON",
                new CodeSystem(runtimeSeasons.name(), runtimeSeasons.identifier(), seasons.description(), seasons.url(),
                        seasons.title(), seasons.version(), seasons.status(), seasons.content(), seasons.property(),
                        seasons.concept()));
        definitions.put(knowledgeBase,
                new CdsEngineProperties.KnowledgeBaseDefinition(original.knowledgeBasePlanDefinition(), original.planDefinitions(),
                        original.series(), codeSystems, original.outboundCodeSystemMap()));
        properties.setKnowledgeBaseDefinitionMap(definitions);
        return properties;
    }

    // Adds a copy of an existing season under a new code and dates, without adding it to any series.
    private CdsEngineProperties withUnreferencedSeason(final String sourceCode, final String code, final LocalDate start,
            final LocalDate end)
    {
        final Map<String, CdsEngineProperties.KnowledgeBaseDefinition> definitions =
                new HashMap<>(cdsEngineProperties.getKnowledgeBaseDefinitionMap());
        final String knowledgeBase = "https://terminology.cdsframework.org/PlanDefinition/ice-forecast";
        final CdsEngineProperties.KnowledgeBaseDefinition original = definitions.get(knowledgeBase);
        final Map<String, CodeSystem> codeSystems = new HashMap<>(original.codeSystems());
        final CodeSystem seasons = codeSystems.get("SUPPORTED_SEASON");
        final CodeSystemConcept source =
                seasons.concept().stream().filter(concept -> concept.code().equals(sourceCode)).findFirst().orElseThrow();
        final List<CodeSystemConceptProperty> seasonProperties = source.property().stream().map(property -> switch (property.code())
        {
            case "conceptMapping" -> CodeSystemConceptProperty.builder()
                    .code(property.code())
                    .valueCoding(Coding.builder().code("VACCINE_SEASON_" + code).display(code).build())
                    .build();
            case "startDate" -> CodeSystemConceptProperty.builder().code(property.code()).valueString(start.toString()).build();
            case "endDate" -> CodeSystemConceptProperty.builder().code(property.code()).valueString(end.toString()).build();
            default -> property;
        }).toList();
        final List<CodeSystemConcept> concepts = new ArrayList<>(seasons.concept());
        concepts.add(new CodeSystemConcept(code, code, seasonProperties));
        codeSystems.put("SUPPORTED_SEASON",
                new CodeSystem(seasons.name(), seasons.identifier(), seasons.description(), seasons.url(), seasons.title(),
                        seasons.version(), seasons.status(), seasons.content(), seasons.property(), concepts));
        definitions.put(knowledgeBase,
                new CdsEngineProperties.KnowledgeBaseDefinition(original.knowledgeBasePlanDefinition(), original.planDefinitions(),
                        original.series(), codeSystems, original.outboundCodeSystemMap()));
        final CdsEngineProperties properties = new CdsEngineProperties();
        properties.setKnowledgeBaseDefinitionMap(definitions);
        return properties;
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void loadsOverridesFromEnvironmentAliasesAndCanonicalProperties(final boolean environmentVariables)
    {
        final Map<String, Object> properties =
                environmentVariables
                ? Map.of("ICE_SEASONOVERRIDES_COVID19AUG2026SEASON_RECOMMENDATIONSTARTDATE", "2026-09-01",
                        "ICE_SEASONOVERRIDES_RSV20992100SEASON_RECOMMENDATIONSTARTDATE", "2099-11-01",
                        "ICE_SERIESOVERRIDES_HEPA2DOSECHILDADULTSERIES_NUMBEROFDOSESINSERIES", "2",
                        "ICE_SERIESOVERRIDES_HEPA2DOSECHILDADULTSERIES_RECURRINGDOSESAFTERSERIESCOMPLETE", "true",
                        "ICE_SERIESOVERRIDES_HEPA2DOSECHILDADULTSERIES_DOSEOVERRIDES_1_MINIMUMAGE", "1y",
                        "ICE_SERIESOVERRIDES_HEPA2DOSECHILDADULTSERIES_DOSEINTERVALOVERRIDES_1_2_MINIMUMINTERVAL", "6m",
                        "ICE_SERIESOVERRIDES_HEPA2DOSECHILDADULTSERIES_DOSEOVERRIDES_1_SERIESVACCINEOVERRIDES_83_PREFERRED", "true")
                : Map.of("ice.season-overrides.COVID_19_AUG_2026_SEASON.recommendation-start-date", "2026-09-01",
                        "ice.season-overrides.RSV_20992100_SEASON.recommendation-start-date", "2099-11-01",
                        "ice.series-overrides.HEP_A_2_DOSE_CHILD_ADULT_SERIES.number-of-doses-in-series", "2",
                        "ice.series-overrides.HEP_A_2_DOSE_CHILD_ADULT_SERIES.recurring-doses-after-series-complete", "true",
                        "ice.series-overrides.HEP_A_2_DOSE_CHILD_ADULT_SERIES.dose-overrides.1.minimum-age", "1y",
                        "ice.series-overrides.HEP_A_2_DOSE_CHILD_ADULT_SERIES.dose-interval-overrides.1.2.minimum-interval", "6m",
                        "ice.series-overrides.HEP_A_2_DOSE_CHILD_ADULT_SERIES.dose-overrides.1.series-vaccine-overrides.83.preferred",
                        "true");
        final MapPropertySource propertySource = environmentVariables
                                                 ? new SystemEnvironmentPropertySource("systemEnvironment", properties)
                                                 : new MapPropertySource("canonicalProperties", properties);
        final IceProperties overrides =
                new Binder(ConfigurationPropertySources.from(propertySource)).bind("ice", Bindable.of(IceProperties.class)).get();
        assertEquals(2, overrides.getSeasonOverrides().size());
        assertEquals(1, overrides.getSeriesOverrides().size());
        final IceProperties.SeriesOverride seriesOverride = overrides.getSeriesOverrides().values().iterator().next();
        assertEquals("1y", seriesOverride.doseOverrides().get(1).minimumAge());
        assertEquals("6m", seriesOverride.doseIntervalOverrides().get(1).get(2).minimumInterval());
        assertEquals(Boolean.TRUE, seriesOverride.doseOverrides().get(1).seriesVaccineOverrides().get("83").preferred());
        overrides.setIceBaseKnowledgeBase(iceProperties.getIceBaseKnowledgeBase());
        overrides.setKnowledgeBases(iceProperties.getKnowledgeBases());
        final SupportingDataService supportingDataService = new SupportingDataService(cdsEngineProperties, overrides);
        final String nycKnowledgeModuleId = supportingDataService.getKmIdFromKnowledgeBaseUrl(
                "https://terminology.cdsframework.org/PlanDefinition/ice-forecast|1.0.0");
        final ICESupportingDataConfiguration configuration =
                new ICESupportingDataConfiguration(supportingDataService.getBaseKnowledgeBaseId(), List.of(nycKnowledgeModuleId),
                        supportingDataService);
        assertEquals(LocalDate.of(2026, 9, 1), configuration.getSupportedSeasons()
                .getCopyOfAllSeasons()
                .stream()
                .filter(season -> normalizeSeasonCode(season.getSeasonName()).equals("COVID_19_AUG_2026_SEASON"))
                .findFirst()
                .orElseThrow()
                .getFullySpecifiedSeasonRecommendationStartDate());
        assertEquals(LocalDate.of(2099, 11, 1), configuration.getSupportedSeasons()
                .getSeasonItem("SUPPORTED_SEASON.RSV_20992100_SEASON")
                .getSeason()
                .getFullySpecifiedSeasonRecommendationStartDate());
        assertTrue(configuration.getSupportedSeries()
                .getCopyOfAllSeriesRules()
                .stream()
                .filter(series -> normalizeSeriesCode(series.getSeriesName()).equals("HEP_A_2_DOSE_CHILD_ADULT_SERIES"))
                .findFirst()
                .orElseThrow()
                .isRecurringDosesOccurAfterSeriesComplete());
    }

    // ICE3-1892: a season defined in the supporting data must be referenced by a series. A new annual season also becomes the
    // source of later generated seasons, so those are reported as unreferenced too.
    @ParameterizedTest
    @CsvSource({ "RSV_20242025_SEASON, RSV_20302031_SEASON, 2030-10-01, 2031-03-31, RSV_20312032_SEASON",
            "20152016_INFLUENZA_SEASON, 20302031_INFLUENZA_SEASON, 2030-07-01, 2031-06-30, 20312032_INFLUENZA_SEASON" })
    void failsStartupWhenADefinedSeasonIsNotReferencedByAnySeries(final String sourceCode, final String code, final LocalDate start,
            final LocalDate end, final String generatedSuccessor)
    {
        final SupportingDataService supportingDataService =
                new SupportingDataService(withUnreferencedSeason(sourceCode, code, start, end), iceProperties);
        final String nycKnowledgeModuleId = supportingDataService.getKmIdFromKnowledgeBaseUrl(
                "https://terminology.cdsframework.org/PlanDefinition/ice-forecast|1.0.0");

        final InconsistentConfigurationException exception = assertThrows(InconsistentConfigurationException.class,
                () -> new ICESupportingDataConfiguration(supportingDataService.getBaseKnowledgeBaseId(),
                        List.of(nycKnowledgeModuleId), supportingDataService));
        assertTrue(exception.getMessage().startsWith("Supported season code(s) are not referenced by any series data"),
                exception.getMessage());
        assertTrue(exception.getMessage().contains(code), exception.getMessage());
        assertTrue(exception.getMessage().contains(generatedSuccessor), exception.getMessage());
    }

    @Test
    public void publishesKnowledgeBasePlanDefinitionsAtTheEngineVersion()
    {
        for (final String canonical : List.of("https://terminology.cdsframework.org/PlanDefinition/ice-forecast",
                "https://terminology.cdsframework.org/ice/PlanDefinition/common-ice-forecast"))
            assertEquals(iceProperties.getIceVersion(),
                    cdsEngineProperties.getKnowledgeBaseDefinitionMap().get(canonical).knowledgeBasePlanDefinition().version(),
                    canonical);
        assertEquals(
                List.of("https://terminology.cdsframework.org/ice/Library/ice-forecast-logic|" + iceProperties.getIceVersion()),
                cdsEngineProperties.getKnowledgeBaseDefinitionMap()
                        .get("https://terminology.cdsframework.org/PlanDefinition/ice-forecast")
                        .knowledgeBasePlanDefinition()
                        .library());
    }

    @Test
    public void readsNumberOfDosesInSeriesFromSeriesPlanDefinitions()
    {
        final SupportingDataService supportingDataService = new SupportingDataService(cdsEngineProperties, iceProperties);
        final String kmId = supportingDataService.getKmIdFromKnowledgeBaseUrl(
                "https://terminology.cdsframework.org/PlanDefinition/ice-forecast|latest");
        assertEquals(2, supportingDataService.getNumberOfDosesInSeries(kmId, "HPV_2_DOSE_SERIES"));
        assertEquals(3, supportingDataService.getNumberOfDosesInSeries(kmId, "ZOSTER_3_DOSE_SERIES"));
        assertNull(supportingDataService.getNumberOfDosesInSeries(kmId, "NO_SUCH_SERIES"));
    }

    @Test
    public void seriesDoseVaccinesCarryNoDisplayNameInPlaceOfTheCode()
    {
        final SupportingDataService supportingDataService = new SupportingDataService(cdsEngineProperties, iceProperties);
        final String kmId = supportingDataService.getKmIdFromKnowledgeBaseUrl(
                "https://terminology.cdsframework.org/PlanDefinition/ice-forecast|latest");
        final List<org.cdsframework.ice.supportingdata.Vaccine> vaccines =
                supportingDataService.getSupportingKnowledgeBaseByKmId(kmId)
                        .series()
                        .values()
                        .stream()
                        .flatMap(seriesData -> seriesData.doses().values().stream())
                        .flatMap(dose -> dose.doseVaccines().values().stream())
                        .map(DoseVaccine::vaccine)
                        .toList();

        assertFalse(vaccines.isEmpty());
        // Series plans carry no CVX display names, so a parsed vaccine has none rather than its code.
        vaccines.forEach(vaccine -> assertNull(vaccine.displayName(), vaccine.code()));
    }

    @Test
    public void cvxReferencesLeaveDisplayNamesToTheVaccineCodeSystem() throws Exception
    {
        // CVX display names belong to SUPPORTED_VACCINES; copies in references drift from it.
        final List<String> problems = new ArrayList<>();
        cdsEngineProperties.getKnowledgeBaseDefinitionMap()
                .values()
                .stream()
                .map(CdsEngineProperties.KnowledgeBaseDefinition::planDefinitions)
                .filter(Objects::nonNull)
                .flatMap(planDefinitions -> planDefinitions.values().stream())
                .forEach(planDefinition -> streamCvxConcepts(planDefinition).filter(
                                concept -> concept.text() != null || concept.coding().stream().anyMatch(coding -> coding.display() != null))
                        .forEach(concept -> problems.add("PlanDefinition %s: %s".formatted(planDefinition.id(), concept))));

        try (final InputStream conceptDeterminationMethods = getClass().getClassLoader()
                .getResourceAsStream(CONCEPT_DETERMINATION_METHODS_RESOURCE))
        {
            assertNotNull(conceptDeterminationMethods, CONCEPT_DETERMINATION_METHODS_RESOURCE);
            final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            final Document document = factory.newDocumentBuilder().parse(conceptDeterminationMethods);
            final NodeList toConcepts = document.getElementsByTagNameNS("*", "toConcept");
            for (int toConceptIndex = 0; toConceptIndex < toConcepts.getLength(); toConceptIndex++)
            {
                final Element toConcept = (Element) toConcepts.item(toConceptIndex);
                if (toConcept.getAttribute("code").startsWith("VACCINE_CVX_") && toConcept.hasAttribute("displayName"))
                    problems.add("%s %s".formatted(CONCEPT_DETERMINATION_METHODS_RESOURCE, toConcept.getAttribute("code")));
            }

            final NodeList fromConceptsElements = document.getElementsByTagNameNS("*", "fromConcepts");
            for (int fromConceptsIndex = 0; fromConceptsIndex < fromConceptsElements.getLength(); fromConceptsIndex++)
            {
                final Element fromConcepts = (Element) fromConceptsElements.item(fromConceptsIndex);
                if (!CVX_OID.equals(fromConcepts.getAttribute("codeSystem")))
                    continue;

                if (fromConcepts.hasAttribute("displayName"))
                    problems.add("%s CVX fromConcepts repeats a display name".formatted(CONCEPT_DETERMINATION_METHODS_RESOURCE));

                final NodeList concepts = fromConcepts.getElementsByTagNameNS("*", "concept");
                for (int conceptIndex = 0; conceptIndex < concepts.getLength(); conceptIndex++)
                {
                    final Element concept = (Element) concepts.item(conceptIndex);
                    if (concept.hasAttribute("displayName"))
                        problems.add("%s CVX %s".formatted(CONCEPT_DETERMINATION_METHODS_RESOURCE, concept.getAttribute("code")));
                }
            }
        }

        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    public void servesPlanDefinitionVaccineDisplaysFromTheVaccineCodeSystem()
    {
        final SupportingDataService supportingDataService = new SupportingDataService(cdsEngineProperties, iceProperties);
        final Map<String, String> vaccineDisplays = cdsEngineProperties.getKnowledgeBaseDefinitionMap()
                .get(ICE_FORECAST_KNOWLEDGE_BASE)
                .codeSystems()
                .get("SUPPORTED_VACCINES")
                .concept()
                .stream()
                .collect(Collectors.toMap(CodeSystemConcept::code, CodeSystemConcept::display));

        final List<CodeableConcept> vaccines =
                supportingDataService.getPlanDefinitionsFromCanonicalUrlVersion(ICE_FORECAST_KNOWLEDGE_BASE, "latest")
                        .stream()
                        .flatMap(FullSupportingDataLoadTest::streamCvxConcepts)
                        .toList();

        assertFalse(vaccines.isEmpty());
        for (final CodeableConcept vaccine : vaccines)
        {
            final Coding coding = vaccine.coding().getFirst();
            assertEquals(vaccineDisplays.get(coding.code()), coding.display(), coding.code());
            assertEquals(coding.display(), vaccine.text(), coding.code());
        }
    }

    @Test
    void leavesNonCvxPlanDefinitionExtensionLabelsUnchanged()
    {
        final Coding evaluationStatus = new Coding("2.16.840.1.113883.3.795.12.100.2", null, "VALID", null);
        final Extension extension = Extension.builder()
                .url("urn:ice:test:non-cvx")
                .valueCodeableConcept(CodeableConcept.builder().coding(evaluationStatus).build())
                .build();
        final PlanDefinition plan = PlanDefinition.builder().id("non-cvx-extension-test").extension(extension).build();
        final Map<String, CdsEngineProperties.KnowledgeBaseDefinition> definitions =
                new HashMap<>(cdsEngineProperties.getKnowledgeBaseDefinitionMap());
        final CdsEngineProperties.KnowledgeBaseDefinition original = definitions.get(ICE_FORECAST_KNOWLEDGE_BASE);
        definitions.put(ICE_FORECAST_KNOWLEDGE_BASE,
                new CdsEngineProperties.KnowledgeBaseDefinition(original.knowledgeBasePlanDefinition(), Map.of(plan.id(), plan),
                        original.series(), original.codeSystems(), original.outboundCodeSystemMap()));
        final CdsEngineProperties properties = new CdsEngineProperties();
        properties.setKnowledgeBaseDefinitionMap(definitions);
        final SupportingDataService supportingData = new SupportingDataService(properties, iceProperties);

        final PlanDefinition resolved =
                supportingData.getPlanDefinitionsFromCanonicalUrlVersion(ICE_FORECAST_KNOWLEDGE_BASE, "latest")
                        .stream()
                        .filter(item -> plan.id().equals(item.id()))
                        .findFirst()
                        .orElseThrow();

        assertEquals(extension, resolved.extension().getFirst());
    }

    @Test
    public void derivesTargetDiseasesFromMaintainedVaccineCvxMappings()
    {
        final SupportingDataService supportingDataService = new SupportingDataService(cdsEngineProperties, iceProperties);
        final String kmId = supportingDataService.getKmIdFromKnowledgeBaseUrl(
                "https://terminology.cdsframework.org/PlanDefinition/ice-forecast|latest");
        final Map<String, Set<String>> expectedDiseases =
                Map.of("03", Set.of("14189004", "36989005", "36653000"), "04", Set.of("14189004", "36653000"), "01",
                        Set.of("397428000", "27836007", "76902006"), "28", Set.of("397428000", "76902006"), "10",
                        Set.of("398102009"));
        for (final Map.Entry<String, Set<String>> entry : expectedDiseases.entrySet())
        {
            final List<CodeableConcept> diseases = supportingDataService.getDiseasesForVaccine(kmId, entry.getKey());
            assertEquals(entry.getValue().size(), diseases.size(), "Disease count for CVX " + entry.getKey());
            assertTrue(diseases.stream()
                    .allMatch(disease -> disease.coding().size() == 1 && "http://snomed.info/sct".equals(
                            disease.coding().getFirst().system())));
            assertEquals(entry.getValue(),
                    diseases.stream().map(disease -> disease.coding().getFirst().code()).collect(Collectors.toSet()),
                    "Disease codes for CVX " + entry.getKey());
        }
        assertTrue(supportingDataService.getDiseasesForVaccine(kmId, "999").isEmpty());
    }

    @Test
    public void everyEvaluableVaccineComponentMapsEachOfItsDiseases()
    {
        // FHIR evaluations take their target diseases from the evaluated component CVX: a vaccine without components is
        // evaluated as itself, and a combination vaccine as each of its components.
        final SupportingDataService supportingDataService = new SupportingDataService(cdsEngineProperties, iceProperties);
        final String kmId = supportingDataService.getKmIdFromKnowledgeBaseUrl(
                "https://terminology.cdsframework.org/PlanDefinition/ice-forecast|latest");
        final List<CodeSystemConcept> vaccines = cdsEngineProperties.getKnowledgeBaseDefinitionMap()
                .get("https://terminology.cdsframework.org/PlanDefinition/ice-forecast")
                .codeSystems()
                .get("SUPPORTED_VACCINES")
                .concept();
        final Predicate<CodeSystemConceptProperty> isComponent = property -> "vaccineComponent".equals(property.code());
        final Set<String> components = new TreeSet<>();
        for (final CodeSystemConcept vaccine : vaccines)
        {
            final List<CodeSystemConceptProperty> properties = Optional.ofNullable(vaccine.property()).orElse(List.of());
            if (properties.stream().noneMatch(isComponent))
                components.add(vaccine.code());
            properties.stream().filter(isComponent).map(property -> property.valueCoding().code()).forEach(components::add);
        }

        assertTrue(components.size() > 50, "Evaluable components: " + components.size());

        final Map<String, CodeSystemConcept> vaccinesByCode =
                vaccines.stream().collect(Collectors.toMap(CodeSystemConcept::code, vaccine -> vaccine, (first, _) -> first));
        final List<String> problems = new java.util.ArrayList<>();
        for (final String component : components)
        {
            final CodeSystemConcept vaccine = vaccinesByCode.get(component);
            if (vaccine == null)
            {
                problems.add("component CVX %s is not a supported vaccine".formatted(component));
                continue;
            }
            final long declared = Optional.ofNullable(vaccine.property())
                    .orElse(List.of())
                    .stream()
                    .filter(property -> "diseaseImmunity".equals(property.code()))
                    .count();
            final int mapped = supportingDataService.getDiseasesForVaccine(kmId, component).size();
            if (declared == 0 || mapped != declared)
                problems.add("CVX %s declares %d diseaseImmunity values and maps %d".formatted(component, declared, mapped));
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    public void supportedVaccinesKeepDisplayNamesOnTheirOwnConcepts()
    {
        final List<CodeSystemConcept> vaccines = cdsEngineProperties.getKnowledgeBaseDefinitionMap()
                .get("https://terminology.cdsframework.org/PlanDefinition/ice-forecast")
                .codeSystems()
                .get("SUPPORTED_VACCINES")
                .concept();
        final List<String> problems = new ArrayList<>();
        final Map<String, List<String>> customNamesByCvx = new HashMap<>();
        for (final CodeSystemConcept vaccine : vaccines)
        {
            final List<CodeSystemConceptProperty> properties = Optional.ofNullable(vaccine.property()).orElse(List.of());
            final List<String> customNames = properties.stream()
                    .filter(property -> "customName".equals(property.code()))
                    .map(CodeSystemConceptProperty::valueString)
                    .toList();
            if (!customNames.isEmpty())
                customNamesByCvx.put(vaccine.code(), customNames);

            final List<String> brandNames = properties.stream()
                    .filter(property -> "brandName".equals(property.code()))
                    .map(CodeSystemConceptProperty::valueString)
                    .toList();
            if (brandNames.stream().anyMatch(brandName -> brandName == null || brandName.isBlank())
                    || brandNames.stream().distinct().count() != brandNames.size())
                problems.add("CVX %s has blank or repeated brandName values: %s".formatted(vaccine.code(), brandNames));

            properties.stream()
                    .map(CodeSystemConceptProperty::valueCoding)
                    .filter(Objects::nonNull)
                    .filter(coding -> "2.16.840.1.113883.12.292".equals(coding.system()) && coding.display() != null)
                    .forEach(coding -> problems.add(
                            "CVX %s repeats the display of CVX %s".formatted(vaccine.code(), coding.code())));
        }

        assertEquals(Map.ofEntries(
                        Map.entry("521", List.of("COVID-19 SP, protein-based, adjuvanted (VidPrevtyn Beta), Sanofi-GSK (non-US)")),
                        Map.entry("212", List.of("COVID-19 vaccine, vector-nr, rS-Ad26, PF, 0.5 mL (Janssen)")),
                        Map.entry("210", List.of("COVID-19 vaccine, vector-nr, rS-ChAdOx1, PF, 0.5 mL (AstraZeneca, non-US)")),
                        Map.entry("230", List.of("COVID-19, mRNA, LNP-S, bivalent, PF, 10 mcg/0.2 mL (Moderna, booster, 6m-5y)")),
                        Map.entry("301", List.of("COVID-19, mRNA, LNP-S, bivalent, PF, 10 mcg/0.2 mL dose (Pfizer, booster, 5-11y)")),
                        Map.entry("302", List.of("COVID-19, mRNA, LNP-S, bivalent, PF, 3 mcg/0.2 mL dose (Pfizer, booster, 6m-4y)")),
                        Map.entry("300", List.of("COVID-19, mRNA, LNP-S, bivalent, PF, 30 mcg/0.3 mL dose (Pfizer, booster, >= 12y)")),
                        Map.entry("229",
                                List.of("COVID-19, mRNA, LNP-S, bivalent, PF, 50 mcg/0.5 mL or 25mcg/0.25 mL dose (Moderna, bivalent booster)")),
                        Map.entry("334", List.of("COVID-19, mRNA, LNP-S, PF, 10 mcg/0.2 mL (mNEXSPIKE, Moderna, >= 12y)")),
                        Map.entry("218", List.of("COVID-19, mRNA, LNP-S, PF, 10 mcg/0.2 mL dose, tris-sucrose (Pfizer, 5-11y)")),
                        Map.entry("207", List.of("COVID-19, mRNA, LNP-S, PF, 100 mcg/0.5mL dose or 50 mcg/0.25mL dose (Moderna)")),
                        Map.entry("311", List.of("COVID-19, mRNA, LNP-S, PF, 25 mcg/0.25 mL (SPIKEVAX, Moderna, 6m-11y)")),
                        Map.entry("219", List.of("COVID-19, mRNA, LNP-S, PF, 3 mcg/0.2 mL dose, tris-sucrose (Pfizer, 6m-4y)")),
                        Map.entry("208", List.of("COVID-19, mRNA, LNP-S, PF, 30 mcg/0.3 mL dose (Pfizer)")),
                        Map.entry("217", List.of("COVID-19, mRNA, LNP-S, PF, 30 mcg/0.3 mL dose, tris-sucrose (Pfizer, >= 12y)")),
                        Map.entry("312", List.of("COVID-19, mRNA, LNP-S, PF, 50 mcg/0.5 mL (SPIKEVAX, Moderna, >= 12y)")),
                        Map.entry("221", List.of("COVID-19, mRNA, LNP-S, PF, 50 mcg/0.5 mL dose (Moderna)")),
                        Map.entry("228", List.of("COVID-19, mRNA, LNP-S, PF, pediatric 25 mcg/0.25 mL dose (Moderna, 6m-5y)")),
                        Map.entry("227", List.of("COVID-19, mRNA, LNP-S, PF, pediatric 50 mcg/0.5 mL dose (Moderna)")),
                        Map.entry("310", List.of("COVID-19, mRNA, LNP-S, PF, tris-sucrose, 10 mcg/0.3 mL (COMIRNATY, Pfizer, 5-11y)")),
                        Map.entry("308", List.of("COVID-19, mRNA, LNP-S, PF, tris-sucrose, 3 mcg/0.3 mL (Pfizer, 6m-4y)")),
                        Map.entry("309", List.of("COVID-19, mRNA, LNP-S, PF, tris-sucrose, 30 mcg/0.3 mL (COMIRNATY, Pfizer, >= 12y)")),
                        Map.entry("313", List.of("COVID-19, subunit, rS-nanoparticle, adjuvanted, PF, 5 mcg/0.5 mL (Novavax, >= 12y)")),
                        Map.entry("211", List.of("COVID-19, subunit, rS-nanoparticle+Matrix-M1 Adjuvant, PF, 0.5 mL (Novavax)")),
                        Map.entry("195", List.of("DT, IPV adsorbed (non-US)")), Map.entry("110", List.of("DTaP-Hep B-IPV (PEDIARIX)")),
                        Map.entry("50", List.of("DTaP-Hib (TRIHIBIT)")), Map.entry("120", List.of("DTaP-Hib-IPV (PENTACEL)")),
                        Map.entry("146", List.of("DTaP,IPV,Hib,HepB (VAXELIS)")), Map.entry("22", List.of("DTP-Hib (TETRAMUNE)")),
                        Map.entry("102", List.of("DTP-Hib-Hep B (non-US)")),
                        Map.entry("104", List.of("Hep A-Hep B (TWINRIX)")),
                        Map.entry("193", List.of("Hep A-Hep B, pediatric/adolescent (non-US)")),
                        Map.entry("220", List.of("HepB recombinant, 3-antigen, Al(OH)3 (PREHEVBRIO)")),
                        Map.entry("189", List.of("HepB-CpG (HEPLISAV-B, adjuvanted)")), Map.entry("47", List.of("Hib (HbOC) (HIBTITER)")),
                        Map.entry("46", List.of("Hib (PRP-D) (PROHIBIT)")), Map.entry("49", List.of("Hib (PRP-OMP) (PEDVAXHIB)")),
                        Map.entry("51", List.of("Hib-Hep B (COMVAX)")), Map.entry("118", List.of("HPV, bivalent (CERVARIX)")),
                        Map.entry("62", List.of("HPV, quadrivalent (GARDASIL)")), Map.entry("04", List.of("M/R (Measles/Rubella)")),
                        Map.entry("163", List.of("meningococcal B, OMV (Bexsero, 4C)")),
                        Map.entry("162", List.of("meningococcal B, recombinant (Trumenba, FHbp)")),
                        Map.entry("148", List.of("Meningococcal C/Y-HIB PRP (MENHIBRIX)")),
                        Map.entry("203", List.of("meningococcal conjugate quadrivalent, MenACWY-TT (MCV4) (MenQuadfi)")),
                        Map.entry("136", List.of("Meningococcal MCV4O (MENVEO)")),
                        Map.entry("114", List.of("meningococcal MCV4P (MENACTRA)")),
                        Map.entry("32", List.of("meningococcal MPSV4 (MENOMUNE)")),
                        Map.entry("328", List.of("Meningococcal oligosaccharide (MenACWY), (MenB), PF (PENMENVY, MenABCWY) ")),
                        Map.entry("316", List.of("Meningococcal polysaccharide (MenACWY-TT conjugate), (MenB), PF (PENBRAYA, MenABCWY) ")),
                        Map.entry("94", List.of("MMRV (PROQUAD)")), Map.entry("179", List.of("OPV ,monovalent, unspecified (non-US)")),
                        Map.entry("178", List.of("OPV bivalent (non-US)")), Map.entry("177", List.of("PCV10 (non-US)")),
                        Map.entry("324", List.of("Poliovirus, inactivated, fractional-dose (fIPV) (non-US)")),
                        Map.entry("175", List.of("Rabies - IM Diploid cell culture")),
                        Map.entry("176", List.of("Rabies - IM fibroblast culture")),
                        Map.entry("18", List.of("Rabies, intramuscular injection")), Map.entry("34", List.of("Rabies immune globulin")),
                        Map.entry("40", List.of("Rabies, intradermal injection")),
                        Map.entry("90", List.of("Rabies, unspecified formulation")),
                        Map.entry("119", List.of("rotavirus, monovalent (ROTARIX)")),
                        Map.entry("116", List.of("rotavirus, pentavalent (ROTATEQ)")),
                        Map.entry("305", List.of("RSV, bivalent, protein subunit RSVpreF, diluent reconstituted, 0.5 mL, PF (ABRYSVO)")),
                        Map.entry("332", List.of("RSV, mAb, clesrovimab-cfor, 0.7 mL, neonate and infant, PF (ENFLONSIA)")),
                        Map.entry("326", List.of("RSV, mRNA, injectable, PF (mRESVIA)")),
                        Map.entry("303", List.of("RSV, recombinant, protein subunit RSVpreF, adjuvant reconstituted, 0.5 mL, PF (Arexvy)")),
                        Map.entry("138", List.of("Td (adult) (not absorbed)")),
                        Map.entry("121", List.of("zoster live (ZOSTAVAX)")),
                        Map.entry("187", List.of("zoster recombinant (SHINGRIX)")),
                        Map.entry("306", List.of("RSV, mAb, nirsevimab-alip, 0.5 mL, neonate to 24 months (BEYFORTUS)")),
                        Map.entry("307", List.of("RSV, mAb, nirsevimab-alip, 1 mL, neonate to 24 months (BEYFORTUS)")),
                        Map.entry("206", List.of("Vaccinia, smallpox monkeypox vaccine live, PF, SQ or ID injection (JYNNEOS)"))),
                customNamesByCvx);
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    public void testLoadFullSupportingData_CommonAndNYC()
    {
        assertNotNull(iceProperties, "IceProperties should be injected");
        assertTrue(iceProperties.getScheduleFlags().contains("HEP_B_EXTRA_DOSE_ACCEPTED_INSTEAD_OF_VALID"));
        assertTrue(iceProperties.getScheduleFlags().contains("POLIO_EXTRA_DOSE_ACCEPTED_INSTEAD_OF_VALID"));
        final SupportingDataService supportingDataService = new SupportingDataService(cdsEngineProperties, iceProperties);
        final String baseKnowledgeModuleId = supportingDataService.getBaseKnowledgeBaseId();
        final String nycKnowledgeModuleId = supportingDataService.getKmIdFromKnowledgeBaseUrl(
                "https://terminology.cdsframework.org/PlanDefinition/ice-forecast|latest");

        final ICESupportingDataConfiguration configuration = assertDoesNotThrow(
                () -> new ICESupportingDataConfiguration(baseKnowledgeModuleId, List.of(nycKnowledgeModuleId),
                        supportingDataService));
        assertNotNull(configuration.getSupportedCdsLists());
        assertFalse(configuration.getSupportedCdsLists().isEmpty());
        assertFalse(configuration.getSupportedSeries().isEmpty());
        final Vaccine cvx121 = configuration.getSupportedVaccines().getVaccineItem("SUPPORTED_VACCINES.121").getVaccine();
        assertTrue(cvx121.isValidInMultipleVaccineGroups());
        assertEquals(Set.of("SUPPORTED_DISEASE_CONCEPT.ZOSTER", "SUPPORTED_DISEASE_CONCEPT.VARICELLA"),
                cvx121.getAllDiseasesTargetedForImmunity());
        final Set<String> configuredSeasonCodes = configuration.getSupportedSeasons()
                .getCopyOfAllSeasons()
                .stream()
                .map(org.cdsframework.ice.service.Season::getSeasonName)
                .map(FullSupportingDataLoadTest::normalizeSeasonCode)
                .filter(Predicate.not(String::isBlank))
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> referencedSeasonCodes = configuration.getSupportedSeries()
                .getCopyOfAllSeriesRules()
                .stream()
                .map(org.cdsframework.ice.service.SeriesRules::getSeasons)
                .filter(java.util.Objects::nonNull)
                .flatMap(java.util.Collection::stream)
                .map(org.cdsframework.ice.service.Season::getSeasonName)
                .map(FullSupportingDataLoadTest::normalizeSeasonCode)
                .filter(Predicate.not(String::isBlank))
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> missingSeasonCodes = new TreeSet<>(configuredSeasonCodes);
        missingSeasonCodes.removeAll(referencedSeasonCodes);
        assertTrue(missingSeasonCodes.isEmpty(),
                "Supported seasons not referenced by series data: " + String.join(", ", missingSeasonCodes));
        assertNotNull(configuration.getSupportedSeasons().getSeasonItem("SUPPORTED_SEASON.RSV_20262027_SEASON"));
        assertNotNull(configuration.getSupportedSeasons().getSeasonItem("SUPPORTED_SEASON.20262027_INFLUENZA_SEASON"));

        final CdsEngineProperties.KnowledgeBaseDefinition nycModule =
                supportingDataService.getSupportingKnowledgeBaseByKmId(nycKnowledgeModuleId);
        final CodeSystem supportedScheduleFlags = Optional.ofNullable(nycModule.codeSystems())
                .map(codeSystems -> codeSystems.get(SUPPORTED_SCHEDULE_FLAGS_CODE_SYSTEM_NAME))
                .orElse(null);
        assertNotNull(supportedScheduleFlags, "SUPPORTED_SCHEDULE_FLAGS code system should be loaded");
        assertEquals("https://terminology.cdsframework.org/ice/schedule-flags", supportedScheduleFlags.url());
        final Set<String> supportedScheduleFlagCodes = Optional.ofNullable(supportedScheduleFlags.concept())
                .orElse(List.of())
                .stream()
                .map(CodeSystemConcept::code)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        assertTrue(supportedScheduleFlagCodes.contains("HEP_B_EXTRA_DOSE_ACCEPTED_INSTEAD_OF_VALID"));
        assertTrue(supportedScheduleFlagCodes.contains("POLIO_EXTRA_DOSE_ACCEPTED_INSTEAD_OF_VALID"));

        final CodeSystem subpotentReasonCodeSystem = Optional.ofNullable(nycModule.codeSystems())
                .map(codeSystems -> codeSystems.get(IMMUNIZATION_SUBPOTENT_REASON_CODE_SYSTEM))
                .orElse(null);
        assertNotNull(subpotentReasonCodeSystem, "Expected subpotent reason CodeSystem to be loaded");
        assertTrue(Optional.ofNullable(subpotentReasonCodeSystem.concept())
                .orElse(List.of())
                .stream()
                .map(CodeSystemConcept::code)
                .anyMatch("coldchainbreak"::equals), "Expected subpotent reason CodeSystem to include coldchainbreak");

        final Set<String> supportedSeriesCodes = Optional.ofNullable(nycModule.codeSystems())
                .map(codeSystems -> codeSystems.get(SUPPORTED_SERIES_CODE_SYSTEM_NAME))
                .map(CodeSystem::concept)
                .orElse(List.of())
                .stream()
                .map(CodeSystemConcept::code)
                .filter(java.util.Objects::nonNull)
                .map(String::trim)
                .filter(Predicate.not(String::isBlank))
                .collect(Collectors.toCollection(TreeSet::new));

        final Set<String> seriesPlanDefinitionNames = Optional.ofNullable(nycModule.planDefinitions())
                .orElse(java.util.Map.of())
                .entrySet()
                .stream()
                .filter(entry -> PlanDefinitionSeriesDataConsumer.isSeriesPlanDefinition(entry.getValue()))
                .filter(entry -> entry.getKey() != null)
                .map(java.util.Map.Entry::getKey)
                .map(String::trim)
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> mapKeyNameMismatches = Optional.ofNullable(nycModule.planDefinitions())
                .orElse(java.util.Map.of())
                .entrySet()
                .stream()
                .filter(entry -> PlanDefinitionSeriesDataConsumer.isSeriesPlanDefinition(entry.getValue()))
                .filter(entry ->
                {
                    final PlanDefinition planDefinition = entry.getValue();
                    return entry.getKey() == null || planDefinition == null || planDefinition.name() == null || !entry.getKey()
                            .trim()
                            .equals(planDefinition.name().trim());
                })
                .map(java.util.Map.Entry::getKey)
                .collect(Collectors.toCollection(TreeSet::new));
        assertTrue(mapKeyNameMismatches.isEmpty(),
                "Series PlanDefinition key/name mismatches: " + String.join(", ", mapKeyNameMismatches));

        final Set<String> planDefinitionNamesMissingFromSupportedSeries = new TreeSet<>(seriesPlanDefinitionNames);
        planDefinitionNamesMissingFromSupportedSeries.removeAll(supportedSeriesCodes);
        assertTrue(planDefinitionNamesMissingFromSupportedSeries.isEmpty(),
                "Series PlanDefinition name(s) not found in SUPPORTED_SERIES: " + String.join(", ",
                        planDefinitionNamesMissingFromSupportedSeries));

        final Set<String> loadedSeriesCodes = configuration.getSupportedSeries()
                .getCopyOfAllSeriesRules()
                .stream()
                .map(org.cdsframework.ice.service.SeriesRules::getSeriesName)
                .filter(java.util.Objects::nonNull)
                .map(FullSupportingDataLoadTest::normalizeSeriesCode)
                .filter(Predicate.not(String::isBlank))
                .collect(Collectors.toCollection(TreeSet::new));
        final Set<String> supportedSeriesMissingFromSeriesData = new TreeSet<>(supportedSeriesCodes);
        supportedSeriesMissingFromSeriesData.removeAll(loadedSeriesCodes);
        assertTrue(supportedSeriesMissingFromSeriesData.isEmpty(),
                "SUPPORTED_SERIES concepts code(s) missing from series data: " + String.join(", ",
                        supportedSeriesMissingFromSeriesData));
    }
}
