package org.cdsframework.ice.supportingdata;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

import org.cdsframework.cds.supportingdata.SupportedCdsLists;
import org.cdsframework.fhir.CodeSystem;
import org.cdsframework.fhir.CodeSystemConcept;
import org.cdsframework.fhir.CodeSystemConceptProperty;
import org.cdsframework.fhir.Coding;
import org.cdsframework.ice.config.IceProperties;
import org.cdsframework.ice.service.InconsistentConfigurationException;
import org.cdsframework.ice.service.Season;
import org.cdsframework.ice.service.SeasonalConfiguration;
import org.cdsframework.ice.service.TargetSeasons;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.opencds.vmr.v1_0.internal.datatypes.CD;

class SupportedSeasonsMaterializationTest
{
    private static final String SEASON_PREFIX = "SUPPORTED_SEASON.";
    private static final String VACCINE_GROUP_OID = "2.16.840.1.113883.3.795.12.100.1";
    private static final String RSV_GROUP = "VACCINE_GROUP_CONCEPT.RSV";

    private static Season getSeason(final SupportedSeasons seasons, final String code)
    {
        return seasons.getSeasonItem(SEASON_PREFIX + code).getSeason();
    }

    private static IceProperties.SeasonOverride override(final String start, final String end, final String recommendationStart)
    {
        return new IceProperties.SeasonOverride(start == null ? null : LocalDate.parse(start),
                end == null ? null : LocalDate.parse(end),
                recommendationStart == null ? null : LocalDate.parse(recommendationStart), null, null);
    }

    private static CodeSystemConcept rsvSeason(final int startYear, final int startMonth, final int startDay, final int endMonth,
            final int endDay, final LocalDate recommendationStart)
    {
        return season("RSV_%d%d_SEASON".formatted(startYear, startYear + 1), "RSV", LocalDate.of(startYear, startMonth, startDay),
                LocalDate.of(startYear + 1, endMonth, endDay), recommendationStart);
    }

    private static CodeSystemConcept season(final String code, final String group, final LocalDate start, final LocalDate end,
            final LocalDate recommendationStart)
    {
        return CodeSystemConcept.builder()
                .code(code)
                .display("%d-%d %s Season".formatted(start.getYear(), end.getYear(), group))
                .property(mapping(code))
                .property(group(group))
                .property(property("startDate", start.toString()))
                .property(property("endDate", end.toString()))
                .property(property("recommendationStartDate", recommendationStart == null ? null : recommendationStart.toString()))
                .build();
    }

    private static CodeSystemConceptProperty mapping(final String code)
    {
        return CodeSystemConceptProperty.builder()
                .code("conceptMapping")
                .valueCoding(Coding.builder().code("VACCINE_SEASON_%s".formatted(code)).build())
                .build();
    }

    private static CodeSystemConceptProperty group(final String group)
    {
        return CodeSystemConceptProperty.builder()
                .code("vaccineGroup")
                .valueCoding(Coding.builder().code(group).system(VACCINE_GROUP_OID).build())
                .build();
    }

    private static CodeSystemConceptProperty property(final String code, final String value)
    {
        return CodeSystemConceptProperty.builder().code(code).valueString(value).build();
    }

    private static SupportedSeasons supportedSeasons(final List<CodeSystemConcept> concepts)
    {
        final SupportedCdsLists lists = new SupportedCdsLists(List.of());
        lists.addSupportedCodeSystem(CodeSystem.builder().name("SUPPORTED_SEASON").concept(concepts).build(),
                "2.16.840.1.113883.3.795.12.100.11");
        lists.addSupportedCodeSystem(CodeSystem.builder()
                .name("VACCINE_GROUP_CONCEPT")
                .concept(CodeSystemConcept.builder().code("RSV").build())
                .concept(CodeSystemConcept.builder().code("INFLUENZA").build())
                .concept(CodeSystemConcept.builder().code("COVID_19").build())
                .concept(CodeSystemConcept.builder().code("INFLUENZA_H1N1").build())
                .build(), VACCINE_GROUP_OID);
        final SupportedVaccineGroups groups = Mockito.mock(SupportedVaccineGroups.class);
        Mockito.when(groups.getAssociatedSupportedCdsLists()).thenReturn(lists);
        for (final String group : List.of("RSV", "INFLUENZA", "COVID_19", "INFLUENZA_H1N1"))
        {
            final LocallyCodedVaccineGroupItem item = Mockito.mock(LocallyCodedVaccineGroupItem.class);
            Mockito.when(item.getCdsItemName()).thenReturn("VACCINE_GROUP_CONCEPT.%s".formatted(group));
            Mockito.when(groups.getVaccineGroupItem(item.getCdsItemName())).thenReturn(item);
        }
        final ICESupportingDataConfiguration configuration = Mockito.mock(ICESupportingDataConfiguration.class);
        Mockito.when(configuration.getSupportedCdsLists()).thenReturn(lists);
        Mockito.when(configuration.getSupportedVaccineGroups()).thenReturn(groups);
        return new SupportedSeasons(configuration);
    }

