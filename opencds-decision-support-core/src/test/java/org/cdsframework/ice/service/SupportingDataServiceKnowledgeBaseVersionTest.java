package org.cdsframework.ice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.cdsframework.fhir.Identifier;
import org.cdsframework.fhir.PlanDefinition;
import org.cdsframework.ice.config.CdsEngineProperties;
import org.cdsframework.ice.config.IceProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class SupportingDataServiceKnowledgeBaseVersionTest
{
    private static final String KM_ID = "org.nyc.cir^ICE^1.0.0";
    private static final String CANONICAL = "https://terminology.cdsframework.org/PlanDefinition/ice-forecast";

    private static SupportingDataService createService(final String iceVersion)
    {
        final CdsEngineProperties cdsEngineProperties = new CdsEngineProperties();
        cdsEngineProperties.setKnowledgeBaseDefinitionMap(Map.of(CANONICAL, new CdsEngineProperties.KnowledgeBaseDefinition(
                PlanDefinition.builder()
                        .identifier(Identifier.builder()
                                .system("https://terminology.cdsframework.org/ice/identifiers/knowledge-bases")
                                .value(KM_ID)
                                .build())
                        .build(), Map.of(), Map.of(), Map.of(), Map.of())));

        final IceProperties iceProperties = new IceProperties();
        iceProperties.setIceVersion(iceVersion);
        iceProperties.setIceBaseKnowledgeBase(CANONICAL);
        iceProperties.setKnowledgeBases(Map.of(CANONICAL,
                new IceProperties.KnowledgeBaseProperties(true, false, true, false, true, true, false, false, false, List.of(),
                        List.of(), false, IceProperties.SupplementalTextMode.LEGACY, new ByteArrayResource(new byte[0]))));
        return new SupportingDataService(cdsEngineProperties, iceProperties);
    }

    @ParameterizedTest
    @ValueSource(strings = { "latest", "2.62.1", "1.0.0" })
    void resolvesLatestEngineAndFormerVersions(final String version)
    {
        assertEquals(KM_ID, createService("2.62.1").getKmIdFromKnowledgeBaseUrl(CANONICAL + "|" + version));
    }

    @Test
    void resolvesVersionlessCanonical()
    {
        assertEquals(KM_ID, createService("2.62.1").getKmIdFromKnowledgeBaseUrl(CANONICAL));
    }

    @Test
    void resolvesPrereleaseEngineVersion()
    {
        assertEquals(KM_ID, createService("2.61.1-rc").getKmIdFromKnowledgeBaseUrl(CANONICAL + "|2.61.1-rc"));
    }

    @Test
    void rejectsAnotherEngineVersionAsUnsupported()
    {
        final ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> createService("2.63.1").getKmIdFromKnowledgeBaseUrl(CANONICAL + "|2.62.1"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertTrue(exception.getReason().startsWith("Unsupported version '2.62.1'"), exception.getReason());
        assertTrue(exception.getReason().contains("'latest' and '2.63.1'"), exception.getReason());
    }

    @Test
    void resolvesSupportingDataLookupsByLatest()
    {
        assertEquals(createService("2.62.1").getKnowledgeBaseFromCanonicalUrl(CANONICAL + "|1.0.0"),
                createService("2.62.1").getKnowledgeBaseFromCanonicalUrlVersion(CANONICAL, "latest"));
    }

    @Test
    void leavesUnknownKnowledgeBasesNotFound()
    {
        final ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> createService("2.62.1").getKmIdFromKnowledgeBaseUrl("http://example.org/PlanDefinition/other|latest"));

        assertTrue(exception.getReason().startsWith("Knowledge base mapping not found"), exception.getReason());
    }
}
