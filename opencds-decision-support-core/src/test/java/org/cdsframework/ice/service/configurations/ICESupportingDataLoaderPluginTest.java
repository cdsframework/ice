package org.cdsframework.ice.service.configurations;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.cdsframework.ice.config.IceProperties;
import org.cdsframework.ice.service.Schedule;
import org.cdsframework.ice.service.SupportingDataService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.opencds.common.structures.RequestProtocol;
import org.opencds.plugin.api.PluginDataCache;
import org.opencds.plugin.api.PreProcessPluginContext;
import org.opencds.plugin.api.SupportingData;

public class ICESupportingDataLoaderPluginTest
{

    private ICESupportingDataLoaderPlugin plugin;
    private PreProcessPluginContext context;
    private PluginDataCache cache;
    private SupportingData supportingData;
    private SupportingDataService supportingDataService;
    private Map<String, Object> globals;
    private IceProperties iceProperties;

    @BeforeEach
    public void setUp()
    {
        plugin = spy(new ICESupportingDataLoaderPlugin());
        context = mock(PreProcessPluginContext.class);
        cache = mock(PluginDataCache.class);
        supportingData = mock(SupportingData.class);
        supportingDataService = mock(SupportingDataService.class);
        globals = new HashMap<>();

        when(context.cache()).thenReturn(cache);
        when(context.supportingData()).thenReturn(Collections.singletonMap("sd", supportingData));
        when(context.globals()).thenReturn(globals);
        when(supportingData.kmId()).thenReturn("testKmId");
        when(supportingDataService.getKnowledgeBasePropertiesByKmId()).thenReturn(Collections.emptyMap());

        iceProperties = new IceProperties();

        ICESupportingDataLoaderPlugin.setIceProperties(iceProperties);
        ICESupportingDataLoaderPlugin.setSupportingDataService(supportingDataService);
    }

    @Test
    public void testExecuteContextNull()
    {
        assertThrows(IllegalArgumentException.class, () -> plugin.execute(null));
    }

    @Test
    public void testExecuteSupportingDataEmpty()
    {
        when(context.supportingData()).thenReturn(Collections.emptyMap());
        assertThrows(IllegalArgumentException.class, () -> plugin.execute(context));
    }

    @Test
    public void testExecuteKnowledgeBasePropertiesNotFound()
    {
        when(supportingDataService.getKnowledgeBasePropertiesForKmId("testKmId")).thenThrow(
                new IllegalStateException("KnowledgeBaseProperties not found for kmId: testKmId"));
        assertThrows(RuntimeException.class, () -> plugin.execute(context));
    }

    @Test
    public void testExecuteSuccessful()
    {
        final IceProperties.KnowledgeBaseProperties kmProps = createMockKmProps();
        when(supportingDataService.getKnowledgeBasePropertiesForKmId("testKmId")).thenReturn(kmProps);

        final Schedule schedule = mock(Schedule.class);
        when(schedule.isScheduleInitialized()).thenReturn(true);
        when(cache.get(supportingData)).thenReturn(null);

        // Mock private method loadImmunizationSchedule using spy
        doReturn(schedule).when(plugin).loadImmunizationSchedule("testKmId");

        plugin.execute(context);

        verify(cache).put(supportingData, schedule);
        assertEquals(schedule, globals.get("schedule"));
        assertEquals(true, globals.get("outputEarliestOverdueDates"));
        assertEquals(false, globals.get("outputNumberOfDosesRemaining"));
        assertEquals(false, globals.get("outputSeriesInformationForEvaluations"));
        assertEquals(false, globals.get("outputSeriesInformationForRecommendations"));
        assertEquals(false, globals.get("doseOverrideFeatureEnabled"));
        assertEquals(true, globals.get("outputSupplementalText"));
        assertEquals(false, globals.get("outputVaccineGroupRulesArtifact"));
        assertNotNull(globals.get("vaccineGroupExclusions"));
        assertEquals(IceProperties.SupplementalTextMode.LEGACY, globals.get("supplementalTextMode"));
    }

    @Test
    public void testExecuteFhirRequestAlwaysUsesCodedSupplementalText()
    {
        iceProperties.setSupplementalTextMode(Optional.of(IceProperties.SupplementalTextMode.BOTH));

        executeWithCachedSchedule(RequestProtocol.VMR);
        assertEquals(IceProperties.SupplementalTextMode.BOTH, globals.get("supplementalTextMode"));

        executeWithCachedSchedule(RequestProtocol.FHIR);
        assertEquals(IceProperties.SupplementalTextMode.CODED, globals.get("supplementalTextMode"));
    }

