package org.cdsframework.ice.supportingdata;

import java.time.LocalDate;
import java.time.MonthDay;

import org.cdsframework.cds.supportingdata.SupportedCdsLists;
import org.cdsframework.ice.config.IceProperties;
import org.cdsframework.ice.service.InconsistentConfigurationException;
import org.cdsframework.ice.service.Season;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

public class ICESupportingDataConfigurationSeasonOverrideTest
{
    private SupportedSeasons supportedSeasons;

    @BeforeEach
    public void setUp()
    {
        final ICESupportingDataConfiguration configuration = Mockito.mock(ICESupportingDataConfiguration.class);
        final SupportedCdsLists supportedCdsLists = Mockito.mock(SupportedCdsLists.class);
        final SupportedVaccineGroups supportedVaccineGroups = Mockito.mock(SupportedVaccineGroups.class);
        Mockito.when(configuration.getSupportedCdsLists()).thenReturn(supportedCdsLists);
        Mockito.when(configuration.getSupportedVaccineGroups()).thenReturn(supportedVaccineGroups);

        supportedSeasons = new SupportedSeasons(configuration);
    }

    @Test
    public void testApplySeasonOverride_DefaultSeasonWithFixedStartDate_ThrowsException()
    {
        final Season season = Mockito.mock(Season.class);
        Mockito.when(season.isDefaultSeason()).thenReturn(true);
        Mockito.when(season.getSeasonName()).thenReturn("DefaultSeason");

        final IceProperties.SeasonOverride override = new IceProperties.SeasonOverride(LocalDate.now(), null, null, null, null);

        final InconsistentConfigurationException exception = Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> ReflectionTestUtils.invokeMethod(supportedSeasons, "applySeasonOverride", season, override));
        Assertions.assertEquals("Attempt to set season start or end date for a default season: DefaultSeason",
                exception.getMessage());
    }

    @Test
    public void testApplySeasonOverride_DefaultSeasonWithFixedEndDate_ThrowsException()
    {
        final Season season = Mockito.mock(Season.class);
        Mockito.when(season.isDefaultSeason()).thenReturn(true);
        Mockito.when(season.getSeasonName()).thenReturn("DefaultSeason");

        final IceProperties.SeasonOverride override = new IceProperties.SeasonOverride(null, LocalDate.now(), null, null, null);

        final InconsistentConfigurationException exception = Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> ReflectionTestUtils.invokeMethod(supportedSeasons, "applySeasonOverride", season, override));
        Assertions.assertEquals("Attempt to set season start or end date for a default season: DefaultSeason",
                exception.getMessage());
    }

    @Test
    public void testApplySeasonOverride_NonDefaultSeasonWithDefaultStart_ThrowsException()
    {
        final Season season = Mockito.mock(Season.class);
        Mockito.when(season.isDefaultSeason()).thenReturn(false);
        Mockito.when(season.getSeasonName()).thenReturn("NonDefaultSeason");

        final IceProperties.SeasonOverride override = new IceProperties.SeasonOverride(null, null, null, "01-01", null);

        final InconsistentConfigurationException exception = Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> ReflectionTestUtils.invokeMethod(supportedSeasons, "applySeasonOverride", season, override));
        Assertions.assertEquals("Attempt to set default start or end month and day for a non-default season: NonDefaultSeason",
                exception.getMessage());
    }

    @Test
    public void testApplySeasonOverride_NonDefaultSeasonWithDefaultStop_ThrowsException()
    {
        final Season season = Mockito.mock(Season.class);
        Mockito.when(season.isDefaultSeason()).thenReturn(false);
        Mockito.when(season.getSeasonName()).thenReturn("NonDefaultSeason");

        final IceProperties.SeasonOverride override = new IceProperties.SeasonOverride(null, null, null, null, "12-31");

        final InconsistentConfigurationException exception = Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> ReflectionTestUtils.invokeMethod(supportedSeasons, "applySeasonOverride", season, override));
        Assertions.assertEquals("Attempt to set default start or end month and day for a non-default season: NonDefaultSeason",
                exception.getMessage());
    }

    @Test
    public void testApplySeasonOverride_ValidDefaultOverride_Success()
    {
        final Season season = Mockito.mock(Season.class);
        Mockito.when(season.isDefaultSeason()).thenReturn(true);

        // We use a real object for getMonthDayObjectForSDMonthDayStr since we are using a real supportedSeasons
        // Or we can spy on it.
        final SupportedSeasons spySeasons = org.mockito.Mockito.spy(supportedSeasons);

        final MonthDay start = MonthDay.of(1, 1);
        final MonthDay stop = MonthDay.of(12, 31);
        Mockito.doReturn(start).when(spySeasons).getMonthDayObjectForSDMonthDayStr("01-01");
        Mockito.doReturn(stop).when(spySeasons).getMonthDayObjectForSDMonthDayStr("12-31");

        final IceProperties.SeasonOverride override = new IceProperties.SeasonOverride(null, null, null, "01-01", "12-31");

        ReflectionTestUtils.invokeMethod(spySeasons, "applySeasonOverride", season, override);

        Mockito.verify(season).setDefaultStartMonthAndDay(start);
        Mockito.verify(season).setDefaultEndMonthAndDay(stop);
    }

    @Test
    public void testApplySeasonOverride_ValidNonDefaultOverride_Success()
    {
        final Season season = Mockito.mock(Season.class);
        Mockito.when(season.isDefaultSeason()).thenReturn(false);

        final LocalDate start = LocalDate.of(2025, 1, 1);
        final LocalDate stop = LocalDate.of(2025, 12, 31);

        final IceProperties.SeasonOverride override = new IceProperties.SeasonOverride(start, stop, null, null, null);

        ReflectionTestUtils.invokeMethod(supportedSeasons, "applySeasonOverride", season, override);

        Mockito.verify(season).setSeasonStartDate(start);
        Mockito.verify(season).setSeasonEndDate(stop);
    }

    @Test
    public void testApplySeasonOverride_DefaultSeasonWithRecommendationStartDate_ThrowsException()
    {
        final Season season = Mockito.mock(Season.class);
        Mockito.when(season.isDefaultSeason()).thenReturn(true);
        Mockito.when(season.getSeasonName()).thenReturn("DefaultSeason");

        final IceProperties.SeasonOverride override = new IceProperties.SeasonOverride(null, null, LocalDate.now(), null, null);

        final InconsistentConfigurationException exception = Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> ReflectionTestUtils.invokeMethod(supportedSeasons, "applySeasonOverride", season, override));
        Assertions.assertEquals("Attempt to set recommendation start date for a default season: DefaultSeason",
                exception.getMessage());
    }

    @Test
    public void testApplySeasonOverride_ValidRecommendationStartDate_Success()
    {
        final Season season = new Season("Season", "VaccineGroup", true, 8, 1, 2026, 6, 30, 2027);
        final LocalDate recommendationStartDate = LocalDate.of(2026, 9, 1);
        final IceProperties.SeasonOverride override =
                new IceProperties.SeasonOverride(null, null, recommendationStartDate, null, null);

        ReflectionTestUtils.invokeMethod(supportedSeasons, "applySeasonOverride", season, override);

        Assertions.assertEquals(recommendationStartDate, season.getSeasonRecommendationStartDate());
    }

    @Test
    public void testApplySeasonOverride_RecommendationStartDateBeforeSeason_ThrowsException()
    {
        final Season season = new Season("Season", "VaccineGroup", true, 8, 1, 2026, 6, 30, 2027);
        final IceProperties.SeasonOverride override =
                new IceProperties.SeasonOverride(null, null, LocalDate.of(2026, 7, 31), null, null);

        final InconsistentConfigurationException exception = Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> ReflectionTestUtils.invokeMethod(supportedSeasons, "applySeasonOverride", season, override));
        Assertions.assertEquals(
                "Recommendation start date for season 'Season' must be between 2026-08-01 and 2027-06-30 inclusive: 2026-07-31",
                exception.getMessage());
    }

    @Test
    public void testApplySeasonOverride_RecommendationStartDateAfterSeason_ThrowsException()
    {
        final Season season = new Season("Season", "VaccineGroup", true, 8, 1, 2026, 6, 30, 2027);
        final IceProperties.SeasonOverride override =
                new IceProperties.SeasonOverride(null, null, LocalDate.of(2027, 7, 1), null, null);

        final InconsistentConfigurationException exception = Assertions.assertThrows(InconsistentConfigurationException.class,
                () -> ReflectionTestUtils.invokeMethod(supportedSeasons, "applySeasonOverride", season, override));
        Assertions.assertEquals(
                "Recommendation start date for season 'Season' must be between 2026-08-01 and 2027-06-30 inclusive: 2027-07-01",
                exception.getMessage());
    }

    @Test
    public void testApplySeasonOverride_CombinedDateOverride_ValidatesFinalRange()
    {
        final Season season = new Season("Season", "VaccineGroup", true, 8, 1, 2026, 6, 30, 2027);
        final LocalDate startDate = LocalDate.of(2026, 9, 1);
        final LocalDate recommendationStartDate = LocalDate.of(2026, 9, 15);
        final LocalDate endDate = LocalDate.of(2027, 7, 31);
        final IceProperties.SeasonOverride override =
                new IceProperties.SeasonOverride(startDate, endDate, recommendationStartDate, null, null);

        ReflectionTestUtils.invokeMethod(supportedSeasons, "applySeasonOverride", season, override);

        Assertions.assertEquals(startDate, season.getFullySpecifiedSeasonStartDate());
        Assertions.assertEquals(recommendationStartDate, season.getFullySpecifiedSeasonRecommendationStartDate());
        Assertions.assertEquals(endDate, season.getFullySpecifiedSeasonEndDate());
    }
}
