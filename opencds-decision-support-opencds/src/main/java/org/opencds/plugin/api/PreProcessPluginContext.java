package org.opencds.plugin.api;

import java.time.LocalDate;
import java.util.Map;

import org.opencds.common.structures.RequestProtocol;

public record PreProcessPluginContext(Map<String, SupportingData> supportingData,
                                      PluginDataCache cache,
                                      Map<String, Object> globals,
                                      RequestProtocol requestProtocol,
                                      LocalDate evalTime) implements PluginContext
{
    public static PreProcessPluginContext create(final Map<String, SupportingData> supportingData, final PluginDataCache cache,
            final Map<String, Object> globals, final RequestProtocol requestProtocol, final LocalDate evalTime)
    {
        return new PreProcessPluginContext(supportingData, cache, globals, requestProtocol, evalTime);
    }

    public static PreProcessPluginContext createPreProcessPluginContext(final Map<String, SupportingData> supportingData,
            final PluginDataCache cache, final Map<String, Object> globals, final RequestProtocol requestProtocol,
            final LocalDate evalTime)
    {
        return create(supportingData, cache, globals, requestProtocol, evalTime);
    }
}
