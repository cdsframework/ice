package org.cdsframework.ice.service;

import static org.mockito.Mockito.mock;

import java.time.LocalDate;

import org.cdsframework.cds.CdsConcept;
import org.cdsframework.ice.util.TimePeriod;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.opencds.vmr.v1_0.internal.Demographics;
import org.opencds.vmr.v1_0.internal.EvaluatedPerson;

class TargetSeriesRecommendationStartDateTest
{
    private static final LocalDate SEASON_START_DATE = LocalDate.of(2026, 8, 1);
    private static final LocalDate RECOMMENDATION_START_DATE = LocalDate.of(2026, 9, 1);

    private static Season season()
    {
        return new Season("Season", "VaccineGroup", true, 8, 1, 2026, 6, 30, 2027);
    }

    private static TargetSeries targetSeries()
    {
        return targetSeries(new SeriesRules("Series", new CdsConcept("VaccineGroup")));
    }

    private static TargetSeries targetSeries(final SeriesRules seriesRules)
    {
        final Demographics demographics = new Demographics();
        demographics.setBirthTime(LocalDate.of(2000, 1, 1));
        final EvaluatedPerson person = new EvaluatedPerson();
        person.setDemographics(demographics);
        return new TargetSeries(seriesRules, mock(Schedule.class), person);
    }

    @Test
    void explicitRecommendationStartDateConstrainsOnlyTheFinalRecommendationDate()
    {
        final TargetSeries targetSeries = targetSeries();
        final Season season = season();
        season.setSeasonRecommendationStartDate(RECOMMENDATION_START_DATE);
        targetSeries.setTargetSeason(season);

        targetSeries.setFinalEarliestDate(SEASON_START_DATE);
        targetSeries.setFinalRecommendationDate(SEASON_START_DATE);

        Assertions.assertEquals(SEASON_START_DATE, targetSeries.getFinalEarliestDate());
        Assertions.assertEquals(RECOMMENDATION_START_DATE, targetSeries.getFinalRecommendationDate());
    }

    @ParameterizedTest
    @CsvSource({ "2026-08-01,2026-08-15,2026-09-01", "2026-08-01,2026-09-15,2026-09-15", "2026-10-01,2026-09-15,2026-10-01" })
    void finalizationKeepsOverdueDateOnOrAfterEffectiveRecommendationDate(final LocalDate earliestDate,
            final LocalDate latestRecommendationDate, final LocalDate expectedOverdueDate)
    {
        final TargetSeries targetSeries = targetSeries();
        final Season season = season();
        season.setSeasonRecommendationStartDate(RECOMMENDATION_START_DATE);
        targetSeries.setTargetSeason(season);

        final Recommendation recommendation = new Recommendation(targetSeries);
        recommendation.setRecommendationStatus(RecommendationStatus.RECOMMENDED);
        recommendation.setEarliestDate(earliestDate);
        recommendation.setRecommendationDate(SEASON_START_DATE);
        recommendation.setLatestRecommendationDate(latestRecommendationDate);
        targetSeries.addInterimRecommendationForConsideration(recommendation, SEASON_START_DATE);

        targetSeries.finalizeRecommendationsForForecasting();

        final LocalDate expectedRecommendationDate =
                earliestDate.isAfter(RECOMMENDATION_START_DATE) ? earliestDate : RECOMMENDATION_START_DATE;
        Assertions.assertEquals(earliestDate, targetSeries.getFinalEarliestDate());
        Assertions.assertEquals(expectedRecommendationDate, targetSeries.getFinalRecommendationDate());
        Assertions.assertEquals(expectedOverdueDate, targetSeries.getFinalOverdueDate());
    }

    // Without a season, the overdue date must follow a recommendation date that the earliest date moved later.
    @Test
    void finalizationKeepsOverdueDateOnOrAfterARecommendationDateRaisedByTheEarliestDate()
    {
        final TargetSeries targetSeries = targetSeries();
        final Recommendation recommendation = new Recommendation(targetSeries);
        recommendation.setRecommendationStatus(RecommendationStatus.RECOMMENDED);
        recommendation.setEarliestDate(LocalDate.of(2026, 10, 1));
        recommendation.setRecommendationDate(LocalDate.of(2026, 8, 1));
        recommendation.setLatestRecommendationDate(LocalDate.of(2026, 9, 15));
        targetSeries.addInterimRecommendationForConsideration(recommendation, SEASON_START_DATE);

        targetSeries.finalizeRecommendationsForForecasting();

        Assertions.assertEquals(LocalDate.of(2026, 10, 1), targetSeries.getFinalEarliestDate());
        Assertions.assertEquals(LocalDate.of(2026, 10, 1), targetSeries.getFinalRecommendationDate());
        Assertions.assertEquals(LocalDate.of(2026, 10, 1), targetSeries.getFinalOverdueDate());
    }