    private static SupportedSeasons copyForEvaluation(final SupportedSeasons seasons, final LocalDate evaluationDate,
            final List<String> exclusions)
    {
        return seasons.copyForEvaluation(evaluationDate, Map.of(), exclusions);
    }

    @ParameterizedTest
    @CsvSource({ "RSV, RSV_20242025_SEASON, RSV_%d%d_SEASON, 2024-10-01, 2025-03-31",
            "INFLUENZA, 20152016_INFLUENZA_SEASON, %d%d_INFLUENZA_SEASON, 2015-07-01, 2016-06-30" })
    void materializesAnnualSeasonsThroughTheFinalSupportedSeason(final String group, final String sourceCode,
            final String codePattern, final LocalDate start, final LocalDate end)
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(season(sourceCode, group, start, end, null)));
        seasons.initializeFromCdsLists(Map.of());

        final int endYear = 2027;
        final Season generated = getSeason(seasons, codePattern.formatted(endYear - 1, endYear));
        Assertions.assertEquals(LocalDate.of(endYear - 1, start.getMonth(), start.getDayOfMonth()),
                generated.getFullySpecifiedSeasonStartDate());
        Assertions.assertEquals(LocalDate.of(endYear, end.getMonth(), end.getDayOfMonth()),
                generated.getFullySpecifiedSeasonEndDate());
        Assertions.assertEquals(generated.getFullySpecifiedSeasonStartDate(),
                generated.getFullySpecifiedSeasonRecommendationStartDate());
        Assertions.assertTrue(generated.isDefinedBySeriesTableRules());
        Assertions.assertFalse(generated.isDefaultSeason());
        Assertions.assertNotNull(seasons.getSeasonItem(SEASON_PREFIX + codePattern.formatted(2099, 2100)));
        Assertions.assertNull(seasons.getSeasonItem(SEASON_PREFIX + codePattern.formatted(2100, 2101)));
        Assertions.assertEquals(1, seasons.getCopyOfExplicitlyDefinedSeasons().size());
        Assertions.assertNotNull(seasons.getSeasonItem(SEASON_PREFIX + sourceCode));
        Assertions.assertEquals("%d-%d %s Season".formatted(endYear - 1, endYear, group),
                seasons.getSeasonItem(generated.getSeasonName()).getCdsConcept().getDisplayName());
    }

    @Test
    void keepsIdentifiersIndependentOfTheServerLocale()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        final Locale originalLocale = Locale.getDefault();
        try
        {
            Locale.setDefault(Locale.forLanguageTag("ar"));
            seasons.initializeFromCdsLists(Map.of("RSV_20262027_SEASON", override(null, null, "2026-11-01")));
            Assertions.assertEquals(LocalDate.of(2026, 11, 1),
                    getSeason(seasons, "RSV_20262027_SEASON").getFullySpecifiedSeasonRecommendationStartDate());
        }
        finally
        {
            Locale.setDefault(originalLocale);
        }
    }

    @Test
    void associatesImplicitSeasonsOnlyWithTheirExplicitSeriesTemplate()
    {
        final SupportedSeasons seasons =
                supportedSeasons(List.of(rsvSeason(2015, 10, 1, 3, 31, null), rsvSeason(2018, 9, 1, 4, 30, null)));
        seasons.initializeFromCdsLists(Map.of());
        final List<Season> olderSeries = seasons.getSeasonsAssociatedWith(List.of(getSeason(seasons, "RSV_20152016_SEASON")));
        Assertions.assertEquals(List.of("SUPPORTED_SEASON.RSV_20152016_SEASON", "SUPPORTED_SEASON.RSV_20162017_SEASON",
                "SUPPORTED_SEASON.RSV_20172018_SEASON"), olderSeries.stream().map(Season::getSeasonName).sorted().toList());
        final List<Season> newerSeries = seasons.getSeasonsAssociatedWith(List.of(getSeason(seasons, "RSV_20182019_SEASON")));
        Assertions.assertTrue(
                newerSeries.stream().anyMatch(season -> season.getSeasonName().equals("SUPPORTED_SEASON.RSV_20192020_SEASON")));
        Assertions.assertTrue(seasons.getSeasonsAssociatedWith(List.of()).isEmpty());
    }

    @Test
    void copiesRequestSeasonsWithoutCarryingExplicitOverridesOrMutatingStartupData()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(Map.of("RSV_20242025_SEASON", override("2024-08-01", null, "2024-09-01")));
        final SupportedSeasons request =
                seasons.copyForEvaluation(LocalDate.of(2030, 11, 1), Map.of(RSV_GROUP, List.of(LocalDate.of(2024, 11, 1))),
                        List.of());
        final Season future = getSeason(request, "RSV_20302031_SEASON");
        Assertions.assertEquals(LocalDate.of(2030, 10, 1), future.getFullySpecifiedSeasonStartDate());
        Assertions.assertEquals(LocalDate.of(2030, 10, 1), future.getFullySpecifiedSeasonRecommendationStartDate());
        Assertions.assertEquals(LocalDate.of(2024, 8, 1),
                getSeason(request, "RSV_20242025_SEASON").getFullySpecifiedSeasonStartDate());
        getSeason(request, "RSV_20242025_SEASON").setSeasonStartDate(LocalDate.of(2024, 1, 1));
        Assertions.assertEquals(LocalDate.of(2024, 8, 1),
                getSeason(seasons, "RSV_20242025_SEASON").getFullySpecifiedSeasonStartDate());
        final CD coding = seasons.getSeasonCoding(future);
        Assertions.assertEquals("RSV_20302031_SEASON", coding.getCode());
        Assertions.assertEquals("2030-2031 RSV Season", coding.getDisplayName());
    }

    @Test
    void resolvesGeneratedSeriesReferencesOnlyInTheCorrectCodeSystem()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(Map.of());
        Assertions.assertNotNull(seasons.getSeasonItemByCoding(
                CD.builder().code("RSV_20262027_SEASON").codeSystem("2.16.840.1.113883.3.795.12.100.11").build()));
        Assertions.assertNull(
                seasons.getSeasonItemByCoding(CD.builder().code("RSV_20262027_SEASON").codeSystem("wrong-system").build()));
    }

    @ParameterizedTest
    @CsvSource({ "RSV_20262027_SEASON, 2027-10-15", "RSV_20262027_SEASON, 2028-03-31", "RSV_20302031_SEASON, 2031-10-01" })
    void rejectsAtStartupAnOverrideOverlappingTheSeasonThatFollowsIt(final String target, final LocalDate end)
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> seasons.initializeFromCdsLists(Map.of(target, override(null, end.toString(), null))));
    }

    // The off-season of a season belongs to it, so a July date selects the season that ended in March
    @ParameterizedTest
    @CsvSource({ "2026-11-01, 2026, 2027", "2026-07-01, 2025, 2026", "2024-07-01, 2024, 2025", "2101-11-01, 2099, 2099" })
    void selectsTheContiguousSeasonsFromTheEarliestDateThroughTheSeasonAfterTheLatest(final LocalDate evaluationDate,
            final int firstStartYear, final int lastStartYear)
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(Map.of());
        final List<String> expected = new ArrayList<>();
        for (int startYear = firstStartYear; startYear <= lastStartYear; startYear++)
            expected.add("SUPPORTED_SEASON.RSV_%d%d_SEASON".formatted(startYear, startYear + 1));
        Assertions.assertEquals(expected, copyForEvaluation(seasons, evaluationDate, List.of()).getCopyOfAllSeasons()
                .stream()
                .sorted(Comparator.comparing(Season::getFullySpecifiedSeasonStartDate))
                .map(Season::getSeasonName)
                .toList());
    }

    @Test
    void rejectsAtStartupALeapDayTemplateWhoseSuccessorCannotBeGenerated()
    {
        final SupportedSeasons seasons =
                supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null), rsvSeason(2027, 10, 1, 2, 29, null)));
        Assertions.assertThrows(InconsistentConfigurationException.class, () -> seasons.initializeFromCdsLists(Map.of()));
    }

    @Test
    void limitsDefaultProjectionToBeforeTheFirstEffectiveExplicitSeason()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(Map.of("RSV_20242025_SEASON", override("2024-08-01", null, null)));
        final SeasonalConfiguration configuration = new SeasonalConfiguration(List.of(),
                copyForEvaluation(seasons, LocalDate.of(2030, 5, 1), List.of()).getCopyOfAllSeasons(),
                seasons.getFirstExplicitSeasonStartDates());
        Assertions.assertTrue(configuration.dateUsesDefaultSeason(RSV_GROUP, LocalDate.of(2024, 7, 31)));
        Assertions.assertFalse(configuration.dateUsesDefaultSeason(RSV_GROUP, LocalDate.of(2024, 8, 1)));
        Assertions.assertFalse(configuration.dateUsesDefaultSeason(RSV_GROUP, LocalDate.of(2030, 5, 1)));
        Assertions.assertTrue(configuration.dateUsesDefaultSeason("VACCINE_GROUP_CONCEPT.COVID_19", LocalDate.of(2030, 5, 1)));
    }

    @Test
    void respectsRequestExclusionsAndTheImplicitSeasonCap()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(Map.of());
        final SupportedSeasons capped = copyForEvaluation(seasons, LocalDate.of(2101, 11, 1), List.of());
        Assertions.assertNotNull(capped.getSeasonItem("SUPPORTED_SEASON.RSV_20992100_SEASON"));
        Assertions.assertNull(capped.getSeasonItem("SUPPORTED_SEASON.RSV_21002101_SEASON"));
        Assertions.assertTrue(
                copyForEvaluation(seasons, LocalDate.of(2101, 11, 1), List.of(RSV_GROUP)).getCopyOfAllSeasons().isEmpty());
    }

    @Test
    void selectsSeasonsOnlyForAdministrationsRecordedAgainstThatVaccineGroup()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(Map.of());
        final LocalDate evaluationDate = LocalDate.of(2026, 11, 1);
        final SupportedSeasons unrelated = seasons.copyForEvaluation(evaluationDate,
                Map.of("VACCINE_GROUP_CONCEPT.COVID_19", List.of(LocalDate.of(2020, 5, 1), LocalDate.of(2205, 5, 1))), List.of());
        Assertions.assertNull(unrelated.getSeasonItem("SUPPORTED_SEASON.RSV_20252026_SEASON"));
        Assertions.assertNotNull(unrelated.getSeasonItem("SUPPORTED_SEASON.RSV_20272028_SEASON"));
        Assertions.assertNull(unrelated.getSeasonItem("SUPPORTED_SEASON.RSV_20282029_SEASON"));
        final SupportedSeasons related =
                seasons.copyForEvaluation(evaluationDate, Map.of(RSV_GROUP, List.of(LocalDate.of(2040, 11, 1))), List.of());
        Assertions.assertNotNull(related.getSeasonItem("SUPPORTED_SEASON.RSV_20402041_SEASON"));
        Assertions.assertNotNull(related.getSeasonItem("SUPPORTED_SEASON.RSV_20412042_SEASON"));
        Assertions.assertNull(related.getSeasonItem("SUPPORTED_SEASON.RSV_20422043_SEASON"));
    }

    @Test
    void identifiesDatesAfterTheFinalSupportedSeason()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(Map.of());
        final SupportedSeasons request =
                seasons.copyForEvaluation(LocalDate.of(2026, 11, 1), Map.of(RSV_GROUP, List.of(LocalDate.of(2205, 5, 1))),
                        List.of());
        final Season last = getSeason(request, "RSV_20992100_SEASON");
        Assertions.assertNull(request.getSeasonItem("SUPPORTED_SEASON.RSV_21002101_SEASON"));
        Assertions.assertTrue(SupportedSeasons.dateFollowsFinalImplicitSeason(last, LocalDate.of(2205, 5, 1)));
        Assertions.assertFalse(SupportedSeasons.dateFollowsFinalImplicitSeason(last, LocalDate.of(2100, 1, 15)));
        Assertions.assertFalse(SupportedSeasons.dateFollowsFinalImplicitSeason(getSeason(request, "RSV_20982099_SEASON"),
                LocalDate.of(2205, 5, 1)));
    }

    @Test
    void doesNotTreatASeasonEndingIn2100AsFinalWhenALaterExplicitSeasonFollows()
    {
        final SupportedSeasons seasons =
                supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null), rsvSeason(2100, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(Map.of());
        final LocalDate administrationDate = LocalDate.of(2205, 5, 1);
        final SupportedSeasons request =
                seasons.copyForEvaluation(LocalDate.of(2026, 11, 1), Map.of(RSV_GROUP, List.of(administrationDate)), List.of());
        final SeasonalConfiguration configuration =
                new SeasonalConfiguration(List.of(), request.getCopyOfAllSeasons(), seasons.getFirstExplicitSeasonStartDates());

        Assertions.assertFalse(configuration.dateFollowsFinalSeason(getSeason(request, "RSV_20992100_SEASON"), administrationDate));
        Assertions.assertTrue(configuration.dateFollowsFinalSeason(getSeason(request, "RSV_21002101_SEASON"), administrationDate));
    }

    @Test
    void historicalDefaultProjectionDoesNotBridgeMultipleUndefinedYears()
    {
        final Season defaults = new Season("DEFAULT_INFLUENZA_SEASON", "VACCINE_GROUP_CONCEPT.INFLUENZA", true, 7, 1, 6, 30);
        final Season historical = Season.constructFullySpecifiedSeasonFromDefaultSeasonAndDate(defaults, LocalDate.of(2009, 11, 1));
        final Season firstExplicit =
                new Season("20122013_INFLUENZA_SEASON", "VACCINE_GROUP_CONCEPT.INFLUENZA", true, 7, 1, 2012, 6, 30, 2013);
        final TargetSeasons seasons = new TargetSeasons(LocalDate.of(2011, 11, 1));
        List.of(defaults, historical, firstExplicit).forEach(seasons::addTargetSeason);
        Assertions.assertFalse(historical.dateIsApplicableToSeason(LocalDate.of(2011, 11, 1)));
        Assertions.assertEquals(LocalDate.of(2010, 6, 30), historical.getFullySpecifiedSeasonOffSeasonEndDate());
        Assertions.assertEquals(LocalDate.of(2010, 7, 1), seasons.getNextSeasonRecommendationStartDate(historical));
    }

    @Test
    void targetedOverrideDoesNotCarryIntoFollowingSeason()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2015, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(Map.of("RSV_20182019_SEASON", override("2018-08-01", "2019-04-30", "2018-09-01")));

        final Season target = getSeason(seasons, "RSV_20182019_SEASON");
        Assertions.assertEquals(LocalDate.of(2018, 8, 1), target.getFullySpecifiedSeasonStartDate());
        Assertions.assertEquals(LocalDate.of(2018, 9, 1), target.getFullySpecifiedSeasonRecommendationStartDate());
        Assertions.assertEquals(LocalDate.of(2019, 4, 30), target.getFullySpecifiedSeasonEndDate());
        final Season following = getSeason(seasons, "RSV_20192020_SEASON");
        Assertions.assertEquals(LocalDate.of(2019, 10, 1), following.getFullySpecifiedSeasonStartDate());
        Assertions.assertEquals(LocalDate.of(2020, 3, 31), following.getFullySpecifiedSeasonEndDate());
        Assertions.assertEquals(following.getFullySpecifiedSeasonStartDate(),
                following.getFullySpecifiedSeasonRecommendationStartDate());
    }

    @Test
    void explicitOverrideDoesNotChangeSourceTemplateOrGeneratedSeasons()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, LocalDate.of(2024, 11, 1))));
        seasons.initializeFromCdsLists(Map.of("RSV_20242025_SEASON", override("2024-08-01", "2025-04-30", "2024-09-01")));

        final Season generated = getSeason(seasons, "RSV_20252026_SEASON");
        Assertions.assertEquals(LocalDate.of(2025, 10, 1), generated.getFullySpecifiedSeasonStartDate());
        Assertions.assertEquals(LocalDate.of(2025, 11, 1), generated.getFullySpecifiedSeasonRecommendationStartDate());
        Assertions.assertEquals(LocalDate.of(2026, 3, 31), generated.getFullySpecifiedSeasonEndDate());
        final Season source = seasons.getCopyOfExplicitlyDefinedSeasons().getFirst();
        Assertions.assertEquals(LocalDate.of(2024, 10, 1), source.getFullySpecifiedSeasonStartDate());
        source.setSeasonStartDate(LocalDate.of(2024, 1, 1));
        generated.setSeasonStartDate(LocalDate.of(2025, 1, 1));
        Assertions.assertEquals(LocalDate.of(2024, 10, 1),
                seasons.getCopyOfExplicitlyDefinedSeasons().getFirst().getFullySpecifiedSeasonStartDate());
        Assertions.assertEquals(LocalDate.of(2024, 8, 1),
                getSeason(seasons, "RSV_20242025_SEASON").getFullySpecifiedSeasonStartDate());
    }

    @Test
    void fillsHistoricalHolesAndSwitchesToLaterExplicitTemplate()
    {
        final SupportedSeasons seasons = supportedSeasons(
                List.of(rsvSeason(2018, 9, 1, 4, 30, LocalDate.of(2018, 9, 15)), rsvSeason(2015, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(Map.of());

        Assertions.assertEquals(LocalDate.of(2017, 10, 1),
                getSeason(seasons, "RSV_20172018_SEASON").getFullySpecifiedSeasonStartDate());
        Assertions.assertEquals(LocalDate.of(2018, 9, 1),
                getSeason(seasons, "RSV_20182019_SEASON").getFullySpecifiedSeasonStartDate());
        final Season following = getSeason(seasons, "RSV_20192020_SEASON");
        Assertions.assertEquals(LocalDate.of(2019, 9, 1), following.getFullySpecifiedSeasonStartDate());
        Assertions.assertEquals(LocalDate.of(2019, 9, 15), following.getFullySpecifiedSeasonRecommendationStartDate());
        Assertions.assertEquals(LocalDate.of(2020, 4, 30), following.getFullySpecifiedSeasonEndDate());
        Assertions.assertNull(seasons.getSeasonItem(SEASON_PREFIX + "RSV_20142015_SEASON"));
    }

    @ParameterizedTest
    @CsvSource({ "RSV, RSV_20992100_SEASON, RSV_20982100_SEASON, RSV20992100SEASON, RSV_20982099_SEASON",
            "INFLUENZA, 20992100_INFLUENZA_SEASON, 20982100_INFLUENZA_SEASON, 20992100INFLUENZASEASON, 20982099_INFLUENZA_SEASON" })
    void futureAliasesTargetOnlyTheirVaccineGroupsGeneratedSeason(final String group, final String targetCode,
            final String invalidCode, final String alias, final String precedingCode)
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null),
                season("20152016_INFLUENZA_SEASON", "INFLUENZA", LocalDate.of(2015, 7, 1), LocalDate.of(2016, 6, 30), null)));
        seasons.initializeFromCdsLists(Map.of(alias.toLowerCase(Locale.ROOT), override(null, null, "2099-11-01")));

        Assertions.assertEquals(LocalDate.of(2099, 11, 1),
                getSeason(seasons, targetCode).getFullySpecifiedSeasonRecommendationStartDate());
        Assertions.assertNotNull(seasons.getSeasonItem(SEASON_PREFIX + precedingCode));
        Assertions.assertNull(seasons.getSeasonItem(SEASON_PREFIX + invalidCode));
        final String otherGroupTarget = group.equals("RSV") ? "20992100_INFLUENZA_SEASON" : "RSV_20992100_SEASON";
        Assertions.assertNull(getSeason(seasons, otherGroupTarget).getSeasonRecommendationStartDate());
        Assertions.assertTrue(seasons.getCopyOfAllSeasons()
                .stream()
                .filter(Predicate.not(Season::isDefaultSeason))
                .allMatch(season -> season.getSeasonEndYear() <= 2100));
    }

    @ParameterizedTest
    @ValueSource(strings = { "RSV_21002101_SEASON", "RSV21002101SEASON", "RSV_20242026_SEASON", "RSV_20232024_SEASON",
            "UNKNOWN_20992100_SEASON", "COVID_19_20992100_SEASON", "RSV_20992100_SEASON_EXTRA" })
    void rejectsInvalidImplicitOverrideTargets(final String key)
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> seasons.initializeFromCdsLists(Map.of(key, override(null, null, null))));
        Assertions.assertFalse(seasons.isSupportingDataConsistent());
    }

    @Test
    void rejectsDuplicateCanonicalAndAliasOverrides()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        Assertions.assertThrows(InconsistentConfigurationException.class, () -> seasons.initializeFromCdsLists(
                Map.of("RSV_20992100_SEASON", override(null, null, null), "RSV20992100SEASON", override(null, null, null))));
    }

    @Test
    void rejectsAnOverrideMovingAnImplicitEndBeyond2100()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> seasons.initializeFromCdsLists(Map.of("RSV_20992100_SEASON", override(null, "2101-03-31", null))));
    }

    @Test
    void preservesExplicitFutureSeasonsWithoutApplyingTheImplicitYearCap()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2100, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(Map.of("RSV_21002101_SEASON", override(null, null, "2100-11-01")));
        Assertions.assertEquals(1, seasons.getCopyOfAllSeasons().size());
        Assertions.assertEquals(LocalDate.of(2100, 11, 1),
                getSeason(seasons, "RSV_21002101_SEASON").getFullySpecifiedSeasonRecommendationStartDate());
    }

    @ParameterizedTest
    @CsvSource({ "2026-10-01, 2025-10-01", "2026-10-02, 2025-10-01", "2026-03-31, 2024-10-01" })
    void rejectsOverlappingEffectiveRangesWithoutAdjustingAdjacentDates(final LocalDate end, final LocalDate start)
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        final InconsistentConfigurationException exception = Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> seasons.initializeFromCdsLists(
                        Map.of("RSV_20252026_SEASON", new IceProperties.SeasonOverride(start, end, null, null, null))));
        Assertions.assertTrue(exception.getMessage().contains("Overlapping seasons"));
        Assertions.assertEquals(LocalDate.of(2026, 10, 1),
                getSeason(seasons, "RSV_20262027_SEASON").getFullySpecifiedSeasonStartDate());
        Assertions.assertEquals(LocalDate.of(2027, 3, 31),
                getSeason(seasons, "RSV_20262027_SEASON").getFullySpecifiedSeasonEndDate());
    }

    @Test
    void permitsGapsAndDefaultsRecommendationToOverriddenStart()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(Map.of("RSV_20262027_SEASON", override("2026-11-01", "2027-02-28", null)));
        final Season target = getSeason(seasons, "RSV_20262027_SEASON");
        Assertions.assertEquals(LocalDate.of(2026, 11, 1), target.getFullySpecifiedSeasonRecommendationStartDate());
    }

    @ParameterizedTest
    @ValueSource(strings = { "2026-09-30", "2027-04-01" })
    void rejectsRecommendationOutsideEffectiveSeason(final String recommendationStart)
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> seasons.initializeFromCdsLists(Map.of("RSV_20262027_SEASON", override(null, null, recommendationStart))));
    }

    @Test
    void validatesDatesAfterAllOverridesAndAllowsRecommendationBoundaries()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        seasons.initializeFromCdsLists(
                Map.of("RSV_20252026_SEASON", override(null, "2026-09-30", "2026-09-30"), "RSV_20262027_SEASON",
                        override(null, null, "2026-10-01")));
        Assertions.assertEquals(LocalDate.of(2026, 9, 30),
                getSeason(seasons, "RSV_20252026_SEASON").getFullySpecifiedSeasonEndDate());
    }

    @Test
    void rejectsReversedEffectiveDateRange()
    {
        final SupportedSeasons seasons = supportedSeasons(List.of(rsvSeason(2024, 10, 1, 3, 31, null)));
        Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> seasons.initializeFromCdsLists(Map.of("RSV_20262027_SEASON", override("2027-04-01", null, null))));
    }

    @Test
    void rejectsDistinctSeasonIdentifiersWithIdenticalDateRanges()
    {
        final SupportedSeasons seasons = supportedSeasons(
                List.of(season("COVID_FIRST_SEASON", "COVID_19", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), null),
                        season("COVID_SECOND_SEASON", "COVID_19", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), null)));
        final InconsistentConfigurationException exception =
                Assertions.assertThrows(InconsistentConfigurationException.class, () -> seasons.initializeFromCdsLists(Map.of()));
        Assertions.assertTrue(exception.getMessage().contains("Overlapping seasons"));
    }

    @Test
    void allowsOverridesToRepairSourceOverlapBeforeValidation()
    {
        final SupportedSeasons seasons = supportedSeasons(
                List.of(season("COVID_FIRST_SEASON", "COVID_19", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), null),
                        season("COVID_SECOND_SEASON", "COVID_19", LocalDate.of(2025, 12, 1), LocalDate.of(2026, 12, 31), null)));
        seasons.initializeFromCdsLists(Map.of("COVID_FIRST_SEASON", override(null, "2025-11-30", null)));
        Assertions.assertEquals(LocalDate.of(2025, 11, 30),
                getSeason(seasons, "COVID_FIRST_SEASON").getFullySpecifiedSeasonEndDate());
        Assertions.assertEquals(LocalDate.of(2025, 12, 1),
                getSeason(seasons, "COVID_SECOND_SEASON").getFullySpecifiedSeasonStartDate());
    }

    @Test
    void preservesDefaultsAndExcludesCovidAndH1n1FromGeneration()
    {
        final CodeSystemConcept defaultSeason = CodeSystemConcept.builder()
                .code("RSV_DEFAULT_SEASON")
                .property(mapping("RSV_DEFAULT_SEASON"))
                .property(group("RSV"))
                .property(CodeSystemConceptProperty.builder().code("defaultSeason").valueBoolean(true).build())
                .property(property("defaultStartMonthAndDay", "10-01"))
                .property(property("defaultStopMonthAndDay", "03-31"))
                .build();
        final SupportedSeasons seasons = supportedSeasons(List.of(defaultSeason,
                season("COVID_19_AUG_2026_SEASON", "COVID_19", LocalDate.of(2026, 8, 28), LocalDate.of(2100, 1, 1), null),
                season("2009_H1N1_SEASON", "INFLUENZA_H1N1", LocalDate.of(2009, 10, 1), LocalDate.of(2010, 6, 30), null)));
        seasons.initializeFromCdsLists(
                Map.of("RSV_DEFAULT_SEASON", new IceProperties.SeasonOverride(null, null, null, "08-01", null)));

        Assertions.assertEquals(3, seasons.getCopyOfAllSeasons().size());
        final Season historical =
                Season.constructFullySpecifiedSeasonFromDefaultSeasonAndDate(getSeason(seasons, "RSV_DEFAULT_SEASON"),
                        LocalDate.of(2010, 9, 1));
        Assertions.assertEquals(LocalDate.of(2010, 8, 1), historical.getFullySpecifiedSeasonStartDate());
        Assertions.assertEquals(LocalDate.of(2011, 3, 31), historical.getFullySpecifiedSeasonEndDate());
    }

    @Test
    void rejectsUninferableAnnualSourceNamesAndLeapDayDates()
    {
        final SupportedSeasons invalidName = supportedSeasons(
                List.of(season("RSV_SPECIAL_SEASON", "RSV", LocalDate.of(2024, 10, 1), LocalDate.of(2025, 3, 31), null)));
        Assertions.assertThrows(InconsistentConfigurationException.class, () -> invalidName.initializeFromCdsLists(Map.of()));
        final SupportedSeasons separatedYears = supportedSeasons(
                List.of(season("RSV_2024_2025_SEASON", "RSV", LocalDate.of(2024, 10, 1), LocalDate.of(2025, 3, 31), null)));
        Assertions.assertThrows(InconsistentConfigurationException.class, () -> separatedYears.initializeFromCdsLists(Map.of()));
        final SupportedSeasons leapDay = supportedSeasons(List.of(rsvSeason(2023, 10, 1, 2, 29, null)));
        Assertions.assertThrows(InconsistentConfigurationException.class, () -> leapDay.initializeFromCdsLists(Map.of()));
    }

    @Test
    void appliesOutputDatesToSeasonsDerivedFromTheDefaultSeason()
    {
        final CodeSystemConcept defaultSeason = CodeSystemConcept.builder()
                .code("DEFAULT_INFLUENZA_SEASON")
                .property(mapping("DEFAULT_INFLUENZA_SEASON"))
                .property(group("INFLUENZA"))
                .property(CodeSystemConceptProperty.builder().code("defaultSeason").valueBoolean(true).build())
                .property(property("defaultStartMonthAndDay", "07-01"))
                .property(property("defaultStopMonthAndDay", "06-30"))
                .property(property("outputStartDate", "2012-07-01"))
                .build();
        final SupportedSeasons seasons = supportedSeasons(List.of(defaultSeason,
                season("20122013_INFLUENZA_SEASON", "INFLUENZA", LocalDate.of(2012, 7, 1), LocalDate.of(2013, 6, 30), null)));
        seasons.initializeFromCdsLists(Map.of());

        final Season fallSeason2011 =
                Season.constructFullySpecifiedSeasonFromDefaultSeasonAndDate(getSeason(seasons, "DEFAULT_INFLUENZA_SEASON"),
                        LocalDate.of(2011, 10, 1));
        Assertions.assertFalse(fallSeason2011.isOutputForDate(LocalDate.of(2011, 10, 1)));
        Assertions.assertTrue(getSeason(seasons, "20122013_INFLUENZA_SEASON").isOutputForDate(LocalDate.of(2012, 7, 1)));
        Assertions.assertTrue(getSeason(seasons, "20132014_INFLUENZA_SEASON").isOutputForDate(LocalDate.of(2013, 10, 1)));
    }

    @Test
    void limitsOutputToTheOutputDatesInclusive()
    {
        final CodeSystemConcept h1n1 = CodeSystemConcept.builder()
                .code("2009_H1N1_SEASON")
                .property(mapping("2009_H1N1_SEASON"))
                .property(group("INFLUENZA_H1N1"))
                .property(property("startDate", "2009-10-01"))
                .property(property("endDate", "2010-06-30"))
                .property(property("outputStartDate", "2009-10-01"))
                .property(property("outputEndDate", "2010-06-30"))
                .build();
        final SupportedSeasons seasons = supportedSeasons(List.of(h1n1));
        seasons.initializeFromCdsLists(Map.of());

        final Season season = Season.constructDeepCopyOfSeasonObject(getSeason(seasons, "2009_H1N1_SEASON"));
        Assertions.assertFalse(season.isOutputForDate(LocalDate.of(2009, 9, 30)));
        Assertions.assertTrue(season.isOutputForDate(LocalDate.of(2009, 10, 1)));
        Assertions.assertTrue(season.isOutputForDate(LocalDate.of(2010, 6, 30)));
        Assertions.assertFalse(season.isOutputForDate(LocalDate.of(2010, 7, 1)));
    }

    @Test
    void rejectsOutputEndDateBeforeOutputStartDate()
    {
        final CodeSystemConcept concept = CodeSystemConcept.builder()
                .code("COVID_19_DEC_2020_SEASON")
                .property(mapping("COVID_19_DEC_2020_SEASON"))
                .property(group("COVID_19"))
                .property(property("startDate", "1970-01-01"))
                .property(property("endDate", "2023-09-11"))
                .property(property("outputStartDate", "2020-03-01"))
                .property(property("outputEndDate", "2020-02-29"))
                .build();
        final SupportedSeasons seasons = supportedSeasons(List.of(concept));

        Assertions.assertThrows(InconsistentConfigurationException.class, () -> seasons.initializeFromCdsLists(Map.of()));
    }
}
