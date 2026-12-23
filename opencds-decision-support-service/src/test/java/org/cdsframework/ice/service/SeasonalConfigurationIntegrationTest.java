package org.cdsframework.ice.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.cdsframework.ice.config.CdsEngineProperties;
import org.cdsframework.ice.config.IceProperties;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.kie.api.KieBase;
import org.kie.api.KieServices;
import org.kie.api.runtime.KieSession;
import org.opencds.vmr.v1_0.internal.Demographics;
import org.opencds.vmr.v1_0.internal.EvalTime;
import org.opencds.vmr.v1_0.internal.EvaluatedPerson;
import org.opencds.vmr.v1_0.internal.ObservationResult;
import org.opencds.vmr.v1_0.internal.SubstanceAdministrationEvent;
import org.opencds.vmr.v1_0.internal.concepts.ImmunizationConcept;
import org.opencds.vmr.v1_0.internal.datatypes.CD;
import org.opencds.vmr.v1_0.internal.datatypes.IVLDate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * Runs the complete rule flow against request-owned seasonal configurations.
 * <p>
 * Season generation, targeted overrides, validation and recommendation start dates follow the ICE3-2122 and ICE3-2123
 * acceptance criteria, and the cases citing an ice-test-manager test follow that analyst-owned test. The other influenza and
 * RSV evaluation and forecast expectations are characterization tests: they record the existing clinical rules applied to
 * generated seasons, not independent proof of clinical correctness. Handling dates after the final supported season (2100)
 * is an implementation decision without an analyst-approved expected result.
 */
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = { IceProperties.class, CdsEngineProperties.class },
                      initializers = ConfigDataApplicationContextInitializer.class)
@TestPropertySource(properties = "spring.config.import=classpath:application.yml,"
        + "classpath:data/knowledgeCommon/org.cdsframework.ice/ice-supporting-data/iceSupportingData.yml,"
        + "classpath:data/knowledgeModule/org.nyc.cir.ice/ice-supporting-data/iceSupportingData.yml")
@EnableConfigurationProperties({ IceProperties.class, CdsEngineProperties.class })
class SeasonalConfigurationIntegrationTest
{
    private record Outcome(List<TargetSeries> selected,
                           List<TargetDose> doses,
                           List<ObservationResult> observations)
    {
    }

    private static KieBase rules;

    @BeforeAll
    static void loadRules()
    {
        rules = KieServices.get().getKieClasspathContainer().newKieBase(null);
        Assertions.assertFalse(rules.getKiePackages()
                .stream()
                .flatMap(knowledgePackage -> knowledgePackage.getRules().stream())
                .anyMatch(rule -> rule.getName().contains("Most Recent Prior Season")));
    }

    private static Season season(final SeasonalConfiguration configuration, final String code)
    {
        return configuration.seasons()
                .stream()
                .filter(season -> season.getSeasonName().equals("SUPPORTED_SEASON." + code))
                .findFirst()
                .orElseThrow();
    }

    private static TargetSeries selected(final Outcome outcome, final String group)
    {
        return outcome.selected()
                .stream()
                .filter(series -> series.getVaccineGroup().equals("VACCINE_GROUP_CONCEPT." + group))
                .findFirst()
                .orElseThrow();
    }

    private static TargetSeries selected(final Outcome outcome, final String group, final String seasonName)
    {
        return outcome.selected()
                .stream()
                .filter(series -> series.getVaccineGroup().equals("VACCINE_GROUP_CONCEPT." + group) && series.getTargetSeason()
                        .getSeasonName()
                        .equals(seasonName))
                .findFirst()
                .orElseThrow();
    }

    private static TargetDose dose(final Outcome outcome, final LocalDate administrationDate)
    {
        return outcome.doses()
                .stream()
                .filter(dose -> dose.getAssociatedTargetSeries().isSelectedSeries() && dose.getAdministrationDate()
                        .equals(administrationDate))
                .findFirst()
                .orElseThrow();
    }

    // The influenza season containing a date: the default season before 2012-07-01, then one season a year from July 1
    private static String influenzaSeason(final LocalDate date)
    {
        final int startYear = date.getMonthValue() >= 7 ? date.getYear() : date.getYear() - 1;
        return startYear < 2012
               ? "SUPPORTED_SEASON.DEFAULT_INFLUENZA_SEASON"
               : "SUPPORTED_SEASON." + startYear + (startYear + 1) + "_INFLUENZA_SEASON";
    }

    private static SubstanceAdministrationEvent administration(final String id, final LocalDate date)
    {
        final SubstanceAdministrationEvent event = new SubstanceAdministrationEvent();
        event.setId(id);
        final IVLDate interval = new IVLDate();
        interval.setLow(date);
        interval.setHigh(date);
        event.setAdministrationTimeInterval(interval);
        return event;
    }

    private static ImmunizationConcept immunization(final Schedule schedule, final SubstanceAdministrationEvent event,
            final String cvx)
    {
        final ImmunizationConcept concept = new ImmunizationConcept();
        concept.setConceptTargetId(event.getId());
        concept.setOpenCdsConceptCode(schedule.getICESupportingDataConfiguration()
                .getSupportedVaccines()
                .getVaccineItem("SUPPORTED_VACCINES." + cvx)
                .getVaccine()
                .getCdsConceptName());
        return concept;
    }

