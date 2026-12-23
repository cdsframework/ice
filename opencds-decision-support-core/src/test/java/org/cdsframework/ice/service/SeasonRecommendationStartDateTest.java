package org.cdsframework.ice.service;

import java.time.LocalDate;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SeasonRecommendationStartDateTest
{
    private static final LocalDate SEASON_START_DATE = LocalDate.of(2026, 8, 1);
    private static final LocalDate RECOMMENDATION_START_DATE = LocalDate.of(2026, 9, 1);

    private static Season season()
    {
        return new Season("Season", "VaccineGroup", true, 8, 1, 2026, 6, 30, 2027);
    }

    @Test
    void recommendationStartDateFallsBackToSeasonStartDate()
    {
        final Season season = season();

        Assertions.assertEquals(SEASON_START_DATE, season.getFullySpecifiedSeasonRecommendationStartDate());
    }

    @Test
    void explicitRecommendationStartDateIsReturnedAndCopied()
    {
        final Season season = season();
        season.setSeasonRecommendationStartDate(RECOMMENDATION_START_DATE);

        final Season copy = Season.constructDeepCopyOfSeasonObject(season);

        Assertions.assertEquals(RECOMMENDATION_START_DATE, season.getFullySpecifiedSeasonRecommendationStartDate());
        Assertions.assertEquals(RECOMMENDATION_START_DATE, copy.getSeasonRecommendationStartDate());
    }

    @Test
    void recommendationStartDateDoesNotChangeSeasonApplicability()
    {
        final Season season = season();
        season.setSeasonRecommendationStartDate(RECOMMENDATION_START_DATE);

        Assertions.assertTrue(season.dateIsApplicableToSeason(LocalDate.of(2026, 8, 15), false));
    }
}
