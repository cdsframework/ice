package org.cdsframework.ice.api;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Identifies the knowledge base a supporting-data request reads.
 */
public record KnowledgeBaseRequest(@Parameter(description = "Knowledge base PlanDefinition canonical URL without version.",
                                              example = "https://terminology.cdsframework.org/PlanDefinition/ice-forecast")
                                   @NotBlank
                                   @Pattern(regexp = "[^|]*",
                                            message = "must not include a version; send it as knowledgeBaseVersion")
                                   String knowledgeBaseCanonical,
                                   @Parameter(description = "Knowledge base version: `latest` or this engine's ICE version.",
                                              example = "latest")
                                   @NotBlank
                                   @Pattern(regexp = "[^|]*", message = "must be a single version, such as latest")
                                   String knowledgeBaseVersion)
{
}
