package org.cdsframework.ice.supportingdata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;

import org.cdsframework.ice.service.InconsistentConfigurationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OverrideIdentifiersTest
{
    @ParameterizedTest
    @ValueSource(strings = { "COVID_19_AUG_2026_SEASON", "COVID19AUG2026SEASON", "covid19aug2026season" })
    void resolvesCanonicalAndEnvironmentIdentifiers(final String key)
    {
        assertEquals(Map.of("COVID_19_AUG_2026_SEASON", "value"),
                OverrideIdentifiers.resolve(Map.of(key, "value"), Set.of("COVID_19_AUG_2026_SEASON"),
                        OverrideIdentifiers.Kind.SEASON));
    }

    @Test
    void rejectsUnknownIdentifiers()
    {
        final InconsistentConfigurationException exception = assertThrows(InconsistentConfigurationException.class,
                () -> OverrideIdentifiers.resolve(Map.of("UNKNOWN", "value"), Set.of("HEP_A_SERIES"),
                        OverrideIdentifiers.Kind.SERIES));
        assertEquals("Series override key(s) do not reference existing series: UNKNOWN", exception.getMessage());
    }

    @Test
    void rejectsDuplicateAliases()
    {
        final InconsistentConfigurationException exception = assertThrows(InconsistentConfigurationException.class,
                () -> OverrideIdentifiers.resolve(Map.of("HEP_A_SERIES", "one", "hepaseries", "two"), Set.of("HEP_A_SERIES"),
                        OverrideIdentifiers.Kind.SERIES));
        assertTrue(exception.getMessage().contains("Multiple series override keys reference 'HEP_A_SERIES'"));
    }

    @Test
    void rejectsAmbiguousAliasesButPreservesExactIdentifiers()
    {
        final Set<String> identifiers = Set.of("HEP_A_SERIES", "HE_PA_SERIES");
        assertThrows(InconsistentConfigurationException.class,
                () -> OverrideIdentifiers.resolve(Map.of("hepaseries", "value"), identifiers, OverrideIdentifiers.Kind.SERIES));
        assertEquals(Map.of("HEP_A_SERIES", "value"),
                OverrideIdentifiers.resolve(Map.of("HEP_A_SERIES", "value"), identifiers, OverrideIdentifiers.Kind.SERIES));
    }

    @Test
    void acceptsAbsentOverrides()
    {
        assertEquals(Map.of(), OverrideIdentifiers.resolve(null, Set.of("HEP_A_SERIES"), OverrideIdentifiers.Kind.SERIES));
        assertEquals(Map.of(), OverrideIdentifiers.resolve(Map.of(), Set.of("HEP_A_SERIES"), OverrideIdentifiers.Kind.SERIES));
    }
}
