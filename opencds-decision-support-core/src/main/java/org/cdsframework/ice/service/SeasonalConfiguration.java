package org.cdsframework.ice.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.cdsframework.ice.supportingdata.SupportedSeasons;

/**
 * Request-owned series and season copies, prepared before candidate identification. The seasons of annual vaccine groups
 * cover only the dates the evaluation needs, so the first explicit season start dates are carried separately.
 */
public record SeasonalConfiguration(List<SeriesRules> series,
                                    List<Season> seasons,
                                    Map<String, LocalDate> firstExplicitSeasonStartDates)
{
    /**
     * Default seasons apply to annual vaccine groups only before their first effective explicit season; generated seasons
     * cover the dates after it.
     */
    public boolean dateUsesDefaultSeason(final String vaccineGroup, final LocalDate date)
    {
        if (!SupportedSeasons.supportsImplicitSeasons(vaccineGroup))
            return true;

        final LocalDate firstExplicitSeasonStart = firstExplicitSeasonStartDates.get(vaccineGroup);
        return firstExplicitSeasonStart == null || date.isBefore(firstExplicitSeasonStart);
    }

    /**
     * Returns true when the date falls after the final season of an annual vaccine group and its off-season. The season's end
     * year alone does not identify the final season, because an explicit or overridden season can end in or after the final
     * generated year and still be followed by another season. A request holds the season after the one in effect on each of its
     * dates, so a later season, when one exists, is always present here.
     */
    public boolean dateFollowsFinalSeason(final Season season, final LocalDate date)
    {
        return SupportedSeasons.dateFollowsFinalImplicitSeason(season, date) && seasons.stream()
                .filter(Predicate.not(Season::isDefaultSeason))
                .filter(other -> other.getVaccineGroup().equals(season.getVaccineGroup()))
                .noneMatch(other -> other.getFullySpecifiedSeasonStartDate().isAfter(season.getFullySpecifiedSeasonStartDate()));
    }
}