    @Test
    void seasonWithoutExplicitRecommendationStartDatePreservesFinalForecastDates()
    {
        final TargetSeries targetSeries = targetSeries();
        targetSeries.setTargetSeason(season());
        final LocalDate forecastDate = SEASON_START_DATE.minusDays(1);

        targetSeries.setFinalEarliestDate(forecastDate);
        targetSeries.setFinalRecommendationDate(forecastDate);

        Assertions.assertEquals(forecastDate, targetSeries.getFinalEarliestDate());
        Assertions.assertEquals(forecastDate, targetSeries.getFinalRecommendationDate());
    }

    @Test
    void recommendationStatusBecomesFutureBeforeRecommendationStartDate()
    {
        final TargetSeries targetSeries = targetSeries();
        final Season season = season();
        season.setSeasonRecommendationStartDate(RECOMMENDATION_START_DATE);
        targetSeries.setTargetSeason(season);
        targetSeries.setRecommendationStatus(RecommendationStatus.RECOMMENDED);
        targetSeries.setFinalRecommendationDate(SEASON_START_DATE);

        targetSeries.adjustRecommendationStatusAndReasonByEvalTime(LocalDate.of(2026, 8, 15));

        Assertions.assertEquals(RecommendationStatus.RECOMMENDED_IN_FUTURE, targetSeries.getRecommendationStatus());
        Assertions.assertEquals(RECOMMENDATION_START_DATE, targetSeries.getFinalRecommendationDate());
    }

    @Test
    void ageBasedRecommendationUsesRecommendationStartDate()
    {
        final SeriesRules seriesRules = new SeriesRules("Series", new CdsConcept("VaccineGroup"));
        final DoseRule doseRule = new DoseRule(seriesRules);
        doseRule.setDoseNumber(1);
        doseRule.setEarliestRecommendedAge(new TimePeriod("0d"));
        seriesRules.addSeriesDoseRule(doseRule);
        final TargetSeries targetSeries = targetSeries(seriesRules);
        final Season season = season();
        season.setSeasonRecommendationStartDate(RECOMMENDATION_START_DATE);
        targetSeries.setTargetSeason(season);

        targetSeries.recommendNextShotBasedOnEarliestRecommendedAgeRule(LocalDate.of(2000, 1, 1), LocalDate.of(2026, 8, 15));
        targetSeries.finalizeRecommendationsForForecasting();

        Assertions.assertEquals(RECOMMENDATION_START_DATE, targetSeries.getFinalRecommendationDate());
        Assertions.assertEquals(RecommendationStatus.RECOMMENDED_IN_FUTURE, targetSeries.getRecommendationStatus());
    }

    // ICE3-2227: the earliest date can be as early as the season start, while the recommended date waits for the recommendation start
    @Test
    void ageBasedEarliestDateUsesSeasonStartDate()
    {
        final SeriesRules seriesRules = new SeriesRules("Series", new CdsConcept("VaccineGroup"));
        final DoseRule doseRule = new DoseRule(seriesRules);
        doseRule.setDoseNumber(1);
        doseRule.setMinimumAge(new TimePeriod("0d"));
        doseRule.setEarliestRecommendedAge(new TimePeriod("0d"));
        seriesRules.addSeriesDoseRule(doseRule);
        final TargetSeries targetSeries = targetSeries(seriesRules);
        final Season season = season();
        season.setSeasonRecommendationStartDate(RECOMMENDATION_START_DATE);
        targetSeries.setTargetSeason(season);

        final LocalDate evaluationDate = LocalDate.of(2026, 8, 15);
        targetSeries.recommendNextShotBasedOnEarliestAgeRule(LocalDate.of(2000, 1, 1), evaluationDate);
        targetSeries.recommendNextShotBasedOnEarliestRecommendedAgeRule(LocalDate.of(2000, 1, 1), evaluationDate);
        targetSeries.finalizeRecommendationsForForecasting();

        Assertions.assertEquals(SEASON_START_DATE, targetSeries.getFinalEarliestDate());
        Assertions.assertEquals(RECOMMENDATION_START_DATE, targetSeries.getFinalRecommendationDate());
    }
}