    @Autowired
    private IceProperties iceProperties;
    @Autowired
    private CdsEngineProperties cdsEngineProperties;

    @Test
    void associatesStartupSeasonsAndKeepsRsvAdultNonseasonal()
    {
        final Schedule schedule = schedule(Map.of());
        final List<SeriesRules> series = schedule.getAllSeries();
        Assertions.assertTrue(series.stream()
                .filter(item -> item.getSeriesName().equals("SUPPORTED_SERIES.RSV_INFANT_SERIES"))
                .flatMap(item -> item.getSeasons().stream())
                .anyMatch(season -> season.getSeasonName().equals("SUPPORTED_SEASON.RSV_20262027_SEASON")));
        Assertions.assertTrue(series.stream()
                .filter(item -> item.getSeriesName().equals("SUPPORTED_SERIES.RSV_ADULT_SERIES"))
                .allMatch(item -> item.getSeasons().isEmpty()));
        Assertions.assertTrue(series.stream()
                .filter(item -> item.getSeriesName().equals("SUPPORTED_SERIES.INFLUENZA_1_DOSE_SERIES"))
                .flatMap(item -> item.getSeasons().stream())
                .anyMatch(season -> season.getSeasonName().equals("SUPPORTED_SEASON.20262027_INFLUENZA_SEASON")));
    }

    @ParameterizedTest
    @CsvSource({ "2026-09-15, RECOMMENDED_IN_FUTURE", "2026-10-01, RECOMMENDED" })
    void appliesAnImplicitRsvOverrideThroughFinalForecastAndSeasonOutput(final LocalDate evaluationDate,
            final RecommendationStatus expectedStatus)
    {
        final Schedule schedule = schedule(Map.of("RSV_20262027_SEASON",
                new IceProperties.SeasonOverride(LocalDate.of(2026, 9, 1), null, LocalDate.of(2026, 10, 1), null, null)));
        final Outcome outcome = evaluate(schedule, evaluationDate, LocalDate.of(2026, 7, 1), "RSV", null, null);
        final TargetSeries target = selected(outcome, "RSV");
        Assertions.assertEquals("SUPPORTED_SEASON.RSV_20262027_SEASON", target.getTargetSeason().getSeasonName());
        Assertions.assertEquals(LocalDate.of(2026, 9, 1), target.getSeasonStartDate());
        Assertions.assertEquals(LocalDate.of(2026, 9, 1), target.getFinalEarliestDate());
        Assertions.assertEquals(LocalDate.of(2026, 10, 1), target.getFinalRecommendationDate());
        Assertions.assertEquals(expectedStatus, target.getRecommendationStatus());
        Assertions.assertTrue(outcome.observations()
                .stream()
                .filter(observation -> observation.getObservationFocus() != null && "SEASON".equals(
                        observation.getObservationFocus().getCode()))
                .anyMatch(observation -> "RSV_20262027_SEASON".equals(observation.getObservationValue().getConcept().getCode())
                        && observation.getObservationValue()
                        .getConcept()
                        .getDisplayName()
                        .startsWith("2026-2027 Infant RSV Season")));
    }

    // ICE3-2227: an RSV earliest date that would fall in the off-season moves to the next season's start, not its recommendation start
    @Test
    void offseasonForecastHonorsTheNextSeasonsRecommendationStart()
    {
        final Schedule schedule = schedule(Map.of("RSV_20262027_SEASON",
                new IceProperties.SeasonOverride(LocalDate.of(2026, 9, 1), null, LocalDate.of(2026, 10, 1), null, null)));
        final TargetSeries target =
                selected(evaluate(schedule, LocalDate.of(2026, 8, 15), LocalDate.of(2026, 7, 1), "RSV", null, null), "RSV");
        Assertions.assertEquals(LocalDate.of(2026, 9, 1), target.getFinalEarliestDate());
        Assertions.assertEquals(LocalDate.of(2026, 10, 1), target.getFinalRecommendationDate());
        Assertions.assertEquals(RecommendationStatus.RECOMMENDED_IN_FUTURE, target.getRecommendationStatus());
    }