    @ParameterizedTest
    @CsvSource({ "true, 2026-12-08, true", "true, 2026-12-07, false", "true, 2026-12-09, false", "false, 2026-12-08, false" })
    public void testExecuteOutputsScheduleAuthoritiesOnlyWhenEnabledAndAssessmentDateIsToday(final boolean enabled,
            final LocalDate evalTime, final boolean expected)
    {
        final LocalDate today = LocalDate.of(2026, 12, 8);
        iceProperties.setOutputScheduleAuthorities(Optional.of(enabled));
        when(context.evalTime()).thenReturn(evalTime);

        try (final MockedStatic<LocalDate> localDate = mockStatic(LocalDate.class, Answers.CALLS_REAL_METHODS))
        {
            localDate.when(LocalDate::now).thenReturn(today);
            executeWithCachedSchedule(RequestProtocol.VMR);
        }

        assertEquals(expected, globals.get("outputScheduleAuthorities"));
    }

    private void executeWithCachedSchedule(final RequestProtocol requestProtocol)
    {
        final IceProperties.KnowledgeBaseProperties kmProps = createMockKmProps();
        when(supportingDataService.getKnowledgeBasePropertiesForKmId("testKmId")).thenReturn(kmProps);
        final Schedule schedule = mock(Schedule.class);
        when(schedule.isScheduleInitialized()).thenReturn(true);
        when(cache.get(supportingData)).thenReturn(schedule);
        when(context.requestProtocol()).thenReturn(requestProtocol);

        plugin.execute(context);
    }

    @Test
    public void testExecuteCacheHit()
    {
        final IceProperties.KnowledgeBaseProperties kmProps = createMockKmProps();
        when(supportingDataService.getKnowledgeBasePropertiesForKmId("testKmId")).thenReturn(kmProps);

        final Schedule schedule = mock(Schedule.class);
        when(schedule.isScheduleInitialized()).thenReturn(true);
        when(cache.get(supportingData)).thenReturn(schedule);

        plugin.execute(context);

        verify(cache, atLeastOnce()).get(supportingData);
        assertEquals(schedule, globals.get("schedule"));
    }

    @Test
    public void testExecuteInvalidSupportingDataSize()
    {
        final Map<String, SupportingData> sdMap = new HashMap<>();
        sdMap.put("sd1", mock(SupportingData.class));
        sdMap.put("sd2", mock(SupportingData.class));
        when(context.supportingData()).thenReturn(sdMap);

        assertThrows(IllegalArgumentException.class, () -> plugin.execute(context));
    }

    @Test
    public void testExecuteScheduleNotInitialized()
    {
        final IceProperties.KnowledgeBaseProperties kmProps = createMockKmProps();
        when(supportingDataService.getKnowledgeBasePropertiesForKmId("testKmId")).thenReturn(kmProps);

        final Schedule schedule = mock(Schedule.class);
        when(schedule.isScheduleInitialized()).thenReturn(false);
        when(cache.get(supportingData)).thenReturn(schedule);

        assertThrows(RuntimeException.class, () -> plugin.execute(context));
    }

    private IceProperties.KnowledgeBaseProperties createMockKmProps()
    {
        final IceProperties.KnowledgeBaseProperties props = mock(IceProperties.KnowledgeBaseProperties.class);
        when(props.outputEarliestAndOverdueDates()).thenReturn(true);
        when(props.enableDoseOverrideFeature()).thenReturn(false);
        when(props.outputSupplementalText()).thenReturn(true);
        when(props.outputNumberOfDosesRemaining()).thenReturn(false);
        when(props.outputSeriesInformationForEvaluations()).thenReturn(false);
        when(props.outputSeriesInformationForRecommendations()).thenReturn(false);
        when(props.outputVaccineGroupRulesArtifact()).thenReturn(false);
        when(props.enableUnsupportedVaccinesGroup()).thenReturn(false);
        when(props.vaccineGroupExclusions()).thenReturn(Collections.emptyList());
        when(props.vaccineGroupInclusions()).thenReturn(Collections.emptyList());
        when(props.disableCovid19Sep2023DoseNumberReset()).thenReturn(false);
        when(props.supplementalTextMode()).thenReturn(IceProperties.SupplementalTextMode.LEGACY);
        return props;
    }

    @Test
    public void testPreloadSchedules()
    {
        assertDoesNotThrow(ICESupportingDataLoaderPlugin::preloadSchedules);
    }
}
