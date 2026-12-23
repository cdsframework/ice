package org.cdsframework.ice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.cdsframework.ice.config.IceProperties;
import org.drools.model.Drools;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.opencds.vmr.v1_0.internal.AdministrableSubstance;
import org.opencds.vmr.v1_0.internal.EvalTime;
import org.opencds.vmr.v1_0.internal.SubstanceAdministrationEvent;
import org.opencds.vmr.v1_0.internal.datatypes.IVLDate;

class PayloadHelperAdministrationTimestampTest
{
    private static final String LOW_TIMESTAMP = "20260510143512.123-0400";
    private static final String HIGH_TIMESTAMP = "20260510160211.456-0400";

    private static SubstanceAdministrationEvent incomingEvent()
    {
        final IVLDate interval = new IVLDate();
        interval.setLow(LocalDate.of(2026, 5, 10));
        interval.setHigh(LocalDate.of(2026, 5, 10));

        final SubstanceAdministrationEvent incoming = new SubstanceAdministrationEvent();
        incoming.setId("synthetic-dose");
        incoming.setAdministrationTimeInterval(interval);
        incoming.setAdministrationLowTimestamp(LOW_TIMESTAMP);
        incoming.setAdministrationHighTimestamp(HIGH_TIMESTAMP);
        return incoming;
    }

    private static EvalTime evalTime()
    {
        final EvalTime evalTime = new EvalTime();
        evalTime.setEvalTimeValue(LocalDate.of(2026, 6, 1));
        return evalTime;
    }

    private final Map<String, Object> namedObjects = new HashMap<>();
    private final Schedule schedule = mock(Schedule.class, Answers.RETURNS_DEEP_STUBS);

    @Test
    void copiesAdministrationTimestampsToEvaluatedNestedEvent()
    {
        final SubstanceAdministrationEvent incoming = incomingEvent();
        final TargetDose targetDose = mock(TargetDose.class, Answers.RETURNS_DEEP_STUBS);
        when(targetDose.getStatus()).thenReturn(DoseStatus.VALID);
        when(targetDose.getValidReasons()).thenReturn(List.of());
        when(targetDose.getSeriesDisplaySelectionType()).thenReturn(null);

        payloadHelper().outputNestedImmEvaluationResult(evalTime(), "synthetic-person", null, incoming, "synthetic-group",
                targetDose, false);

        assertNestedEventCarriesTimestamps(incoming);
    }

    @Test
    void copiesAdministrationTimestampsToNotSupportedNestedEvent()
    {
        final SubstanceAdministrationEvent incoming = incomingEvent();
        incoming.setSubstance(new AdministrableSubstance());

        payloadHelper().outputNestedImmEvaluationNotSupported(evalTime(), "synthetic-person", null, incoming, "synthetic-group");

        assertNestedEventCarriesTimestamps(incoming);
    }

    private PayloadHelper payloadHelper()
    {
        when(schedule.isScheduleInitialized()).thenReturn(true);
        return new PayloadHelper(schedule, mock(Drools.class), namedObjects, false, false, false,
                IceProperties.SupplementalTextMode.LEGACY);
    }

    private void assertNestedEventCarriesTimestamps(final SubstanceAdministrationEvent incoming)
    {
        final SubstanceAdministrationEvent nested = namedObjects.values()
                .stream()
                .filter(SubstanceAdministrationEvent.class::isInstance)
                .map(SubstanceAdministrationEvent.class::cast)
                .findFirst()
                .orElseThrow();

        assertSame(incoming.getAdministrationTimeInterval(), nested.getAdministrationTimeInterval());
        assertEquals(LOW_TIMESTAMP, nested.getAdministrationLowTimestamp());
        assertEquals(HIGH_TIMESTAMP, nested.getAdministrationHighTimestamp());
    }
}
