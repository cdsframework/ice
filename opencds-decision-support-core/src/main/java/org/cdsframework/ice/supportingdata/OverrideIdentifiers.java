package org.cdsframework.ice.supportingdata;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.cdsframework.ice.service.InconsistentConfigurationException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
final class OverrideIdentifiers
{
    @RequiredArgsConstructor
    enum Kind
    {
        SERIES("Series", "series"),
        SEASON("Season", "seasons");

        private final String label;
        private final String plural;
    }

    static <T> Map<String, T> resolve(final Map<String, T> overrides, final Set<String> identifiers, final Kind kind)
    {
        if (overrides == null || overrides.isEmpty())
            return Map.of();

        final Map<String, List<String>> aliases =
                identifiers.stream().collect(Collectors.groupingBy(OverrideIdentifiers::normalize));
        final Map<String, T> resolved = new HashMap<>();
        final Set<String> unknown = new TreeSet<>();
        for (final Map.Entry<String, T> entry : overrides.entrySet())
        {
            final String key = entry.getKey();
            final List<String> matches = identifiers.contains(key) ? List.of(key) : aliases.get(normalize(key));
            if (matches == null)
            {
                unknown.add(key);
                continue;
            }
            if (matches.size() != 1)
                throw invalid("%s override key '%s' is ambiguous: %s".formatted(kind.label, key,
                        String.join(", ", new TreeSet<>(matches))));

            final String identifier = matches.getFirst();
            if (resolved.containsKey(identifier))
                throw invalid("Multiple %s override keys reference '%s'; use one identifier form per override".formatted(
                        kind.label.toLowerCase(Locale.ROOT), identifier));
            resolved.put(identifier, entry.getValue());
        }
        if (!unknown.isEmpty())
            throw invalid("%s override key(s) do not reference existing %s: %s".formatted(kind.label, kind.plural,
                    String.join(", ", unknown)));
        return resolved;
    }

    private static String normalize(final String identifier)
    {
        return identifier.replace("_", "").toUpperCase(Locale.ROOT);
    }

    // Logged here because startup wraps supporting-data failures without logging configuration errors.
    private static InconsistentConfigurationException invalid(final String message)
    {
        log.error(message);
        return new InconsistentConfigurationException(message);
    }

    private OverrideIdentifiers()
    {
    }
}
