package org.cdsframework.ice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.cdsframework.fhir.CodeableConcept;
import org.cdsframework.fhir.Coding;
import org.cdsframework.fhir.Extension;
import org.cdsframework.fhir.Meta;
import org.cdsframework.fhir.PlanDefinition;
import org.cdsframework.ice.supportingdata.BaseDataEvaluationReason;
import org.cdsframework.ice.supportingdata.DoseInterval;
import org.cdsframework.ice.util.TimePeriod;
import org.cdsframework.ice.util.TimePeriod.DurationType;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class DoseRuleNonSequentialIntervalTest
{
    private static final String DOSE_INTERVAL_CONSTRAINT_URL =
            "https://terminology.cdsframework.org/ice/StructureDefinition/ice-dose-interval-constraint";

    private static DoseRule doseRule(final int doseNumber, final DoseRule.DoseRuleInterval... intervals)
    {
        return DoseRule.builder().doseNumber(doseNumber).doseRuleIntervals(new ArrayList<>(List.of(intervals))).build();
    }

    private static DoseRule.DoseRuleInterval interval(final int fromDoseNumber, final int toDoseNumber,
            final String absoluteMinimumInterval)
    {
        return DoseRule.DoseRuleInterval.builder()
                .fromDoseNumber(fromDoseNumber)
                .toDoseNumber(toDoseNumber)
                .absoluteMinimumInterval(new TimePeriod(absoluteMinimumInterval))
                .build();
    }

    private static Extension intervalConstraint(final String absoluteMinimumInterval)
    {
        return Extension.builder()
                .url(DOSE_INTERVAL_CONSTRAINT_URL)
                .extension(Extension.builder().url("absoluteMinimumInterval").valueString(absoluteMinimumInterval).build())
                .build();
    }

    private static CodeableConcept concept(final String system, final String code)
    {
        return CodeableConcept.builder().coding(Coding.builder().system(system).code(code).display(code).build()).build();
    }

    private static Extension doseVaccine()
    {
        return Extension.builder()
                .url("https://terminology.cdsframework.org/ice/StructureDefinition/ice-dose-vaccine")
                .extension(Extension.builder()
                        .url("vaccine")
                        .valueCodeableConcept(concept("urn:oid:2.16.840.1.113883.12.292", "165"))
                        .build())
                .build();
    }

    @Test
    void parserRetainsMultipleFromDosesToSameDose()
    {
        final PlanDefinition.Action doseThree = PlanDefinition.Action.builder()
                .id("dose-3")
                .extension(doseVaccine())
                .relatedAction(PlanDefinition.RelatedAction.builder()
                        .actionId("dose-1")
                        .targetId("dose-3")
                        .extension(intervalConstraint("6m"))
                        .build())
                .relatedAction(PlanDefinition.RelatedAction.builder()
                        .actionId("dose-2")
                        .targetId("dose-3")
                        .extension(intervalConstraint("5m"))
                        .build())
                .build();

        final PlanDefinition definition = PlanDefinition.builder()
                .meta(Meta.builder().profile(PlanDefinitionSeriesDataConsumer.SERIES_PLAN_DEFINITION_PROFILE_URL).build())
                .extension(Extension.builder()
                        .url(PlanDefinitionSeriesDataConsumer.SERIES_METADATA_EXTENSION_URL)
                        .extension(Extension.builder().url("numberOfDosesInSeries").valueInteger(3).build())
                        .extension(Extension.builder()
                                .url("series")
                                .valueCodeableConcept(concept("urn:oid:2.16.840.1.113883.3.795.12.100.10", "TEST_SERIES"))
                                .build())
                        .extension(Extension.builder()
                                .url("vaccineGroup")
                                .valueCodeableConcept(concept("urn:oid:2.16.840.1.113883.3.795.12.100.1", "HPV"))
                                .build())
                        .build())
                .action(PlanDefinition.Action.builder().id("dose-1").extension(doseVaccine()).build())
                .action(PlanDefinition.Action.builder().id("dose-2").extension(doseVaccine()).build())
                .action(doseThree)
                .build();
        final List<DoseInterval> parsedIntervals =
                PlanDefinitionSeriesDataConsumer.toSeriesDataMap(Map.of("TEST_SERIES", definition))
                        .get("TEST_SERIES")
                        .doseIntervals();

        assertEquals(2, parsedIntervals.size());
        assertEquals(1, parsedIntervals.stream()
                .filter(interval -> interval.fromDoseNumber() == 1 && interval.toDoseNumber() == 3)
                .count());
        assertEquals(1, parsedIntervals.stream()
                .filter(interval -> interval.fromDoseNumber() == 2 && interval.toDoseNumber() == 3)
                .count());
    }

    @Test
    void retainsAndQueriesDistinctNonSequentialPairs()
    {
        final DoseRule.DoseRuleInterval doseOneToThree = DoseRule.DoseRuleInterval.builder()
                .fromDoseNumber(1)
                .toDoseNumber(3)
                .absoluteMinimumInterval(new TimePeriod("6m"))
                .build();
        final DoseRule.DoseRuleInterval doseTwoToThree = DoseRule.DoseRuleInterval.builder()
                .fromDoseNumber(2)
                .toDoseNumber(3)
                .absoluteMinimumInterval(new TimePeriod("5m"))
                .build();

        final DoseRule doseRule =
                DoseRule.builder().doseNumber(1).doseRuleIntervals(List.of(doseOneToThree, doseTwoToThree)).build();

        assertEquals(2, doseRule.getDoseRuleIntervals().size());
        assertEquals("6m", doseRule.getAbsoluteMinimumInterval(1, 3).getTimePeriodStringRepresentation());
        assertEquals("5m", doseRule.getAbsoluteMinimumInterval(2, 3).getTimePeriodStringRepresentation());
    }

    @Test
    void pairAwareLookupSupportsAllIntervalTypes()
    {
        final DoseRule doseRule = DoseRule.builder()
                .doseNumber(1)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .minimumInterval(new TimePeriod("5m"))
                        .earliestRecommendedInterval(new TimePeriod("6m"))
                        .latestRecommendedInterval(new TimePeriod("7m"))
                        .build()))
                .build();

        assertEquals("5m", doseRule.getMinimumInterval(1, 3).getTimePeriodStringRepresentation());
        assertEquals("6m", doseRule.getEarliestRecommendedInterval(1, 3).getTimePeriodStringRepresentation());
        assertEquals("7m", doseRule.getLatestRecommendedInterval(1, 3).getTimePeriodStringRepresentation());
    }

    @Test
    void pairAwareLookupSupportsIntervalTypesSplitAcrossEntries()
    {
        final DoseRule doseRule = DoseRule.builder()
                .doseNumber(1)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .absoluteMinimumInterval(new TimePeriod("5m-4d"))
                        .build(), DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .earliestRecommendedInterval(new TimePeriod("6m"))
                        .build()))
                .build();

        assertEquals("5m-4d", doseRule.getAbsoluteMinimumInterval(1, 3).getTimePeriodStringRepresentation());
        assertEquals("6m", doseRule.getEarliestRecommendedInterval(1, 3).getTimePeriodStringRepresentation());
    }

    @Test
    void pairAwareLatestIntervalOverridePreservesOtherPairsAndIntervalTypes()
    {
        final DoseRule doseRule = DoseRule.builder()
                .doseNumber(1)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(2)
                        .latestRecommendedInterval(new TimePeriod("13m+4w"))
                        .build(), DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .minimumInterval(new TimePeriod("5m"))
                        .earliestRecommendedInterval(new TimePeriod("6m"))
                        .latestRecommendedInterval(new TimePeriod("13m+4w"))
                        .build(), DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .latestRecommendedInterval(new TimePeriod("14m"))
                        .build()))
                .build();

        doseRule.setLatestRecommendedInterval(1, 3, new TimePeriod("7m+4w"));

        assertEquals("13m+4w", doseRule.getLatestRecommendedInterval(1, 2).getTimePeriodStringRepresentation());
        assertEquals(List.of("7m+4w", "7m+4w"),
                doseRule.getLatestRecommendedIntervals(1, 3).stream().map(TimePeriod::getTimePeriodStringRepresentation).toList());
        assertEquals("5m", doseRule.getMinimumInterval(1, 3).getTimePeriodStringRepresentation());
        assertEquals("6m", doseRule.getEarliestRecommendedInterval(1, 3).getTimePeriodStringRepresentation());
    }

    @Test
    void pairAwareLookupRetainsEveryIntervalOfTheSameType()
    {
        final DoseRule doseRule = DoseRule.builder()
                .doseNumber(1)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .absoluteMinimumInterval(new TimePeriod("5m-4d"))
                        .minimumInterval(new TimePeriod("5m"))
                        .build(), DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .absoluteMinimumInterval(new TimePeriod("6m-4d"))
                        .minimumInterval(new TimePeriod("6m"))
                        .build()))
                .build();

        assertEquals(List.of("5m-4d", "6m-4d"),
                doseRule.getAbsoluteMinimumIntervals(1, 3).stream().map(TimePeriod::getTimePeriodStringRepresentation).toList());
        assertEquals(List.of("5m", "6m"),
                doseRule.getMinimumIntervals(1, 3).stream().map(TimePeriod::getTimePeriodStringRepresentation).toList());
    }

    @Test
    void dynamicallySetAbsoluteIntervalIsDiscoverableByPair()
    {
        final DoseRule doseRule = DoseRule.builder().doseNumber(2).doseRuleIntervals(new ArrayList<>()).build();

        doseRule.setAbsoluteMinimumInterval(new TimePeriod("20d"));

        assertEquals("20d", doseRule.getAbsoluteMinimumInterval(2, 3).getTimePeriodStringRepresentation());
    }

    @Test
    void builderOwnsMutableIntervalStorageAndReplacementSupportsAliasing()
    {
        final List<DoseRule.DoseRuleInterval> input = List.of(interval(1, 2, "24d"));
        final DoseRule rule = DoseRule.builder().doseNumber(1).doseRuleIntervals(input).build();

        rule.setLatestRecommendedInterval(1, 3, new TimePeriod("6m"));
        rule.setDoseRuleIntervals(rule.getDoseRuleIntervals());

        assertEquals(1, input.size());
        assertEquals(2, rule.getDoseRuleIntervals().size());
        assertEquals("6m", rule.getLatestRecommendedInterval(1, 3).getTimePeriodStringRepresentation());
        rule.setDoseRuleIntervals(List.of(interval(1, 2, "28d")));
        assertEquals("28d", rule.getAbsoluteMinimumInterval().getTimePeriodStringRepresentation());
    }

    @Test
    void renumberingPreservesAdjacentAndNonSequentialIntervals()
    {
        final DoseRule rule = DoseRule.builder().build();
        rule.setMinimumInterval(new TimePeriod("28d"));
        rule.setLatestRecommendedInterval(0, 3, new TimePeriod("6m"));

        rule.setDoseNumber(1);

        assertEquals("28d", rule.getMinimumInterval().getTimePeriodStringRepresentation());
        assertEquals("28d", rule.getMinimumInterval(1, 2).getTimePeriodStringRepresentation());
        assertEquals("6m", rule.getLatestRecommendedInterval(1, 4).getTimePeriodStringRepresentation());
        assertNull(rule.getMinimumInterval(0, 1));
        rule.setDoseNumber(1);
        assertEquals("6m", rule.getLatestRecommendedInterval(1, 4).getTimePeriodStringRepresentation());
    }

    @Test
    void scalarGettersRejectConflictingValuesAndAcceptRepeatedIdenticalValues()
    {
        final DoseRule rule = doseRule(1, interval(1, 2, "24d"), interval(1, 2, "28d"));

        assertThrows(IllegalStateException.class, rule::getAbsoluteMinimumInterval);
        assertThrows(IllegalStateException.class, () -> rule.getAbsoluteMinimumInterval(1, 2));
        assertEquals(2, rule.getAbsoluteMinimumIntervals(1, 2).size());
        rule.setDoseRuleIntervals(List.of(interval(1, 2, "24d"), DoseRule.DoseRuleInterval.builder()
                .fromDoseNumber(1)
                .toDoseNumber(2)
                .absoluteMinimumInterval(new TimePeriod(24, DurationType.DAYS))
                .build()));
        assertEquals("24d", rule.getAbsoluteMinimumInterval().getTimePeriodStringRepresentation());
    }

    @Test
    void seriesConversionRetainsAllIntervalsCrossingIntoConvertedDoses()
    {
        final List<DoseRule> destinationRules =
                List.of(doseRule(1, interval(1, 2, "24d"), interval(1, 3, "108d")), doseRule(2, interval(2, 3, "52d")),
                        doseRule(3));
        final List<DoseRule> sourceRules = List.of(doseRule(1, interval(1, 2, "20d"), interval(1, 4, "108d")),
                doseRule(2, interval(2, 3, "40d"), interval(2, 4, "52d")), doseRule(3, interval(3, 4, "24d")), doseRule(4));

        TargetSeries.mergeDoseIntervalsForSeriesConversion(destinationRules, sourceRules, 4, true);

        assertEquals("24d", destinationRules.getFirst().getAbsoluteMinimumInterval(1, 2).getTimePeriodStringRepresentation());
        assertEquals("108d", destinationRules.getFirst().getAbsoluteMinimumInterval(1, 3).getTimePeriodStringRepresentation());
        assertEquals("108d", destinationRules.getFirst().getAbsoluteMinimumInterval(1, 4).getTimePeriodStringRepresentation());
        assertEquals("52d", destinationRules.get(1).getAbsoluteMinimumInterval(2, 3).getTimePeriodStringRepresentation());
        assertEquals("52d", destinationRules.get(1).getAbsoluteMinimumInterval(2, 4).getTimePeriodStringRepresentation());
        assertEquals("24d", destinationRules.get(2).getAbsoluteMinimumInterval(3, 4).getTimePeriodStringRepresentation());
    }

    @Test
    void seriesConversionWithoutSwitchToAdjacentIntervalKeepsOnlyRetainedAdjacentInterval()
    {
        final List<DoseRule> destinationRules =
                List.of(doseRule(1, interval(1, 2, "24d"), interval(1, 3, "6m-4d")), doseRule(2, interval(2, 3, "52d")),
                        doseRule(3));
        final List<DoseRule> sourceRules =
                List.of(doseRule(1, interval(1, 2, "20d")), doseRule(2, interval(2, 3, "40d")), doseRule(3));

        TargetSeries.mergeDoseIntervalsForSeriesConversion(destinationRules, sourceRules, 3, false);

        assertEquals("24d", destinationRules.getFirst().getAbsoluteMinimumInterval(1, 2).getTimePeriodStringRepresentation());
        assertNull(destinationRules.getFirst().getAbsoluteMinimumInterval(1, 3));
        assertEquals("52d", destinationRules.get(1).getAbsoluteMinimumInterval(2, 3).getTimePeriodStringRepresentation());
    }

    @Test
    void prefersDirectNonSequentialPairToAdjacentFallback()
    {
        final DoseRule directDoseRule = DoseRule.builder()
                .doseNumber(1)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .absoluteMinimumInterval(new TimePeriod("20d"))
                        .build()))
                .build();
        final DoseRule adjacentDoseRule = DoseRule.builder()
                .doseNumber(2)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(2)
                        .toDoseNumber(3)
                        .absoluteMinimumInterval(new TimePeriod("5d"))
                        .build()))
                .build();
        final TargetSeries targetSeries = mock(TargetSeries.class, CALLS_REAL_METHODS);
        final TargetDose previousDose = mock(TargetDose.class);
        final TargetDose currentDose = mock(TargetDose.class);

        doReturn(false).when(targetSeries).isSeriesComplete();
        when(targetSeries.obtainDoseRuleForSeriesByDoseNumber(1)).thenReturn(directDoseRule);
        when(targetSeries.obtainDoseRuleForSeriesByDoseNumber(2)).thenReturn(adjacentDoseRule);
        when(previousDose.getDoseNumberInSeries()).thenReturn(1);
        when(previousDose.getIsValid()).thenReturn(true);
        when(currentDose.getDoseNumberInSeries()).thenReturn(3);
        when(previousDose.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 1));
        when(currentDose.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 10));
        when(currentDose.containsInvalidReason(anyString())).thenReturn(false);

        targetSeries.evaluateVaccineGroupMinimumIntervalAndRecordReason(currentDose, previousDose);

        verify(currentDose).addInvalidReason(
                BaseDataEvaluationReason._BELOW_MINIMUM_INTERVAL_EVALUATION_REASON.getCdsListItemName());
    }

    @Test
    void evaluatesEveryAbsoluteMinimumIntervalForTheSameDosePair()
    {
        final DoseRule doseRule = DoseRule.builder()
                .doseNumber(1)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .absoluteMinimumInterval(new TimePeriod("5d"))
                        .build(), DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .absoluteMinimumInterval(new TimePeriod("20d"))
                        .build()))
                .build();
        final TargetSeries targetSeries = mock(TargetSeries.class, CALLS_REAL_METHODS);
        final TargetDose previousDose = mock(TargetDose.class);
        final TargetDose currentDose = mock(TargetDose.class);

        doReturn(false).when(targetSeries).isSeriesComplete();
        when(targetSeries.obtainDoseRuleForSeriesByDoseNumber(1)).thenReturn(doseRule);
        when(previousDose.getDoseNumberInSeries()).thenReturn(1);
        when(currentDose.getDoseNumberInSeries()).thenReturn(3);
        when(previousDose.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 1));
        when(currentDose.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 11));
        when(currentDose.containsInvalidReason(anyString())).thenReturn(false);

        targetSeries.evaluateVaccineGroupMinimumIntervalAndRecordReason(currentDose, previousDose);

        verify(currentDose).addInvalidReason(
                BaseDataEvaluationReason._BELOW_MINIMUM_INTERVAL_EVALUATION_REASON.getCdsListItemName());
    }

    @Test
    void preservesAdjacentFallbackWithoutDirectPairInterval()
    {
        final DoseRule adjacentDoseRule = DoseRule.builder()
                .doseNumber(2)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(2)
                        .toDoseNumber(3)
                        .absoluteMinimumInterval(new TimePeriod("5d"))
                        .build()))
                .build();
        final TargetSeries targetSeries = mock(TargetSeries.class, CALLS_REAL_METHODS);
        final TargetDose previousDose = mock(TargetDose.class);
        final TargetDose currentDose = mock(TargetDose.class);

        doReturn(false).when(targetSeries).isSeriesComplete();
        when(targetSeries.obtainDoseRuleForSeriesByDoseNumber(1)).thenReturn(null);
        when(targetSeries.obtainDoseRuleForSeriesByDoseNumber(2)).thenReturn(adjacentDoseRule);
        when(previousDose.getDoseNumberInSeries()).thenReturn(1);
        when(currentDose.getDoseNumberInSeries()).thenReturn(3);
        when(previousDose.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 1));
        when(currentDose.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 4));
        when(currentDose.containsInvalidReason(anyString())).thenReturn(false);

        targetSeries.evaluateVaccineGroupMinimumIntervalAndRecordReason(currentDose, previousDose);

        verify(currentDose).addInvalidReason(
                BaseDataEvaluationReason._BELOW_MINIMUM_INTERVAL_EVALUATION_REASON.getCdsListItemName());
    }

    @Test
    void preservesPriorIntervalHandlingForEqualDoseNumbers()
    {
        final DoseRule doseRule = DoseRule.builder()
                .doseNumber(1)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(2)
                        .absoluteMinimumInterval(new TimePeriod("20d"))
                        .build()))
                .build();
        final TargetSeries targetSeries = mock(TargetSeries.class, CALLS_REAL_METHODS);
        final TargetDose previousDose = mock(TargetDose.class);
        final TargetDose currentDose = mock(TargetDose.class);

        doReturn(false).when(targetSeries).isSeriesComplete();
        when(targetSeries.obtainDoseRuleForSeriesByDoseNumber(1)).thenReturn(doseRule);
        when(previousDose.getDoseNumberInSeries()).thenReturn(1);
        when(currentDose.getDoseNumberInSeries()).thenReturn(1);
        when(previousDose.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 1));
        when(currentDose.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 10));
        when(currentDose.containsInvalidReason(anyString())).thenReturn(false);

        targetSeries.evaluateVaccineGroupMinimumIntervalAndRecordReason(currentDose, previousDose);

        verify(currentDose).addInvalidReason(
                BaseDataEvaluationReason._BELOW_MINIMUM_INTERVAL_EVALUATION_REASON.getCdsListItemName());
    }

    @Test
    void preservesRepeatInvalidTargetDoseWithNonAdjacentConstraint()
    {
        final DoseRule doseRule = DoseRule.builder()
                .doseNumber(1)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(2)
                        .absoluteMinimumInterval(new TimePeriod("20d"))
                        .build(), DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .absoluteMinimumInterval(new TimePeriod("30d"))
                        .build()))
                .build();
        final TargetSeries targetSeries = mock(TargetSeries.class, CALLS_REAL_METHODS);
        final TargetDose previousDose = mock(TargetDose.class);
        final TargetDose currentDose = mock(TargetDose.class);

        doReturn(false).when(targetSeries).isSeriesComplete();
        when(targetSeries.obtainDoseRuleForSeriesByDoseNumber(1)).thenReturn(doseRule);
        when(previousDose.getDoseNumberInSeries()).thenReturn(2);
        when(currentDose.getDoseNumberInSeries()).thenReturn(2);
        when(previousDose.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 1));
        when(currentDose.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 10));
        when(currentDose.containsInvalidReason(anyString())).thenReturn(false);

        targetSeries.evaluateVaccineGroupMinimumIntervalAndRecordReason(currentDose, previousDose);

        verify(currentDose).addInvalidReason(
                BaseDataEvaluationReason._BELOW_MINIMUM_INTERVAL_EVALUATION_REASON.getCdsListItemName());
    }

    @Test
    void excludesInvalidLegacyAnchorWithNonAdjacentRecommendationConstraint()
    {
        final DoseRule doseOneRule = DoseRule.builder()
                .doseNumber(1)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .latestRecommendedInterval(new TimePeriod("30d"))
                        .build()))
                .build();
        final DoseRule doseTwoRule = DoseRule.builder()
                .doseNumber(2)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(2)
                        .toDoseNumber(3)
                        .latestRecommendedInterval(new TimePeriod("3d"))
                        .build()))
                .build();
        final SeriesRules seriesRules = mock(SeriesRules.class);
        final TargetSeries targetSeries = mock(TargetSeries.class, CALLS_REAL_METHODS);
        final TargetDose doseOne = mock(TargetDose.class);
        final TargetDose priorDoseTwo = mock(TargetDose.class);
        final TargetDose repeatInvalidDoseTwo = mock(TargetDose.class);

        when(seriesRules.getNumberOfDosesInSeries()).thenReturn(3);
        when(seriesRules.isRecurringDosesOccurAfterSeriesComplete()).thenReturn(false);
        doReturn(seriesRules).when(targetSeries).getSeriesRules();
        doReturn(2).when(targetSeries).determineEffectiveNumberOfDosesInSeries();
        doReturn(3).when(targetSeries).determineDoseNumberInSeries(repeatInvalidDoseTwo);
        when(targetSeries.obtainDoseRuleForSeriesByDoseNumber(1)).thenReturn(doseOneRule);
        when(targetSeries.obtainDoseRuleForSeriesByDoseNumber(2)).thenReturn(doseTwoRule);

        when(doseOne.getDoseNumberInSeries()).thenReturn(1);
        when(priorDoseTwo.getDoseNumberInSeries()).thenReturn(2);
        when(repeatInvalidDoseTwo.getDoseNumberInSeries()).thenReturn(2);
        when(doseOne.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 1));
        when(priorDoseTwo.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 5));
        when(repeatInvalidDoseTwo.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 10));
        when(doseOne.isShotIgnored()).thenReturn(false);
        when(doseOne.getIsValid()).thenReturn(true);
        when(priorDoseTwo.isShotIgnored()).thenReturn(false);
        when(repeatInvalidDoseTwo.isShotIgnored()).thenReturn(false);
        when(repeatInvalidDoseTwo.getStatus()).thenReturn(DoseStatus.INVALID);

        final TreeSet<TargetDose> targetDoses = new TreeSet<>(Comparator.comparing(TargetDose::getAdministrationDate));
        targetDoses.add(doseOne);
        targetDoses.add(priorDoseTwo);
        targetDoses.add(repeatInvalidDoseTwo);
        ReflectionTestUtils.setField(targetSeries, "targetDoses", targetDoses);
        ReflectionTestUtils.setField(targetSeries, "seriesRules", seriesRules);
        ReflectionTestUtils.setField(targetSeries, "interimRecommendationsScheduleLatestRecommendedInterval",
                new ArrayList<Recommendation>());

        targetSeries.recommendNextShotBasedOnLatestRecommendedIntervalRule(LocalDate.of(2026, 1, 20));

        final List<Recommendation> recommendations = targetSeries.getInterimRecommendationsScheduleLatestRecommendedInterval();
        assertEquals(LocalDate.of(2026, 1, 30), recommendations.getFirst().getLatestRecommendationDate());
    }

    @Test
    void includesInvalidLegacyAnchorForEarliestRecommendedConstraint()
    {
        final DoseRule doseOneRule = DoseRule.builder()
                .doseNumber(1)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(1)
                        .toDoseNumber(3)
                        .earliestRecommendedInterval(new TimePeriod("20d"))
                        .build()))
                .build();
        final DoseRule doseTwoRule = DoseRule.builder()
                .doseNumber(2)
                .doseRuleIntervals(List.of(DoseRule.DoseRuleInterval.builder()
                        .fromDoseNumber(2)
                        .toDoseNumber(3)
                        .earliestRecommendedInterval(new TimePeriod("30d"))
                        .build()))
                .build();
        final SeriesRules seriesRules = mock(SeriesRules.class);
        final TargetSeries targetSeries = mock(TargetSeries.class, CALLS_REAL_METHODS);
        final TargetDose doseOne = mock(TargetDose.class);
        final TargetDose priorDoseTwo = mock(TargetDose.class);
        final TargetDose repeatInvalidDoseTwo = mock(TargetDose.class);

        when(seriesRules.getNumberOfDosesInSeries()).thenReturn(3);
        when(seriesRules.isRecurringDosesOccurAfterSeriesComplete()).thenReturn(false);
        doReturn(seriesRules).when(targetSeries).getSeriesRules();
        doReturn(2).when(targetSeries).determineEffectiveNumberOfDosesInSeries();
        doReturn(3).when(targetSeries).determineDoseNumberInSeries(repeatInvalidDoseTwo);
        when(targetSeries.obtainDoseRuleForSeriesByDoseNumber(1)).thenReturn(doseOneRule);
        when(targetSeries.obtainDoseRuleForSeriesByDoseNumber(2)).thenReturn(doseTwoRule);

        when(doseOne.getDoseNumberInSeries()).thenReturn(1);
        when(priorDoseTwo.getDoseNumberInSeries()).thenReturn(2);
        when(repeatInvalidDoseTwo.getDoseNumberInSeries()).thenReturn(2);
        when(doseOne.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 1));
        when(priorDoseTwo.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 5));
        when(repeatInvalidDoseTwo.getAdministrationDate()).thenReturn(LocalDate.of(2026, 1, 10));
        when(doseOne.isShotIgnored()).thenReturn(false);
        when(doseOne.getIsValid()).thenReturn(true);
        when(priorDoseTwo.isShotIgnored()).thenReturn(false);
        when(repeatInvalidDoseTwo.isShotIgnored()).thenReturn(false);
        when(repeatInvalidDoseTwo.getStatus()).thenReturn(DoseStatus.INVALID);

        final TreeSet<TargetDose> targetDoses = new TreeSet<>(Comparator.comparing(TargetDose::getAdministrationDate));
        targetDoses.add(doseOne);
        targetDoses.add(priorDoseTwo);
        targetDoses.add(repeatInvalidDoseTwo);
        ReflectionTestUtils.setField(targetSeries, "targetDoses", targetDoses);
        ReflectionTestUtils.setField(targetSeries, "seriesRules", seriesRules);
        ReflectionTestUtils.setField(targetSeries, "interimRecommendationsScheduleEarliestRecommendedInterval",
                new ArrayList<Recommendation>());

        targetSeries.recommendNextShotBasedOnEarliestRecommendedIntervalRule(LocalDate.of(2026, 1, 20));

        final List<Recommendation> recommendations = targetSeries.getInterimRecommendationsScheduleEarliestRecommendedInterval();
        assertEquals(LocalDate.of(2026, 2, 9), recommendations.getFirst().getRecommendationDate());
    }

    @Test
    void aggregatesIntervalDatesAccordingToRecommendationPolicy()
    {
        final List<LocalDate> intervalDates = List.of(LocalDate.of(2026, 1, 10), LocalDate.of(2026, 2, 10));

        assertEquals(LocalDate.of(2026, 2, 10),
                TargetSeries.combineIntervalDatesForRecommendation(intervalDates, Recommendation.RecommendationDateType.EARLIEST));
        assertEquals(LocalDate.of(2026, 2, 10), TargetSeries.combineIntervalDatesForRecommendation(intervalDates,
                Recommendation.RecommendationDateType.EARLIEST_RECOMMENDED));
        assertEquals(LocalDate.of(2026, 1, 10), TargetSeries.combineIntervalDatesForRecommendation(intervalDates,
                Recommendation.RecommendationDateType.LATEST_RECOMMENDED));
    }
}
