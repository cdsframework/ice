package org.cdsframework.ice.supportingdata;

import org.jspecify.annotations.NonNull;

import jakarta.validation.constraints.NotEmpty;

public record Vaccine(@NotEmpty
                      String code,
                      @NotEmpty
                      String codeSystem,
                      @NotEmpty
                      String codeSystemName,
                      // Optional: series plans leave vaccine display names to the SUPPORTED_VACCINES code system.
                      String displayName) implements BaseConceptDescriptor
{
    @NonNull
    @Override
    public String toString()
    {
        return String.format("CD: \n\t.getCode(): %s\n\t.getCodeSystem(): %s\n\t.geCodeSystemName(): %s\n\t.getDisplayName(): %s",
                code, codeSystem, codeSystemName, displayName);
    }
}
