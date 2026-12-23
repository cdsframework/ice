package org.cdsframework.ice.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.cdsframework.fhir.CodeSystem;
import org.cdsframework.fhir.PlanDefinition;
import org.cdsframework.ice.config.CdsEngineProperties;
import org.cdsframework.ice.service.SupportingDataService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class SupportingDataControllerTest
{
    private static final String CANONICAL = "https://terminology.cdsframework.org/PlanDefinition/ice-forecast";

    private static CdsEngineProperties createCdsEngineProperties()
    {
        final CdsEngineProperties properties = new CdsEngineProperties();
        properties.setKnowledgeBaseDefinitionMap(Map.of(CANONICAL,
                new CdsEngineProperties.KnowledgeBaseDefinition(PlanDefinition.builder().id("ice-forecast").build(), Map.of(),
                        Map.of(), Map.of(), Map.of())));
        return properties;
    }

    private final SupportingDataService supportingDataService = mock(SupportingDataService.class);
    private final MockMvc mockMvc =
            MockMvcBuilders.standaloneSetup(new SupportingDataController(createCdsEngineProperties(), supportingDataService))
                    .build();

    @Test
    void listsKnowledgeBasePlanDefinitions() throws Exception
    {
        mockMvc.perform(get("/cds/supporting-data/knowledge-base-plan-definitions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("ice-forecast"));
    }

    @Test
    void readsKnowledgeBaseParameters() throws Exception
    {
        when(supportingDataService.lookupCodeSystemFromCanonicalUrlVersion(any(), any(), any())).thenReturn(
                CodeSystem.builder().name("SUPPORTED_VACCINES").build());

        mockMvc.perform(get("/cds/supporting-data/vaccines").param("knowledgeBaseCanonical", CANONICAL)
                .param("knowledgeBaseVersion", "latest")).andExpect(status().isOk());

        verify(supportingDataService).lookupCodeSystemFromCanonicalUrlVersion(CANONICAL, "latest", "SUPPORTED_VACCINES");
    }

    @Test
    void rejectsFormerModuleParameterNames() throws Exception
    {
        mockMvc.perform(get("/cds/supporting-data/vaccines").param("moduleCanonical", CANONICAL).param("moduleVersion", "latest"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(supportingDataService);
    }

    @Test
    void rejectsVersionInsideKnowledgeBaseCanonical() throws Exception
    {
        mockMvc.perform(get("/cds/supporting-data/vaccines").param("knowledgeBaseCanonical", CANONICAL + "|latest")
                .param("knowledgeBaseVersion", "latest")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/cds/supporting-data/vaccines").param("knowledgeBaseCanonical", CANONICAL)
                .param("knowledgeBaseVersion", "latest|latest")).andExpect(status().isBadRequest());

        verifyNoInteractions(supportingDataService);
    }

    @Test
    void rejectsMissingKnowledgeBaseVersion() throws Exception
    {
        mockMvc.perform(get("/cds/supporting-data/vaccines").param("knowledgeBaseCanonical", CANONICAL))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(supportingDataService);
    }
}
