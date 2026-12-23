package org.opencds.vmr.v1_0.mappings.mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.opencds.common.exceptions.DataFormatException;
import org.opencds.common.exceptions.ImproperUsageException;
import org.opencds.common.exceptions.InvalidDataException;
import org.opencds.vmr.v1_0.internal.SubstanceAdministrationEvent;
import org.opencds.vmr.v1_0.internal.datatypes.IVLDate;
import org.opencds.vmr.v1_0.mappings.in.FactLists;
import org.opencds.vmr.v1_0.mappings.out.structures.OrganizedResults;
import org.opencds.vmr.v1_0.schema.EvaluatedPerson;
import org.opencds.vmr.v1_0.schema.II;
import org.opencds.vmr.v1_0.schema.IVLTS;

class SubstanceAdministrationEventMapperTest
{
    private static SubstanceAdministrationEvent mapIn(final String low, final String high)
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final org.opencds.vmr.v1_0.schema.SubstanceAdministrationEvent input =
                new org.opencds.vmr.v1_0.schema.SubstanceAdministrationEvent();
        final II id = new II();
        id.setRoot("1.2.3");
        id.setExtension("synthetic-dose");
        input.setId(id);
        final IVLTS interval = new IVLTS();
        interval.setLow(low);
        interval.setHigh(high);
        input.setAdministrationTimeInterval(interval);