    @Test
    void doseBetweenSeasonAndRecommendationStartRemainsValid()
    {
        final Schedule schedule = schedule(Map.of("RSV_20262027_SEASON",
                new IceProperties.SeasonOverride(LocalDate.of(2026, 9, 1), null, LocalDate.of(2026, 10, 1), null, null)));
        final Outcome outcome =
                evaluate(schedule, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 7, 1), "RSV", "306", LocalDate.of(2026, 9, 15));
        final TargetSeries target = selected(outcome, "RSV");
        Assertions.assertEquals("SUPPORTED_SEASON.RSV_20262027_SEASON", target.getTargetSeason().getSeasonName());
        Assertions.assertFalse(target.getTargetDoses().isEmpty());
        target.getTargetDoses().forEach(dose ->
        {
            Assertions.assertEquals(DoseStatus.VALID, dose.getStatus());
            Assertions.assertFalse(dose.getValidReasons().contains("EVALUATION_REASON_CONCEPT.OUTSIDE_SEASON"));
        });
    }

    @ParameterizedTest
    @CsvSource(
            { "RSV, 2030-07-01, RSV_20302031_SEASON, 2030-10-01", "INFLUENZA, 2000-01-01, 20302031_INFLUENZA_SEASON, 2030-07-01" })
    void selectsGeneratedFutureEvaluationSeasonsBeforeRulesRun(final String group, final LocalDate birth,
            final String expectedSeason, final LocalDate expectedStart)
    {
        final Schedule schedule = schedule(Map.of("RSV_20262027_SEASON",
                new IceProperties.SeasonOverride(LocalDate.of(2026, 8, 1), null, LocalDate.of(2026, 9, 1), null, null)));
        final Outcome outcome = evaluate(schedule, LocalDate.of(2030, 11, 1), birth, group, null, null);
        final TargetSeries target = selected(outcome, group);
        Assertions.assertEquals("SUPPORTED_SEASON." + expectedSeason, target.getTargetSeason().getSeasonName());
        Assertions.assertEquals(expectedStart, target.getSeasonStartDate());
        Assertions.assertFalse(target.getFinalRecommendationDate().isBefore(expectedStart));
        Assertions.assertTrue(
                schedule.getAllSeasons().stream().anyMatch(season -> season.getSeasonName().endsWith(expectedSeason)));
    }

    // An evaluation receives the seasons from the one containing its earliest relevant date through the season after its latest
    @Test
    void selectsOnlyTheSeasonsAnEvaluationNeeds()
    {
        final Schedule schedule = schedule(Map.of());
        final SubstanceAdministrationEvent event = administration("earlier-dose", LocalDate.of(2020, 10, 1));
        final List<String> selected = schedule.createSeasonalConfiguration(LocalDate.of(2026, 11, 1), List.of(event),
                        List.of(immunization(schedule, event, "141")), null)
                .seasons()
                .stream()
                .filter(season -> season.getVaccineGroup().equals("VACCINE_GROUP_CONCEPT.INFLUENZA"))
                .map(Season::getSeasonName)
                .sorted()
                .toList();
        final List<String> expected = new ArrayList<>(List.of("SUPPORTED_SEASON.DEFAULT_INFLUENZA_SEASON"));
        for (int startYear = 2020; startYear <= 2027; startYear++)
            expected.add("SUPPORTED_SEASON.%d%d_INFLUENZA_SEASON".formatted(startYear, startYear + 1));
        Assertions.assertEquals(expected.stream().sorted().toList(), selected);
    }

    @ParameterizedTest
    @CsvSource({ "RSV, 2023-11-01, 2023-07-01, RSV_DEFAULT_SEASON", "INFLUENZA, 2011-11-01, 2010-07-01, DEFAULT_INFLUENZA_SEASON" })
    void preservesHistoricalDefaultSeasonSelection(final String group, final LocalDate evaluationDate, final LocalDate birth,
            final String expectedSeason)
    {
        final Outcome outcome = evaluate(schedule(Map.of()), evaluationDate, birth, group, null, null);
        Assertions.assertEquals("SUPPORTED_SEASON." + expectedSeason, selected(outcome, group).getTargetSeason().getSeasonName());
    }

    @ParameterizedTest
    @CsvSource({ "2025-03-02, RSV_INFANT_SERIES", "2025-03-01, RSV_ADULT_SERIES" })
    void preservesTheRsvInfantAgeBoundary(final LocalDate birth, final String expectedSeries)
    {
        final Outcome outcome = evaluate(schedule(Map.of()), LocalDate.of(2026, 11, 1), birth, "RSV", null, null);
        Assertions.assertEquals("SUPPORTED_SERIES." + expectedSeries, selected(outcome, "RSV").getSeriesName());
    }

    @ParameterizedTest
    @CsvSource({ "2026-08-01, 2026-07-31", "2026-11-01, 2026-10-31" })
    void offSeasonEndsImmediatelyBeforeTheNextOverriddenSeason(final LocalDate nextStart, final LocalDate expectedEnd)
    {
        final Schedule schedule =
                schedule(Map.of("RSV_20262027_SEASON", new IceProperties.SeasonOverride(nextStart, null, null, null, null)));
        final SeasonalConfiguration configuration =
                schedule.createSeasonalConfiguration(LocalDate.of(2026, 7, 1), List.of(), List.of(), null);
        final TargetSeasons tracked = new TargetSeasons(LocalDate.of(2026, 7, 1));
        configuration.seasons().forEach(tracked::addTargetSeason);
        Assertions.assertEquals(expectedEnd, tracked.getAllSeasons("VACCINE_GROUP_CONCEPT.RSV")
                .stream()
                .filter(season -> season.getSeasonName().equals("SUPPORTED_SEASON.RSV_20252026_SEASON"))
                .findFirst()
                .orElseThrow()
                .getFullySpecifiedSeasonOffSeasonEndDate());
        Assertions.assertEquals(nextStart, season(configuration, "RSV_20262027_SEASON").getFullySpecifiedSeasonStartDate());
    }

    @Test
    void invalidatesASeasonalDoseAdministeredAfterTheFinalSupportedSeason()
    {
        final Outcome outcome =
                evaluate(schedule(Map.of()), LocalDate.of(2026, 11, 1), LocalDate.of(2000, 1, 1), "INFLUENZA", "141",
                        LocalDate.of(2205, 5, 1));
        final TargetDose dose = outcome.doses()
                .stream()
                .filter(item -> item.getAdministrationDate().equals(LocalDate.of(2205, 5, 1)))
                .findFirst()
                .orElseThrow();
        Assertions.assertEquals(DoseStatus.INVALID, dose.getStatus());
        Assertions.assertEquals("SUPPORTED_SEASON.20992100_INFLUENZA_SEASON",
                dose.getAssociatedTargetSeries().getTargetSeason().getSeasonName());
        Assertions.assertTrue(dose.getInvalidReasons().stream().anyMatch(reason -> reason.contains("OUTSIDE_")));
    }

    @Test
    void extendsSeasonsOnlyForAdministrationsTargetingTheSeasonalGroup()
    {
        final Schedule schedule = schedule(Map.of());
        final LocalDate evaluationDate = LocalDate.of(2026, 11, 1);
        final SubstanceAdministrationEvent event = administration("future-dose", LocalDate.of(2205, 5, 1));
        Assertions.assertTrue(
                schedule.createSeasonalConfiguration(evaluationDate, List.of(event), List.of(immunization(schedule, event, "03")),
                                null)
                        .seasons()
                        .stream()
                        .noneMatch(season -> season.getSeasonName().equals("SUPPORTED_SEASON.20992100_INFLUENZA_SEASON")));
        Assertions.assertTrue(
                schedule.createSeasonalConfiguration(evaluationDate, List.of(event), List.of(immunization(schedule, event, "141")),
                                null)
                        .seasons()
                        .stream()
                        .anyMatch(season -> season.getSeasonName().equals("SUPPORTED_SEASON.20992100_INFLUENZA_SEASON")));
    }

    @ParameterizedTest
    @CsvSource({ "INFLUENZA, 2000-01-01", "RSV, 2101-08-01" })
    void producesNoSeasonalForecastWhenEvaluatedAfterTheFinalSupportedSeason(final String group, final LocalDate birth)
    {
        final Outcome outcome = evaluate(schedule(Map.of()), LocalDate.of(2101, 11, 1), birth, group, null, null);
        Assertions.assertTrue(outcome.selected().stream().noneMatch(series -> series.getTargetSeason() != null));
    }

    // ice-test-manager "-Influenza 2026 2027 Season" test 50b378608576457ab7879bb1a0cbf88e
    @Test
    void appliesThe20152016SeriesSelectionRulesToGeneratedInfluenzaSeasons()
    {
        final Outcome outcome = evaluate(schedule(Map.of()), LocalDate.of(2026, 8, 27), LocalDate.of(2016, 8, 3), "INFLUENZA",
                List.of(Map.entry("331", LocalDate.of(2026, 8, 3)), Map.entry("333", LocalDate.of(2026, 8, 27))));
        final TargetSeries target = selected(outcome, "INFLUENZA");
        Assertions.assertEquals("SUPPORTED_SEASON.20262027_INFLUENZA_SEASON", target.getTargetSeason().getSeasonName());
        Assertions.assertEquals("SUPPORTED_SEASON.20152016_INFLUENZA_SEASON", target.getTargetSeason().getSourceSeasonName());
        Assertions.assertEquals("SUPPORTED_SERIES.INFLUENZA_1_DOSE_SERIES", target.getSeriesName());
        Assertions.assertEquals(RecommendationStatus.RECOMMENDED_IN_FUTURE, target.getRecommendationStatus());
        Assertions.assertEquals(LocalDate.of(2027, 7, 1), target.getFinalRecommendationDate());
    }

    // ice-test-manager "-COVID-19 2026-2027 Season" test 172604a5cb99ad9528577c083f511775; previously a COVID-19 special rule
    @Test
    void floorsCovid19RecommendationDateButNotEarliestDateAtTheSeasonRecommendationStart()
    {
        final TargetSeries target =
                selected(evaluate(schedule(Map.of()), LocalDate.of(2026, 8, 28), LocalDate.of(2016, 8, 1), "COVID_19", null, null),
                        "COVID_19");
        Assertions.assertEquals("SUPPORTED_SEASON.COVID_19_AUG_2026_SEASON", target.getTargetSeason().getSeasonName());
        Assertions.assertEquals(RecommendationStatus.RECOMMENDED_IN_FUTURE, target.getRecommendationStatus());
        Assertions.assertEquals(LocalDate.of(2026, 8, 28), target.getFinalEarliestDate());
        Assertions.assertEquals(LocalDate.of(2026, 9, 2), target.getFinalRecommendationDate());
    }

    @Test
    void doesNotForecastASeasonAfterTheFinalSupportedSeason()
    {
        final TargetSeries target = selected(
                evaluate(schedule(Map.of()), LocalDate.of(2100, 3, 1), LocalDate.of(1990, 1, 1), "INFLUENZA", "141",
                        LocalDate.of(2099, 9, 1)), "INFLUENZA");
        Assertions.assertEquals("SUPPORTED_SEASON.20992100_INFLUENZA_SEASON", target.getTargetSeason().getSeasonName());
        Assertions.assertEquals(RecommendationStatus.NOT_RECOMMENDED, target.getRecommendationStatus());
        Assertions.assertNull(target.getFinalRecommendationDate());
    }

    // A second influenza dose due after the season ends has its recommended date moved to the next season's recommendation start,
    // whether it falls in the off-season or between the next season's start and its recommendation start. Its earliest date falls in
    // the off-season and moves to the next season's start, not its recommendation start (ICE3-2227).
    @ParameterizedTest
    @CsvSource({ "2027-08-01, 2027-09-01", "2027-07-10, 2027-08-01", "2027-08-01," })
    void movesARecommendationDueAfterTheSeasonToTheNextSeasonsRecommendationStart(final LocalDate nextStart,
            final LocalDate nextRecommendationStart)
    {
        final Schedule schedule = schedule(Map.of("20272028_INFLUENZA_SEASON",
                new IceProperties.SeasonOverride(nextStart, null, nextRecommendationStart, null, null)));
        final TargetSeries target = selected(
                evaluate(schedule, LocalDate.of(2027, 6, 20), LocalDate.of(2024, 1, 1), "INFLUENZA", "141",
                        LocalDate.of(2027, 6, 15)), "INFLUENZA");
        Assertions.assertEquals("SUPPORTED_SEASON.20262027_INFLUENZA_SEASON", target.getTargetSeason().getSeasonName());
        Assertions.assertEquals(RecommendationStatus.RECOMMENDED_IN_FUTURE, target.getRecommendationStatus());
        Assertions.assertEquals(Objects.requireNonNullElse(nextRecommendationStart, nextStart),
                target.getFinalRecommendationDate());
        Assertions.assertEquals(nextStart, target.getFinalEarliestDate());
    }

    @Test
    void doesNotRecommendADoseDueAfterTheFinalSupportedSeason()
    {
        final TargetSeries target = selected(
                evaluate(schedule(Map.of()), LocalDate.of(2100, 6, 20), LocalDate.of(2097, 1, 1), "INFLUENZA", "141",
                        LocalDate.of(2100, 6, 15)), "INFLUENZA");
        Assertions.assertEquals("SUPPORTED_SEASON.20992100_INFLUENZA_SEASON", target.getTargetSeason().getSeasonName());
        Assertions.assertEquals(RecommendationStatus.NOT_RECOMMENDED, target.getRecommendationStatus());
        Assertions.assertNull(target.getFinalRecommendationDate());
    }

    // An adult's single dose on October 1 of each year: default season before 2012, explicit seasons 2012-2013 through 2015-2016,
    // then implicit seasons generated from 2015-2016 in the past and future up to the final supported season
    @ParameterizedTest
    @CsvSource({ "2005, DEFAULT_INFLUENZA_SEASON, INFLUENZA_2_DOSE_DEFAULT_SERIES, RECOMMENDED, 2005-10-29",
            "2011, DEFAULT_INFLUENZA_SEASON, INFLUENZA_2_DOSE_DEFAULT_SERIES, RECOMMENDED, 2011-10-29",
            "2012, 20122013_INFLUENZA_SEASON, INFLUENZA_1_DOSE_SERIES, RECOMMENDED_IN_FUTURE, 2013-07-01",
            "2015, 20152016_INFLUENZA_SEASON, INFLUENZA_1_DOSE_SERIES, RECOMMENDED_IN_FUTURE, 2016-07-01",
            "2016, 20162017_INFLUENZA_SEASON, INFLUENZA_1_DOSE_SERIES, RECOMMENDED_IN_FUTURE, 2017-07-01",
            "2020, 20202021_INFLUENZA_SEASON, INFLUENZA_1_DOSE_SERIES, RECOMMENDED_IN_FUTURE, 2021-07-01",
            "2030, 20302031_INFLUENZA_SEASON, INFLUENZA_1_DOSE_SERIES, RECOMMENDED_IN_FUTURE, 2031-07-01",
            "2050, 20502051_INFLUENZA_SEASON, INFLUENZA_1_DOSE_SERIES, RECOMMENDED_IN_FUTURE, 2051-07-01",
            "2075, 20752076_INFLUENZA_SEASON, INFLUENZA_1_DOSE_SERIES, RECOMMENDED_IN_FUTURE, 2076-07-01",
            "2099, 20992100_INFLUENZA_SEASON, INFLUENZA_1_DOSE_SERIES, NOT_RECOMMENDED," })
    void evaluatesAValidInfluenzaDoseInTheSeasonContainingIt(final int year, final String expectedSeason,
            final String expectedSeries, final RecommendationStatus expectedStatus, final LocalDate expectedRecommendationDate)
    {
        final LocalDate administrationDate = LocalDate.of(year, 10, 1);
        final Outcome outcome =
                evaluate(schedule(Map.of()), LocalDate.of(year, 10, 31), LocalDate.of(1950, 1, 1), "INFLUENZA", "141",
                        administrationDate);
        final TargetSeries target = selected(outcome, "INFLUENZA");
        Assertions.assertEquals("SUPPORTED_SEASON." + expectedSeason, target.getTargetSeason().getSeasonName());
        Assertions.assertEquals(
                year < 2016 ? target.getTargetSeason().getSeasonName() : "SUPPORTED_SEASON.20152016_INFLUENZA_SEASON",
                target.getTargetSeason().getSourceSeasonName());
        Assertions.assertEquals("SUPPORTED_SERIES." + expectedSeries, target.getSeriesName());
        Assertions.assertEquals(DoseStatus.VALID, dose(outcome, administrationDate).getStatus());
        Assertions.assertEquals(expectedStatus, target.getRecommendationStatus());
        Assertions.assertEquals(expectedRecommendationDate, target.getFinalRecommendationDate());
    }

    @Test
    void evaluatesAnInfluenzaHistorySpanningNinetyYearsOfSeasons()
    {
        final List<Map.Entry<String, LocalDate>> administrations = new ArrayList<>();
        for (int year = 2008; year <= 2098; year += 5)
            administrations.add(Map.entry("141", LocalDate.of(year, 10, 1)));
        final Outcome outcome =
                evaluate(schedule(Map.of()), LocalDate.of(2099, 1, 15), LocalDate.of(1950, 1, 1), "INFLUENZA", administrations);
        administrations.forEach(administration ->
        {
            final TargetDose dose = dose(outcome, administration.getValue());
            Assertions.assertEquals(DoseStatus.VALID, dose.getStatus(), administration.getValue().toString());
            Assertions.assertEquals(influenzaSeason(administration.getValue()),
                    dose.getAssociatedTargetSeries().getTargetSeason().getSeasonName());
        });
        final TargetSeries current = selected(outcome, "INFLUENZA", "SUPPORTED_SEASON.20982099_INFLUENZA_SEASON");
        Assertions.assertEquals(RecommendationStatus.RECOMMENDED_IN_FUTURE, current.getRecommendationStatus());
        Assertions.assertEquals(LocalDate.of(2099, 7, 1), current.getFinalRecommendationDate());
    }

    // A dose at three months of age is below the six-month minimum in default, explicit, past implicit and future implicit seasons
    @ParameterizedTest
    @CsvSource({ "2009, INFLUENZA_2_DOSE_DEFAULT_SERIES", "2013, INFLUENZA_2_DOSE_SERIES", "2019, INFLUENZA_2_DOSE_SERIES",
            "2070, INFLUENZA_2_DOSE_SERIES" })
    void invalidatesAnInfluenzaDoseBelowTheMinimumAgeInAnySeason(final int year, final String expectedSeries)
    {
        final LocalDate administrationDate = LocalDate.of(year, 10, 1);
        final Outcome outcome =
                evaluate(schedule(Map.of()), LocalDate.of(year, 11, 1), LocalDate.of(year, 7, 1), "INFLUENZA", "141",
                        administrationDate);
        final TargetDose dose = dose(outcome, administrationDate);
        Assertions.assertEquals(DoseStatus.INVALID, dose.getStatus());
        Assertions.assertTrue(dose.getInvalidReasons().contains("EVALUATION_REASON_CONCEPT.BELOW_MINIMUM_AGE_SERIES"));
        final TargetSeries target = selected(outcome, "INFLUENZA");
        Assertions.assertEquals(influenzaSeason(administrationDate), target.getTargetSeason().getSeasonName());
        Assertions.assertEquals("SUPPORTED_SERIES." + expectedSeries, target.getSeriesName());
        Assertions.assertEquals(RecommendationStatus.RECOMMENDED_IN_FUTURE, target.getRecommendationStatus());
        Assertions.assertEquals(LocalDate.of(year + 1, 1, 1), target.getFinalRecommendationDate());
    }

    // A four-year-old's second dose 10 days after the first is below the 24-day absolute minimum interval and must be repeated
    // 28 days after it; one 28 days after the first completes the season
    @ParameterizedTest
    @CsvSource({ "2009, 10, INFLUENZA_2_DOSE_DEFAULT_SERIES, INVALID, RECOMMENDED, 2009-11-08",
            "2009, 28, INFLUENZA_2_DOSE_DEFAULT_SERIES, VALID, RECOMMENDED_IN_FUTURE, 2010-07-01",
            "2013, 10, INFLUENZA_2_DOSE_SERIES, INVALID, RECOMMENDED, 2013-11-08",
            "2013, 28, INFLUENZA_2_DOSE_SERIES, VALID, RECOMMENDED_IN_FUTURE, 2014-07-01",
            "2020, 10, INFLUENZA_2_DOSE_SERIES, INVALID, RECOMMENDED, 2020-11-08",
            "2020, 28, INFLUENZA_2_DOSE_SERIES, VALID, RECOMMENDED_IN_FUTURE, 2021-07-01",
            "2080, 10, INFLUENZA_2_DOSE_SERIES, INVALID, RECOMMENDED, 2080-11-08",
            "2080, 28, INFLUENZA_2_DOSE_SERIES, VALID, RECOMMENDED_IN_FUTURE, 2081-07-01" })
    void evaluatesTheSecondChildhoodInfluenzaDoseAgainstTheMinimumIntervalInAnySeason(final int year, final int daysBetweenDoses,
            final String expectedSeries, final DoseStatus expectedStatus, final RecommendationStatus expectedRecommendationStatus,
            final LocalDate expectedRecommendationDate)
    {
        final LocalDate firstDose = LocalDate.of(year, 10, 1);
        final LocalDate secondDose = firstDose.plusDays(daysBetweenDoses);
        final Outcome outcome = evaluate(schedule(Map.of()), LocalDate.of(year, 12, 1), LocalDate.of(year - 4, 1, 1), "INFLUENZA",
                List.of(Map.entry("141", firstDose), Map.entry("141", secondDose)));
        Assertions.assertEquals(DoseStatus.VALID, dose(outcome, firstDose).getStatus());
        final TargetDose second = dose(outcome, secondDose);
        Assertions.assertEquals(expectedStatus, second.getStatus());
        Assertions.assertEquals(expectedStatus == DoseStatus.INVALID,
                second.getInvalidReasons().contains("EVALUATION_REASON_CONCEPT.BELOW_MINIMUM_INTERVAL"));
        final TargetSeries target = selected(outcome, "INFLUENZA");
        Assertions.assertEquals(influenzaSeason(firstDose), target.getTargetSeason().getSeasonName());
        Assertions.assertEquals("SUPPORTED_SERIES." + expectedSeries, target.getSeriesName());
        Assertions.assertEquals(expectedRecommendationStatus, target.getRecommendationStatus());
        Assertions.assertEquals(expectedRecommendationDate, target.getFinalRecommendationDate());
    }

    // Overriding an explicit, past implicit or future implicit season to start September 1 with recommendations from September 15
    // opens an off-season from July 1: a dose there is invalid in the prior season, while one before September 15 is valid
    @ParameterizedTest
    @CsvSource({ "2013", "2019", "2070" })
    void invalidatesAnInfluenzaDoseInTheOffSeasonBeforeAnOverriddenSeason(final int year)
    {
        final Schedule schedule = overriddenInfluenzaSeason(year);
        final LocalDate offSeasonDose = LocalDate.of(year, 8, 15);
        final Outcome offSeason =
                evaluate(schedule, LocalDate.of(year, 10, 1), LocalDate.of(1950, 1, 1), "INFLUENZA", "141", offSeasonDose);
        final TargetDose invalid = dose(offSeason, offSeasonDose);
        Assertions.assertEquals(DoseStatus.INVALID, invalid.getStatus());
        Assertions.assertTrue(invalid.getInvalidReasons().contains("EVALUATION_REASON_CONCEPT.OUTSIDE_FLU_VAC_SEASON"));
        Assertions.assertEquals(influenzaSeason(LocalDate.of(year, 6, 30)),
                invalid.getAssociatedTargetSeries().getTargetSeason().getSeasonName());
        final TargetSeries current = selected(offSeason, "INFLUENZA", influenzaSeason(LocalDate.of(year, 10, 1)));
        Assertions.assertEquals(RecommendationStatus.RECOMMENDED, current.getRecommendationStatus());
        Assertions.assertEquals(LocalDate.of(year, 9, 15), current.getFinalRecommendationDate());

        final LocalDate earlyDose = LocalDate.of(year, 9, 5);
        final Outcome early =
                evaluate(schedule, LocalDate.of(year, 10, 1), LocalDate.of(1950, 1, 1), "INFLUENZA", "141", earlyDose);
        final TargetDose valid = dose(early, earlyDose);
        Assertions.assertEquals(DoseStatus.VALID, valid.getStatus());
        Assertions.assertEquals(influenzaSeason(earlyDose), valid.getAssociatedTargetSeries().getTargetSeason().getSeasonName());
        Assertions.assertEquals(LocalDate.of(year + 1, 7, 1), selected(early, "INFLUENZA").getFinalRecommendationDate());
    }

    // Before an overridden season's recommendation start, an unvaccinated adult is recommended from that date, whether evaluated in
    // the off-season (from the prior season) or in the season itself
    @ParameterizedTest
    @CsvSource({ "2013, 08-15, 20122013_INFLUENZA_SEASON", "2013, 09-05, 20132014_INFLUENZA_SEASON",
            "2019, 08-15, 20182019_INFLUENZA_SEASON", "2019, 09-05, 20192020_INFLUENZA_SEASON",
            "2070, 08-15, 20692070_INFLUENZA_SEASON", "2070, 09-05, 20702071_INFLUENZA_SEASON" })
    void recommendsAnInfluenzaDoseFromAnOverriddenSeasonsRecommendationStart(final int year, final String evaluationMonthAndDay,
            final String expectedSeason)
    {
        final TargetSeries target = selected(
                evaluate(overriddenInfluenzaSeason(year), LocalDate.parse(year + "-" + evaluationMonthAndDay),
                        LocalDate.of(1950, 1, 1), "INFLUENZA", null, null), "INFLUENZA");
        Assertions.assertEquals("SUPPORTED_SEASON." + expectedSeason, target.getTargetSeason().getSeasonName());
        Assertions.assertEquals(RecommendationStatus.RECOMMENDED_IN_FUTURE, target.getRecommendationStatus());
        Assertions.assertEquals(LocalDate.of(year, 9, 1), target.getFinalEarliestDate());
        Assertions.assertEquals(LocalDate.of(year, 9, 15), target.getFinalRecommendationDate());
    }

    private Schedule overriddenInfluenzaSeason(final int year)
    {
        return schedule(Map.of("%d%d_INFLUENZA_SEASON".formatted(year, year + 1),
                new IceProperties.SeasonOverride(LocalDate.of(year, 9, 1), null, LocalDate.of(year, 9, 15), null, null)));
    }

    private Schedule schedule(final Map<String, IceProperties.SeasonOverride> overrides)
    {
        final IceProperties configuration = new IceProperties();
        configuration.setIceBaseKnowledgeBase(iceProperties.getIceBaseKnowledgeBase());
        configuration.setKnowledgeBases(iceProperties.getKnowledgeBases());
        configuration.setSeasonOverrides(overrides);
        final SupportingDataService supportingData = new SupportingDataService(cdsEngineProperties, configuration);
        return new Schedule("seasonal-integration", supportingData.getBaseKnowledgeBaseId(),
                List.of(supportingData.getKmIdFromKnowledgeBaseUrl(
                        "https://terminology.cdsframework.org/PlanDefinition/ice-forecast|1.0.0")), supportingData);
    }

    private Outcome evaluate(final Schedule schedule, final LocalDate evaluationDate, final LocalDate birth, final String group,
            final String cvx, final LocalDate administrationDate)
    {
        return evaluate(schedule, evaluationDate, birth, group,
                cvx == null ? List.of() : List.of(Map.entry(cvx, administrationDate)));
    }

    private Outcome evaluate(final Schedule schedule, final LocalDate evaluationDate, final LocalDate birth, final String group,
            final List<Map.Entry<String, LocalDate>> administrations)
    {
        try (final KieSession session = rules.newKieSession())
        {
            session.getEnvironment().set("org.jbpm.rule.task.waitstate", true);
            session.setGlobal("schedule", schedule);
            session.setGlobal("evalTime", evaluationDate);
            session.setGlobal("clientLanguage", "en");
            session.setGlobal("clientTimeZoneOffset", "+00:00");
            session.setGlobal("iceVersion", "test");
            session.setGlobal("namedObjects", new HashMap<>());
            session.setGlobal("assertions", new HashSet<>());
            session.setGlobal("vaccineGroupExclusions", schedule.getSupportedCdsLists()
                    .getCdsListItemsAssociatedWithCdsListCode("VACCINE_GROUP_CONCEPT")
                    .stream()
                    .map(item -> item.getCdsListItemName())
                    .filter(name -> !name.equals("VACCINE_GROUP_CONCEPT." + group))
                    .toList());
            for (final String flag : List.of("outputEarliestOverdueDates", "outputNumberOfDosesRemaining",
                    "outputSeriesInformationForEvaluations", "outputSeriesInformationForRecommendations",
                    "outputScheduleAuthorities", "doseOverrideFeatureEnabled", "outputSupplementalText",
                    "outputVaccineGroupRulesArtifact", "enableUnsupportedVaccinesGroup", "disableCovid19DoseNumberReset"))
                session.setGlobal(flag, flag.startsWith("outputSeriesInformation"));
            final EvaluatedPerson person = new EvaluatedPerson();
            person.setId("seasonal-test-patient");
            person.setFocalPerson(true);
            final Demographics demographics = new Demographics();
            demographics.setBirthTime(birth);
            demographics.setGender(CD.builder().code("F").build());
            person.setDemographics(demographics);
            session.insert(person);
            final EvalTime time = new EvalTime();
            time.setEvalTimeValue(evaluationDate);
            session.insert(time);
            for (int i = 0; i < administrations.size(); i++)
            {
                final SubstanceAdministrationEvent event =
                        administration("seasonal-test-dose-" + i, administrations.get(i).getValue());
                session.insert(event);
                session.insert(immunization(schedule, event, administrations.get(i).getKey()));
            }
            session.startProcess("PrimaryProcess");
            Assertions.assertTrue(session.fireAllRules(10000) < 10000);
            Assertions.assertTrue(session.getProcessInstances().isEmpty());
            return new Outcome(session.getObjects(TargetSeries.class::isInstance)
                    .stream()
                    .map(TargetSeries.class::cast)
                    .filter(TargetSeries::isSelectedSeries)
                    .toList(), session.getObjects(TargetDose.class::isInstance).stream().map(TargetDose.class::cast).toList(),
                    session.getObjects(ObservationResult.class::isInstance).stream().map(ObservationResult.class::cast).toList());
        }
    }
}
