package org.cdsframework.ice.service;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class TargetSeasonsTest
{
    private static final String INFLUENZA = "VACCINE_GROUP_CONCEPT.INFLUENZA";
    private static final String RSV = "VACCINE_GROUP_CONCEPT.RSV";

    private static Season influenzaDefault()
    {
        return new Season("SUPPORTED_SEASON.DEFAULT_INFLUENZA_SEASON", INFLUENZA, true, 7, 1, 6, 30);
    }

    private static Season influenza(final int startYear, final int startMonth, final int startDay)
    {
        return new Season("SUPPORTED_SEASON.%d%d_INFLUENZA_SEASON".formatted(startYear, startYear + 1), INFLUENZA, true, startMonth,
                startDay, startYear, 6, 30, startYear + 1);
    }

    private static Season rsv(final int startYear)
    {
        return new Season("SUPPORTED_SEASON.RSV_%d%d_SEASON".formatted(startYear, startYear + 1), RSV, true, 10, 1, startYear, 3,
                31, startYear + 1);
    }

    private static TargetSeasons track(final List<Season> seasons)
    {
        final TargetSeasons targetSeasons = new TargetSeasons(LocalDate.of(2026, 10, 26));
        seasons.forEach(targetSeasons::addTargetSeason);
        return targetSeasons;
    }

    @Test
    void contiguousSeasonsHaveNoOffSeasonAndForecastTheNextRecommendationStart()
    {
        final Season first = influenza(2014, 7, 1);
        final Season second = influenza(2015, 7, 1);
        second.setSeasonRecommendationStartDate(LocalDate.of(2015, 9, 1));
        final TargetSeasons seasons = track(List.of(influenzaDefault(), first, second));

        Assertions.assertEquals(LocalDate.of(2015, 6, 30), first.getFullySpecifiedSeasonOffSeasonEndDate());
        Assertions.assertEquals(LocalDate.of(2015, 9, 1), seasons.getNextSeasonRecommendationStartDate(first));
        Assertions.assertEquals(LocalDate.of(2015, 7, 1), seasons.getNextSeasonStartDate(first));
    }

    // ICE3-2227: the earliest date leaves an off-season at the next season's start, not its recommendation start
    @Test
    void nextSeasonStartIgnoresTheNextSeasonsRecommendationStart()
    {
        final Season first = influenza(2026, 7, 1);
        final Season second = influenza(2027, 8, 1);
        second.setSeasonRecommendationStartDate(LocalDate.of(2027, 9, 1));
        final TargetSeasons seasons = track(List.of(influenzaDefault(), first, second));

        Assertions.assertEquals(LocalDate.of(2027, 7, 31), first.getFullySpecifiedSeasonOffSeasonEndDate());
        Assertions.assertEquals(LocalDate.of(2027, 8, 1), seasons.getNextSeasonStartDate(first));
        Assertions.assertEquals(LocalDate.of(2027, 9, 1), seasons.getNextSeasonRecommendationStartDate(first));
    }

    @Test
    void offSeasonRunsToALaterStartingNextSeasonWithinAYear()
    {
        final Season projected =
                Season.constructFullySpecifiedSeasonFromDefaultSeasonAndDate(influenzaDefault(), LocalDate.of(2013, 11, 1));
        final Season firstExplicit = influenza(2014, 8, 1);
        final TargetSeasons seasons = track(List.of(influenzaDefault(), projected, firstExplicit));

        Assertions.assertEquals(LocalDate.of(2014, 7, 31), projected.getFullySpecifiedSeasonOffSeasonEndDate());
        Assertions.assertTrue(projected.dateIsApplicableToSeason(LocalDate.of(2014, 7, 15)));
        Assertions.assertEquals(LocalDate.of(2014, 8, 1), seasons.getNextSeasonRecommendationStartDate(projected));
    }

    @Test
    void offSeasonStopsAtTheDefaultBoundaryRatherThanBridgingUndefinedYears()
    {
        final Season projected =
                Season.constructFullySpecifiedSeasonFromDefaultSeasonAndDate(influenzaDefault(), LocalDate.of(2009, 11, 1));
        final Season firstExplicit = influenza(2012, 7, 1);
        final TargetSeasons seasons = track(List.of(influenzaDefault(), projected, firstExplicit));

        Assertions.assertEquals(LocalDate.of(2010, 6, 30), projected.getFullySpecifiedSeasonOffSeasonEndDate());
        Assertions.assertEquals(LocalDate.of(2010, 7, 1), seasons.getNextSeasonRecommendationStartDate(projected));
    }

    @Test
    void annualOffSeasonRunsUntilTheNextSeasonStarts()
    {
        final Season rsvDefault = new Season("SUPPORTED_SEASON.RSV_DEFAULT_SEASON", RSV, true, 10, 1, 3, 31);
        final Season first = rsv(2024);
        final Season second = rsv(2025);
        final TargetSeasons seasons = track(List.of(rsvDefault, first, second));

        Assertions.assertEquals(LocalDate.of(2025, 9, 30), first.getFullySpecifiedSeasonOffSeasonEndDate());
        Assertions.assertEquals(LocalDate.of(2025, 10, 1), seasons.getNextSeasonRecommendationStartDate(first));
        Assertions.assertEquals(LocalDate.of(2026, 9, 30), second.getFullySpecifiedSeasonOffSeasonEndDate());
        Assertions.assertEquals(LocalDate.of(2026, 10, 1), seasons.getNextSeasonRecommendationStartDate(second));
    }

    @Test
    void finalSupportedSeasonHasNoNextSeasonRecommendation()
    {
        final Season finalSeason = influenza(2099, 7, 1);
        final TargetSeasons seasons = track(List.of(influenzaDefault(), influenza(2098, 7, 1), finalSeason));

        Assertions.assertNull(seasons.getNextSeasonRecommendationStartDate(finalSeason));
        Assertions.assertNull(seasons.getNextSeasonStartDate(finalSeason));
    }
}