        final SubstanceAdministrationEvent event = new SubstanceAdministrationEvent();
        SubstanceAdministrationEventMapper.pullIn(input, event, "synthetic-person", "synthetic-person", new FactLists());
        return event;
    }

    private static IVLTS mapOut(final SubstanceAdministrationEvent event)
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final OrganizedResults results =
                new OrganizedResults(new EvaluatedPerson.ClinicalStatements(), "synthetic-person", "synthetic-person", Map.of(),
                        Map.of(), Map.of(), Map.of());
        return SubstanceAdministrationEventMapper.pushOut(event, results).getAdministrationTimeInterval();
    }

    @Test
    void preservesDistinctAdministrationBoundsWhileKeepingCalendarDateFacts()
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final SubstanceAdministrationEvent event = mapIn("20260510143512.123-0400", "2026-05-10T16:02:11.456-04:00");

        assertEquals(LocalDate.of(2026, 5, 10), event.getAdministrationTimeInterval().getLow());
        assertEquals(LocalDate.of(2026, 5, 10), event.getAdministrationTimeInterval().getHigh());

        final IVLTS result = mapOut(event);
        assertEquals("20260510143512.123-0400", result.getLow());
        assertEquals("20260510160211.456-0400", result.getHigh());
    }

    @Test
    void retainsExistingDateOnlyAndAbsentBoundBehavior() throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final IVLTS result = mapOut(mapIn("20260510", null));

        assertEquals("20260510000000.000", result.getLow().substring(0, 18));
        assertNull(result.getHigh());
    }

    @Test
    void preservesTimeFromLenientlyFormattedTimestamp() throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final IVLTS result = mapOut(mapIn("2026-5-9T14:35:12-04:00", null));

        assertEquals("20260509143512.000-0400", result.getLow());
    }

    @Test
    void retainsDateOnlyBehaviorWhenOnlyAnOffsetFollowsTheDate()
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final SubstanceAdministrationEvent event = mapIn("20260510-0400", null);

        assertNull(event.getAdministrationLowTimestamp());
    }

    @Test
    void keepsOffsetFreeClockTimeInServerZoneAcrossDaylightSavingGap()
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final ZoneId serverZone = ZoneId.of("America/Los_Angeles");
        try (final MockedStatic<ZoneId> zoneId = Mockito.mockStatic(ZoneId.class, Answers.CALLS_REAL_METHODS))
        {
            zoneId.when(ZoneId::systemDefault).thenReturn(serverZone);

            final IVLTS result = mapOut(mapIn("20260115143512", "20260308023000"));

            assertEquals("20260115143512.000-0800", result.getLow());
            assertEquals("20260308023000.000-0800", result.getHigh());
        }
    }

    @Test
    void keepsOffsetFreeBoundsOrderedAroundDaylightSavingGap()
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final ZoneId serverZone = ZoneId.of("America/Los_Angeles");
        try (final MockedStatic<ZoneId> zoneId = Mockito.mockStatic(ZoneId.class, Answers.CALLS_REAL_METHODS))
        {
            zoneId.when(ZoneId::systemDefault).thenReturn(serverZone);

            final IVLTS result = mapOut(mapIn("20260308024500", "20260308031500"));

            assertEquals("20260308024500.000-0700", result.getLow());
            assertEquals("20260308031500.000-0700", result.getHigh());
        }
    }

    @Test
    void keepsOffsetFreeLowBoundInDaylightSavingGapBeforeHighBoundWithOffset()
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final ZoneId serverZone = ZoneId.of("America/Los_Angeles");
        try (final MockedStatic<ZoneId> zoneId = Mockito.mockStatic(ZoneId.class, Answers.CALLS_REAL_METHODS))
        {
            zoneId.when(ZoneId::systemDefault).thenReturn(serverZone);

            final IVLTS result = mapOut(mapIn("20260308024500", "20260308031500-0700"));

            assertEquals("20260308024500.000-0700", result.getLow());
            assertEquals("20260308031500.000-0700", result.getHigh());
        }
    }

    @Test
    void keepsOffsetFreeHighBoundOrderedDuringDaylightSavingOverlap()
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final ZoneId serverZone = ZoneId.of("America/Los_Angeles");
        try (final MockedStatic<ZoneId> zoneId = Mockito.mockStatic(ZoneId.class, Answers.CALLS_REAL_METHODS))
        {
            zoneId.when(ZoneId::systemDefault).thenReturn(serverZone);

            final IVLTS result = mapOut(mapIn("2026-11-01T01:15:00-08:00", "2026-11-01T01:45:00"));

            assertEquals("20261101011500.000-0800", result.getLow());
            assertEquals("20261101014500.000-0800", result.getHigh());
        }
    }

    @Test
    void retainsDateOnlyOutputWhenRestoringOneBoundWouldReverseTheInterval()
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final ZoneId serverZone = ZoneId.of("America/Los_Angeles");
        try (final MockedStatic<ZoneId> zoneId = Mockito.mockStatic(ZoneId.class, Answers.CALLS_REAL_METHODS))
        {
            zoneId.when(ZoneId::systemDefault).thenReturn(serverZone);

            final IVLTS result = mapOut(mapIn("2026-05-10T14:35:12-07:00", "20260510"));

            assertEquals("20260510000000.000-0700", result.getLow());
            assertEquals("20260510000000.000-0700", result.getHigh());
        }
    }

    @Test
    void preservesMixedPrecisionWhenTheOutputRemainsOrdered()
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final IVLTS result = mapOut(mapIn("2026-05-10T14:35:12-07:00", "20260512"));

        assertEquals("20260510143512.000-0700", result.getLow());
        assertEquals("20260512000000.000", result.getHigh().substring(0, 18));
    }

    @Test
    void leavesExplicitSenderOffsetsUnchangedWhenTheyDisagree()
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final IVLTS result = mapOut(mapIn("2026-11-01T01:15:00-08:00", "2026-11-01T01:45:00-07:00"));

        assertEquals("20261101011500.000-0800", result.getLow());
        assertEquals("20261101014500.000-0700", result.getHigh());
    }

    @Test
    void keepsTimestampMetadataOutOfEqualityAndLogging() throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final SubstanceAdministrationEvent morning = mapIn("20260510101500.123-0700", null);
        final SubstanceAdministrationEvent afternoon = mapIn("20260510151500.123-0700", null);

        assertEquals(morning, afternoon);
        assertEquals(morning.hashCode(), afternoon.hashCode());
        assertFalse(morning.toString().contains("20260510101500.123-0700"));
    }

    @Test
    void restoresTimestampOnCalendarDaySkippedByServerZone()
            throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final ZoneId serverZone = ZoneId.of("Pacific/Apia");
        try (final MockedStatic<ZoneId> zoneId = Mockito.mockStatic(ZoneId.class, Answers.CALLS_REAL_METHODS))
        {
            zoneId.when(ZoneId::systemDefault).thenReturn(serverZone);

            final IVLTS result = mapOut(mapIn("20111230143512.123-0500", null));

            assertEquals("20111230143512.123-0500", result.getLow());
        }
    }

    @Test
    void ignoresStoredTimestampAfterIntervalDateChanges() throws ImproperUsageException, DataFormatException, InvalidDataException
    {
        final SubstanceAdministrationEvent event = mapIn("20260510143512.123-0400", null);
        final IVLDate movedInterval = new IVLDate();
        movedInterval.setLow(LocalDate.of(2026, 5, 11));
        event.setAdministrationTimeInterval(movedInterval);

        assertEquals("20260511000000.000", mapOut(event).getLow().substring(0, 18));
    }
}
