/**
 * Copyright (C) 2025 New York City Department of Health and Mental Hygiene, Bureau of Immunization
 * Contributions by HLN Consulting, LLC
 * <p>
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU
 * Lesser General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. You should have received a copy of the GNU Lesser
 * General Public License along with this program. If not, see <http://www.gnu.org/licenses/> for more
 * details.
 * <p>
 * The above-named contributors (HLN Consulting, LLC) are also licensed by the New York City
 * Department of Health and Mental Hygiene, Bureau of Immunization to have (without restriction,
 * limitation, and warranty) complete irrevocable access and rights to this project.
 * <p>
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; THE
 * <p>
 * SOFTWARE IS PROVIDED "AS IS" WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING,
 * BUT NOT LIMITED TO, WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE COPYRIGHT HOLDERS, IF ANY, OR DEVELOPERS BE LIABLE FOR
 * ANY CLAIM, DAMAGES, OR OTHER LIABILITY OF ANY KIND, ARISING FROM, OUT OF, OR IN CONNECTION WITH
 * THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 * <p>
 * For more information about this software, see http://www.hln.com/ice or send
 * correspondence to ice@hln.com.
 */

package org.cdsframework.ice.supportingdata;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.cdsframework.cds.CdsConcept;
import org.cdsframework.cds.supportingdata.LocallyCodedCdsListItem;
import org.cdsframework.cds.supportingdata.SupportedCdsLists;
import org.cdsframework.cds.supportingdata.SupportingData;
import org.cdsframework.fhir.CodeSystemConceptProperty;
import org.cdsframework.fhir.Coding;
import org.cdsframework.ice.config.IceProperties;
import org.cdsframework.ice.service.ICECoreError;
import org.cdsframework.ice.service.InconsistentConfigurationException;
import org.cdsframework.ice.service.Season;
import org.opencds.vmr.v1_0.internal.datatypes.CD;
import org.springframework.util.ObjectUtils;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class SupportedSeasons implements SupportingData
{
    private enum AnnualSeasonPattern
    {
        RSV("RSV([0-9]{4})([0-9]{4})SEASON"),
        INFLUENZA("([0-9]{4})([0-9]{4})INFLUENZASEASON");

        private static AnnualSeasonPattern forVaccineGroup(final String vaccineGroup)
        {
            return switch (vaccineGroup)
            {
                case "VACCINE_GROUP_CONCEPT.RSV" -> RSV;
                case "VACCINE_GROUP_CONCEPT.INFLUENZA" -> INFLUENZA;
                default -> null;
            };
        }

        private final Pattern identifier;

        AnnualSeasonPattern(final String identifier)
        {
            this.identifier = Pattern.compile(identifier);
        }

        private void validateTemplate(final Season season)
        {
            final String prefix = ICEConceptType.SEASON.getIceConceptTypeValue() + ".";
            final String code = season.getSeasonName().substring(prefix.length());
            final Matcher matcher = identifier.matcher(code.replace("_", ""));
            // Generated names advance the contiguous year pair, so a name that separates the years cannot be advanced.
            if (!matcher.matches() || Integer.parseInt(matcher.group(1)) != season.getSeasonStartYear()
                    || Integer.parseInt(matcher.group(2)) != season.getSeasonEndYear()
                    || season.getSeasonEndYear() != season.getSeasonStartYear() + 1 || !code.contains(
                    yearPair(season.getSeasonStartYear(), season.getSeasonEndYear(), "")))
                throw new InconsistentConfigurationException(
                        "Cannot infer annual seasons from '%s': identifier must contain consecutive years written as YYYYYYYY".formatted(
                                season.getSeasonName()));
        }
    }

    public static final int MAXIMUM_IMPLICIT_SEASON_END_YEAR = 2100;

    public static boolean supportsImplicitSeasons(final String vaccineGroup)
    {
        return AnnualSeasonPattern.forVaccineGroup(vaccineGroup) != null;
    }

    /**
     * Returns true when the supplied season is the final implicit season that can be generated and the date falls after both
     * that season and its off-season. No season can be determined for such a date.
     */
    public static boolean dateFollowsFinalImplicitSeason(final Season season, final LocalDate date)
    {
        return season != null && date != null && !season.isDefaultSeason() && supportsImplicitSeasons(season.getVaccineGroup())
                && season.getSeasonEndYear() >= MAXIMUM_IMPLICIT_SEASON_END_YEAR && date.isAfter(
                season.getFullySpecifiedSeasonStartDate()) && !season.dateIsApplicableToSeason(date);
    }

    /**
     * Select the contiguous absolute seasons an evaluation needs: from the season in effect on the earliest date (the season
     * itself or the off-season after it) through the season after the one in effect on the latest date, which next-season
     * forecasts use. A date before the first season selects from the first season; a date after the last season selects
     * through the last season.
     */
    private static List<Season> selectSeasonsCoveringDates(final List<Season> seasons, final Collection<LocalDate> dates)
    {
        final List<Season> absoluteSeasons = seasons.stream()
                .filter(Predicate.not(Season::isDefaultSeason))
                .sorted(Comparator.comparing(Season::getFullySpecifiedSeasonStartDate))
                .toList();
        if (absoluteSeasons.isEmpty())
            return absoluteSeasons;

        int first = absoluteSeasons.size() - 1;
        int last = 0;
        for (final LocalDate date : dates)
        {
            int index = 0;
            while (index + 1 < absoluteSeasons.size() && !absoluteSeasons.get(index + 1)
                    .getFullySpecifiedSeasonStartDate()
                    .isAfter(date))
                index++;
            first = Math.min(first, index);
            last = Math.max(last, index);
        }
        return absoluteSeasons.subList(first, Math.min(last + 2, absoluteSeasons.size()));
    }

    private static Season copySeasonIntoYear(final Season template, final int endYear)
    {
        final int years = endYear - template.getSeasonEndYear();
        final Season season = Season.constructDeepCopyOfSeasonObject(template);
        try
        {
            season.setSeasonStartDate(LocalDate.of(template.getSeasonStartYear() + years, template.getSeasonStartMonth(),
                    template.getSeasonStartDay()));
            season.setSeasonEndDate(LocalDate.of(endYear, template.getSeasonEndMonth(), template.getSeasonEndDay()));
            final LocalDate recommendationStart = template.getSeasonRecommendationStartDate();
            if (recommendationStart != null)
                season.setSeasonRecommendationStartDate(
                        LocalDate.of(recommendationStart.getYear() + years, recommendationStart.getMonth(),
                                recommendationStart.getDayOfMonth()));
        }
        catch (final DateTimeException exception)
        {
            throw new InconsistentConfigurationException(
                    "Cannot infer dates for season ending in %d from '%s': %s".formatted(endYear, template.getSeasonName(),
                            exception.getMessage()));
        }
        season.setSeasonName(advanceSeasonYears(template.getSeasonName(), template, season));
        return season;
    }

    private static String advanceSeasonYears(final String value, final Season template, final Season season)
    {
        if (value == null)
            return null;

        final int templateStart = template.getSeasonStartYear();
        final int templateEnd = template.getSeasonEndYear();
        final int seasonStart = season.getSeasonStartYear();
        final int seasonEnd = season.getSeasonEndYear();
        return value.replace(yearPair(templateStart, templateEnd, ""), yearPair(seasonStart, seasonEnd, ""))
                .replace(yearPair(templateStart, templateEnd, "-"), yearPair(seasonStart, seasonEnd, "-"));
    }

    // Locale.ROOT keeps the digits ASCII regardless of the server locale.
    private static String yearPair(final int startYear, final int endYear, final String separator)
    {
        return String.format(Locale.ROOT, "%04d%s%04d", startYear, separator, endYear);
    }

    private static void validateSeasonRecommendationStartDate(final Season season) throws InconsistentConfigurationException
    {
        final LocalDate recommendationStartDate = season.getSeasonRecommendationStartDate();
        if (recommendationStartDate == null)
            return;

        if (season.isDefaultSeason())
            throw new InconsistentConfigurationException(
                    "Recommendation start date is not permitted for default season: %s".formatted(season.getSeasonName()));

        final LocalDate seasonStartDate = season.getFullySpecifiedSeasonStartDate();
        final LocalDate seasonEndDate = season.getFullySpecifiedSeasonEndDate();
        if (recommendationStartDate.isBefore(seasonStartDate) || recommendationStartDate.isAfter(seasonEndDate))
            throw new InconsistentConfigurationException(
                    "Recommendation start date for season '%s' must be between %s and %s inclusive: %s".formatted(
                            season.getSeasonName(), seasonStartDate, seasonEndDate, recommendationStartDate));
    }

    @Getter
    private final SupportedCdsLists supportedCdsLists;

    @Getter
    private final Map<String, LocallyCodedSeasonItem> cdsListItemNameToSeasonItem;
    // cdsListItemName (cdsListCode.cdsListItemKey) to LocallyCodedSeasonItem

    @Getter
    private final Map<LocallyCodedVaccineGroupItem, List<Season>> vaccineGroupItemToSeasons;
    // Internal tracking structure: List of Seasons supported for each vaccine group

    @Getter
    private final Map<String, LocallyCodedSeriesItem> cdsListItemNameToSeriesItem;

    @Getter
    private final SupportedVaccineGroups supportedVaccineGroups;
    // Supporting vaccine groups from which this season data is built

    // Unmodified source seasons, shared read-only with evaluation copies
    private final Map<String, Season> explicitSeasonTemplates;

    @Getter
    private boolean isSupportingDataConsistent;

    protected SupportedSeasons(final ICESupportingDataConfiguration isdc) throws IllegalArgumentException
    {
        final String _METHODNAME = "SupportedCdsSeasons(): ";
        if (isdc == null)
        {
            final String lErrStr = "ICESupportingDataConfiguration argument is null; a valid argument must be provided.";
            log.error(_METHODNAME + lErrStr);
            throw new IllegalArgumentException(lErrStr);
        }

        this.supportedCdsLists = isdc.getSupportedCdsLists();
        if (this.supportedCdsLists == null)
        {
            final String lErrStr = "Supporting CdsList data not set in ICESupportingDataConfiguration; cannot continue";
            log.error(_METHODNAME + lErrStr);
            throw new IllegalArgumentException(lErrStr);
        }

        this.supportedVaccineGroups = isdc.getSupportedVaccineGroups();
        if (this.supportedVaccineGroups == null)
        {
            final String lErrStr = "Supporting vaccine group data not set in ICESupportingDataConfiguration; cannot continue";
            log.error(_METHODNAME + lErrStr);
            throw new IllegalArgumentException(lErrStr);
        }

        this.cdsListItemNameToSeriesItem = new HashMap<>();
        this.cdsListItemNameToSeasonItem = new HashMap<>();
        this.vaccineGroupItemToSeasons = new HashMap<>();
        this.explicitSeasonTemplates = new HashMap<>();
        this.isSupportingDataConsistent = true;
    }

    private SupportedSeasons(final SupportedSeasons source, final Map<LocallyCodedVaccineGroupItem, List<Season>> selectedSeasons)
    {
        supportedCdsLists = source.supportedCdsLists;
        supportedVaccineGroups = source.supportedVaccineGroups;
        cdsListItemNameToSeriesItem = new HashMap<>(source.cdsListItemNameToSeriesItem);
        cdsListItemNameToSeasonItem = new HashMap<>();
        vaccineGroupItemToSeasons = new HashMap<>();
        selectedSeasons.forEach((group, seasons) ->
        {
            final List<Season> copies = new ArrayList<>();
            for (final Season season : seasons)
            {
                final Season copy = Season.constructDeepCopyOfSeasonObject(season);
                final LocallyCodedSeasonItem item = source.getSeasonItem(season.getSeasonName());
                copies.add(copy);
                cdsListItemNameToSeasonItem.put(copy.getSeasonName(), new LocallyCodedSeasonItem(copy.getSeasonName(),
                        CdsConcept.constructDeepCopyOfCdsConceptObject(item.getCdsConcept()), copy));
            }
            vaccineGroupItemToSeasons.put(group, copies);
        });
        explicitSeasonTemplates = source.explicitSeasonTemplates;
        isSupportingDataConsistent = source.isSupportingDataConsistent;
    }

    @Override
    public boolean isEmpty()
    {
        return this.cdsListItemNameToSeasonItem.isEmpty();
    }

    public LocallyCodedSeasonItem getSeasonItem(final String pSeasonItemName)
    {
        if (pSeasonItemName == null)
            return null;

        return this.cdsListItemNameToSeasonItem.get(pSeasonItemName);
    }

    public void initializeFromCdsLists(final Map<String, IceProperties.SeasonOverride> seasonOverrides)
            throws InconsistentConfigurationException
    {
        final String _METHODNAME = "initializeFromCdsLists(): ";

        final Map<CdsConcept, LocallyCodedCdsListItem> lIceConceptEntry =
                this.supportedCdsLists.getSupportedCdsConcepts().getCdsConceptsAssociatedWithICEConceptType(ICEConceptType.SEASON);
        if (lIceConceptEntry == null)
        {
            // detect attempted overrides when no seasons are defined
            try
            {
                OverrideIdentifiers.resolve(seasonOverrides, Set.of(), OverrideIdentifiers.Kind.SEASON);
            }
            catch (final InconsistentConfigurationException exception)
            {
                isSupportingDataConsistent = false;
                throw exception;
            }

            log.info(_METHODNAME + "No seasons found in supportedCdsLists");
            return;
        }

        for (final Map.Entry<CdsConcept, LocallyCodedCdsListItem> entry : lIceConceptEntry.entrySet())
        {
            final CdsConcept lPrimaryOpenCdsConcept = entry.getKey();
            final LocallyCodedCdsListItem locallyCodedCdsSeasonListItem = entry.getValue();
            final String lSeasonCode = locallyCodedCdsSeasonListItem.getCdsListItemName();
            // Multiple concept mappings can reference the same source season.
            if (cdsListItemNameToSeasonItem.containsKey(lSeasonCode))
                continue;

            // Extract properties from the CdsListItem
            boolean lDefaultSeason = false;
            String lStartDateStr = null;
            String recommendationStartDateValue = null;
            String lEndDateStr = null;
            String outputStartDateValue = null;
            String outputEndDateValue = null;
            String lDefaultStartMonthAndDayStr = null;
            String lDefaultStopMonthAndDayStr = null;
            String lVgCode = null;
            String lVgSystem = null;
            String lVgDisplayName = null;

            for (final CodeSystemConceptProperty cp : locallyCodedCdsSeasonListItem.getProperties())
            {
                final String lPropCode = cp.code();
                switch (lPropCode)
                {
                    case "defaultSeason" -> lDefaultSeason = Objects.requireNonNullElse(cp.valueBoolean(), false);
                    case "startDate" -> lStartDateStr = cp.valueString();
                    case "recommendationStartDate" -> recommendationStartDateValue = cp.valueString();
                    case "endDate" -> lEndDateStr = cp.valueString();
                    case "outputStartDate" -> outputStartDateValue = cp.valueString();
                    case "outputEndDate" -> outputEndDateValue = cp.valueString();
                    case "defaultStartMonthAndDay" -> lDefaultStartMonthAndDayStr = cp.valueString();
                    case "defaultStopMonthAndDay" -> lDefaultStopMonthAndDayStr = cp.valueString();
                    case "vaccineGroup" ->
                    {
                        final Coding vgCoding = cp.valueCoding();
                        lVgCode = vgCoding.code();
                        lVgSystem = vgCoding.system();
                        lVgDisplayName = vgCoding.display();
                    }
                    // already processed
                    case "conceptMapping", "supported", "outboundCode" ->
                    {
                    }
                    default -> log.warn(_METHODNAME + "Unsupported property found for season: {} - {}", lSeasonCode, lPropCode);
                }
            }

            if (lVgCode == null)
            {
                final String lErrStr = "Required property vaccineGroup not found for season: " + lSeasonCode;
                log.warn("{}{}", _METHODNAME, lErrStr);
                this.isSupportingDataConsistent = false;
                throw new InconsistentConfigurationException(lErrStr);
            }

            // Check to make sure that the specified vaccine group is a supported vaccine group
            final CD lInternalVaccineGroupCD = new CD();
            lInternalVaccineGroupCD.setCode(lVgCode);
            lInternalVaccineGroupCD.setCodeSystem(lVgSystem);
            lInternalVaccineGroupCD.setDisplayName(lVgDisplayName);

            final LocallyCodedCdsListItem locallyCodedCdsVgListItem =
                    this.supportedVaccineGroups.getAssociatedSupportedCdsLists().getCdsListItem(lInternalVaccineGroupCD);
            if (locallyCodedCdsVgListItem == null)
            {
                final String lErrStr =
                        "Attempt to add a season which specifies a vaccine group that is not in the list of SupportedCdsLists: %s".formatted(
                                lInternalVaccineGroupCD);
                log.warn(_METHODNAME + "{}", lErrStr);
                this.isSupportingDataConsistent = false;
                throw new InconsistentConfigurationException(lErrStr);
            }
            final LocallyCodedVaccineGroupItem lcvgi =
                    this.supportedVaccineGroups.getVaccineGroupItem(locallyCodedCdsVgListItem.getCdsListItemName());
            if (lcvgi == null)
            {
                final String lErrStr =
                        "Attempt to add a season which specifies a vaccine group that is not in the list of SupportedCdsVaccineGroups: "
                                + lInternalVaccineGroupCD;
                log.warn(_METHODNAME + "{}", lErrStr);
                this.isSupportingDataConsistent = false;
                throw new InconsistentConfigurationException(lErrStr);
            }

            final List<Season> lSeasonsListForVG = this.vaccineGroupItemToSeasons.computeIfAbsent(lcvgi, _ -> new ArrayList<>());
            final Season lS;
            if (lDefaultSeason)
            {
                if (lDefaultStartMonthAndDayStr != null && lDefaultStopMonthAndDayStr != null)
                {
                    final MonthDay lStartMonthDay = getMonthDayObjectForSDMonthDayStr(lDefaultStartMonthAndDayStr);
                    final MonthDay lEndMonthDay = getMonthDayObjectForSDMonthDayStr(lDefaultStopMonthAndDayStr);
                    lS = new Season(lSeasonCode, lcvgi.getCdsItemName(), true, lStartMonthDay.getMonthValue(),
                            lStartMonthDay.getDayOfMonth(), lEndMonthDay.getMonthValue(), lEndMonthDay.getDayOfMonth());
                }
                else
                    if (lStartDateStr != null && lEndDateStr != null)
                    {
                        final LocalDate startDate = LocalDate.parse(lStartDateStr);
                        final LocalDate endDate = LocalDate.parse(lEndDateStr);
                        lS = new Season(lSeasonCode, lcvgi.getCdsItemName(), true, startDate.getMonthValue(),
                                startDate.getDayOfMonth(), endDate.getMonthValue(), endDate.getDayOfMonth());
                    }
                    else
                    {
                        final String lErrStr = "Default season dates not specified for season: " + lSeasonCode;
                        log.warn("{}{}", _METHODNAME, lErrStr);
                        this.isSupportingDataConsistent = false;
                        throw new InconsistentConfigurationException(lErrStr);
                    }
            }
            else
            {
                if (lStartDateStr == null || lEndDateStr == null)
                {
                    final String lErrStr = "Fully-specified season dates not specified for season: " + lSeasonCode;
                    log.warn("{}{}", _METHODNAME, lErrStr);
                    this.isSupportingDataConsistent = false;
                    throw new InconsistentConfigurationException(lErrStr);
                }
                final LocalDate startDate = LocalDate.parse(lStartDateStr);
                final LocalDate endDate = LocalDate.parse(lEndDateStr);
                lS = new Season(lSeasonCode, lcvgi.getCdsItemName(), true, startDate.getMonthValue(), startDate.getDayOfMonth(),
                        startDate.getYear(), endDate.getMonthValue(), endDate.getDayOfMonth(), endDate.getYear());
            }

            Optional.ofNullable(recommendationStartDateValue).map(LocalDate::parse).ifPresent(lS::setSeasonRecommendationStartDate);
            Optional.ofNullable(outputStartDateValue).map(LocalDate::parse).ifPresent(lS::setOutputStartDate);
            Optional.ofNullable(outputEndDateValue).map(LocalDate::parse).ifPresent(lS::setOutputEndDate);
            if (lS.getOutputStartDate() != null && lS.getOutputEndDate() != null && lS.getOutputEndDate()
                    .isBefore(lS.getOutputStartDate()))
            {
                final String lErrStr = "Output end date precedes output start date for season: " + lSeasonCode;
                log.warn("{}{}", _METHODNAME, lErrStr);
                this.isSupportingDataConsistent = false;
                throw new InconsistentConfigurationException(lErrStr);
            }

            lSeasonsListForVG.add(lS);
            this.cdsListItemNameToSeasonItem.put(lSeasonCode, new LocallyCodedSeasonItem(lSeasonCode, lPrimaryOpenCdsConcept, lS));
            this.vaccineGroupItemToSeasons.put(lcvgi, lSeasonsListForVG);
            explicitSeasonTemplates.put(lSeasonCode, Season.constructDeepCopyOfSeasonObject(lS));
        }

        try
        {
            materializeImplicitSeasons();
            final String seasonPrefix = ICEConceptType.SEASON.getIceConceptTypeValue() + ".";
            final Set<String> validSeasonKeys = cdsListItemNameToSeasonItem.keySet()
                    .stream()
                    .map(name -> name.substring(seasonPrefix.length()))
                    .collect(Collectors.toSet());
            final Map<String, IceProperties.SeasonOverride> resolvedOverrides =
                    OverrideIdentifiers.resolve(seasonOverrides, validSeasonKeys, OverrideIdentifiers.Kind.SEASON);
            resolvedOverrides.forEach(
                    (code, override) -> applySeasonOverride(getSeasonItem(seasonPrefix + code).getSeason(), override));
            validateEffectiveSeasons();
        }
        catch (final InconsistentConfigurationException exception)
        {
            isSupportingDataConsistent = false;
            throw exception;
        }
    }

    /**
     * Return the unmodified source seasons, including defaults, without generated seasons or configuration overrides.
     */
    public List<Season> getCopyOfExplicitlyDefinedSeasons()
    {
        return explicitSeasonTemplates.values().stream().map(Season::constructDeepCopyOfSeasonObject).toList();
    }

    /**
     * Returns the effective start date of the first explicitly defined absolute season of each vaccine group that has one.
     */
    public Map<String, LocalDate> getFirstExplicitSeasonStartDates()
    {
        return vaccineGroupItemToSeasons.values()
                .stream()
                .flatMap(Collection::stream)
                .filter(season -> !season.isDefaultSeason() && season.getImplicitSeasonTemplateName() == null)
                .collect(Collectors.toMap(Season::getVaccineGroup, Season::getFullySpecifiedSeasonStartDate,
                        BinaryOperator.minBy(Comparator.naturalOrder())));
    }

    /**
     * Return a request-owned copy of the seasons an evaluation needs, omitting excluded vaccine groups. Annual seasonal vaccine
     * groups keep their default seasons and the contiguous seasons covering the evaluation date and the administration dates
     * recorded against that group, through the following season; other vaccine groups keep all of their seasons.
     */
    public SupportedSeasons copyForEvaluation(final LocalDate evaluationDate,
            final Map<String, List<LocalDate>> administrationDatesByVaccineGroup, final Collection<String> exclusions)
    {
        final Map<LocallyCodedVaccineGroupItem, List<Season>> selectedSeasons = new HashMap<>();
        vaccineGroupItemToSeasons.forEach((group, seasons) ->
        {
            final String vaccineGroup = group.getCdsItemName();
            if (exclusions.contains(vaccineGroup))
                return;
            if (!supportsImplicitSeasons(vaccineGroup))
            {
                selectedSeasons.put(group, seasons);
                return;
            }

            final List<LocalDate> dates = new ArrayList<>(administrationDatesByVaccineGroup.getOrDefault(vaccineGroup, List.of()));
            dates.add(evaluationDate);
            final List<Season> selected = new ArrayList<>(seasons.stream().filter(Season::isDefaultSeason).toList());
            selected.addAll(selectSeasonsCoveringDates(seasons, dates));
            selectedSeasons.put(group, selected);
        });
        return new SupportedSeasons(this, selectedSeasons);
    }

    public LocallyCodedSeasonItem getSeasonItemByCoding(final CD coding)
    {
        final LocallyCodedCdsListItem item = supportedCdsLists.getCdsListItem(coding);
        if (item != null)
            return getSeasonItem(item.getCdsListItemName());
        final LocallyCodedSeasonItem implicit =
                getSeasonItem("%s.%s".formatted(ICEConceptType.SEASON.getIceConceptTypeValue(), coding.getCode()));
        if (implicit == null || implicit.getSeason().getImplicitSeasonTemplateName() == null || !Objects.equals(
                coding.getCodeSystem(),
                supportedCdsLists.getCdsListItem(implicit.getSeason().getImplicitSeasonTemplateName()).getCdsListCodeSystem()))
            return null;
        return implicit;
    }

    public List<Season> getSeasonsAssociatedWith(final Collection<Season> referencedSeasons)
    {
        final Set<String> names = referencedSeasons.stream().map(Season::getSeasonName).collect(Collectors.toSet());
        return vaccineGroupItemToSeasons.values()
                .stream()
                .flatMap(Collection::stream)
                .filter(season -> names.contains(season.getSeasonName()) || names.contains(season.getImplicitSeasonTemplateName()))
                .map(Season::constructDeepCopyOfSeasonObject)
                .toList();
    }

    public CD getSeasonCoding(final Season season)
    {
        final LocallyCodedCdsListItem existing = supportedCdsLists.getCdsListItem(season.getSeasonName());
        if (existing != null)
            return existing.getCdsListItemCD();
        final LocallyCodedSeasonItem generated = getSeasonItem(season.getSeasonName());
        if (generated == null || generated.getSeason().getImplicitSeasonTemplateName() == null)
            return null;

        final CD coding =
                supportedCdsLists.getCdsListItem(generated.getSeason().getImplicitSeasonTemplateName()).getCdsListItemCD();
        return CD.builder()
                .codeSystem(coding.getCodeSystem())
                .codeSystemName(coding.getCodeSystemName())
                .code(season.getSeasonName().substring(ICEConceptType.SEASON.getIceConceptTypeValue().length() + 1))
                .displayName(generated.getCdsConcept().getDisplayName())
                .build();
    }

    // Generates every annual season after the first explicit season through the final supported season
    private void materializeImplicitSeasons()
    {
        for (final Map.Entry<LocallyCodedVaccineGroupItem, List<Season>> entry : vaccineGroupItemToSeasons.entrySet())
        {
            final String vaccineGroup = entry.getKey().getCdsItemName();
            final AnnualSeasonPattern pattern = AnnualSeasonPattern.forVaccineGroup(vaccineGroup);
            if (pattern == null)
                continue;

            final List<Season> explicitSeasons = entry.getValue()
                    .stream()
                    .map(Season::getSeasonName)
                    .filter(explicitSeasonTemplates::containsKey)
                    .map(explicitSeasonTemplates::get)
                    .filter(Predicate.not(Season::isDefaultSeason))
                    .sorted(Comparator.comparing(Season::getFullySpecifiedSeasonStartDate))
                    .toList();
            if (explicitSeasons.isEmpty())
                continue;

            explicitSeasons.forEach(pattern::validateTemplate);
            Season template = explicitSeasons.getFirst();
            int nextExplicitIndex = 1;
            for (int endYear = template.getSeasonEndYear() + 1; endYear <= MAXIMUM_IMPLICIT_SEASON_END_YEAR; endYear++)
            {
                if (nextExplicitIndex < explicitSeasons.size()
                        && explicitSeasons.get(nextExplicitIndex).getSeasonEndYear() == endYear)
                {
                    template = explicitSeasons.get(nextExplicitIndex++);
                    continue;
                }

                final Season implicitSeason = copySeasonIntoYear(template, endYear);
                implicitSeason.setImplicitSeasonTemplateName(template.getSeasonName());
                final LocallyCodedSeasonItem sourceItem = getSeasonItem(template.getSeasonName());
                final CdsConcept concept = CdsConcept.constructDeepCopyOfCdsConceptObject(sourceItem.getCdsConcept());
                concept.setOpenCdsConceptCode(advanceSeasonYears(concept.getOpenCdsConceptCode(), template, implicitSeason));
                concept.setDisplayName(
                        advanceSeasonYears(supportedCdsLists.getCdsListItem(template.getSeasonName()).getCdsListItemValue(),
                                template, implicitSeason));
                final String seasonName = implicitSeason.getSeasonName();
                cdsListItemNameToSeasonItem.put(seasonName, new LocallyCodedSeasonItem(seasonName, concept, implicitSeason));
                entry.getValue().add(implicitSeason);
            }
        }
    }

    private void validateEffectiveSeasons()
    {
        for (final List<Season> seasons : vaccineGroupItemToSeasons.values())
        {
            seasons.forEach(SupportedSeasons::validateSeasonRecommendationStartDate);
            final List<Season> absoluteSeasons = seasons.stream()
                    .filter(Predicate.not(Season::isDefaultSeason))
                    .sorted(Comparator.comparing(Season::getFullySpecifiedSeasonStartDate))
                    .toList();
            Season previous = null;
            for (final Season season : absoluteSeasons)
            {
                final LocalDate start = season.getFullySpecifiedSeasonStartDate();
                final LocalDate end = season.getFullySpecifiedSeasonEndDate();
                if (!explicitSeasonTemplates.containsKey(season.getSeasonName())
                        && end.getYear() > MAXIMUM_IMPLICIT_SEASON_END_YEAR)
                    throw new InconsistentConfigurationException(
                            "Implicit season '%s' ends after the maximum season end year %d: %s".formatted(season.getSeasonName(),
                                    MAXIMUM_IMPLICIT_SEASON_END_YEAR, end));
                if (end.isBefore(start))
                    throw new InconsistentConfigurationException(
                            "Season '%s' ends before it starts: %s to %s".formatted(season.getSeasonName(), start, end));
                if (previous != null && !start.isAfter(previous.getFullySpecifiedSeasonEndDate()))
                    throw new InconsistentConfigurationException(
                            "Overlapping seasons in vaccine group '%s': '%s' (%s to %s) and '%s' (%s to %s)".formatted(
                                    season.getVaccineGroup(), previous.getSeasonName(), previous.getFullySpecifiedSeasonStartDate(),
                                    previous.getFullySpecifiedSeasonEndDate(), season.getSeasonName(), start, end));
                previous = season;
            }
        }
    }

    /**
     * Return a copy of all Season supported by this installation. If none, an empty list is returned.
     */
    public List<Season> getCopyOfAllSeasons()
    {
        return vaccineGroupItemToSeasons.values()
                .stream()
                .flatMap(Collection::stream)
                .map(Season::constructDeepCopyOfSeasonObject)
                .toList();
    }

    /**
     * Get MonthDay object for month and day string represented by MM-DD
     */
    protected MonthDay getMonthDayObjectForSDMonthDayStr(final String pMonthAndDay) throws IllegalArgumentException
    {
        final String _METHODNAME = "getMonthDayObjectForSDMonthDayStr(): ";

        if (ObjectUtils.isEmpty(pMonthAndDay))
            throw new IllegalArgumentException(_METHODNAME + "MonthDay argument not specified");

        final String regex = "(\\d+)(-)(\\d+)";
        final Pattern p = Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
        final Matcher m = p.matcher(pMonthAndDay);
        if (!m.find())
            throw new IllegalArgumentException(
                    _METHODNAME + "MonthDay argument is in invalid format. Format is: (\\d)?(\\d)(-)(\\d)?(\\d)");

        try
        {
            return MonthDay.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(3)));
        }
        catch (final IllegalStateException ise)
        {
            final String lErrStr = "An IllegalStateException was encountered for month and day: " + pMonthAndDay;
            log.error(_METHODNAME + "{}", lErrStr);
            throw new ICECoreError(lErrStr);
        }
        catch (final IndexOutOfBoundsException iobe)
        {
            final String lErrStr = "An IllegalStateException was encountered for month and day: " + pMonthAndDay;
            log.error(_METHODNAME + "{}", lErrStr);
            throw new ICECoreError(_METHODNAME + lErrStr);
        }
    }

    private void applySeasonOverride(final Season season, final IceProperties.SeasonOverride override)
            throws InconsistentConfigurationException
    {
        if (season == null || override == null)
            return;

        if (season.isDefaultSeason())
        {
            if (override.startDate() != null || override.endDate() != null)
                throw new InconsistentConfigurationException(
                        "Attempt to set season start or end date for a default season: " + season.getSeasonName());

            if (override.recommendationStartDate() != null)
                throw new InconsistentConfigurationException(
                        "Attempt to set recommendation start date for a default season: %s".formatted(season.getSeasonName()));
        }
        else
        {
            if (override.defaultStartMonthAndDay() != null || override.defaultStopMonthAndDay() != null)
                throw new InconsistentConfigurationException(
                        "Attempt to set default start or end month and day for a non-default season: " + season.getSeasonName());
        }

        Optional.ofNullable(override.startDate()).ifPresent(season::setSeasonStartDate);
        Optional.ofNullable(override.endDate()).ifPresent(season::setSeasonEndDate);
        Optional.ofNullable(override.recommendationStartDate()).ifPresent(season::setSeasonRecommendationStartDate);
        Optional.ofNullable(override.defaultStartMonthAndDay())
                .map(this::getMonthDayObjectForSDMonthDayStr)
                .ifPresent(season::setDefaultStartMonthAndDay);
        Optional.ofNullable(override.defaultStopMonthAndDay())
                .map(this::getMonthDayObjectForSDMonthDayStr)
                .ifPresent(season::setDefaultEndMonthAndDay);

        validateSeasonRecommendationStartDate(season);
    }

    @Override
    public String toString()
    {
        // First, print out all of the season name->season value map entries
        final Set<String> cdsListItemNames = this.cdsListItemNameToSeasonItem.keySet();
        int i = 1;
        final StringBuilder ltoStringStr = new StringBuilder();
        for (final String s : cdsListItemNames)
            ltoStringStr.append("{")
                    .append(i++)
                    .append("} ")
                    .append(s)
                    .append(" = [ ")
                    .append(this.cdsListItemNameToSeasonItem.get(s).toString())
                    .append(" ]\n");

        // Second, print out which seasons are associated with which vaccine groups
        final Set<LocallyCodedVaccineGroupItem> lcvc = this.vaccineGroupItemToSeasons.keySet();
        i = 1;
        ltoStringStr.append("Vaccine Group -> Seasons list:");
        for (final LocallyCodedVaccineGroupItem lcvg : lcvc)
        {
            ltoStringStr.append("\n\t(").append(i++).append(") Vaccine Group ").append(lcvg.getCdsItemName()).append(" ==> ");
            for (final Season s : vaccineGroupItemToSeasons.get(lcvg))
                ltoStringStr.append(s.getSeasonName()).append("; ");
        }

        return ltoStringStr.toString();
    }
}
