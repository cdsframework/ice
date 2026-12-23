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

package org.cdsframework.ice.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.cdsframework.ice.util.TimePeriod;
import org.kie.api.definition.type.ClassReactive;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;

/**
 * The DoseRule contains the preferable, allowable, ages, and intervals.
 */
@Slf4j
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ClassReactive
public class DoseRule
{
    @Builder(toBuilder = true)
    @Getter
    @Setter
    @ToString
    public static class DoseRuleInterval
    {
        private final int fromDoseNumber;
        private final int toDoseNumber;

        /**
         * absoluteMinimumInterval the absolute minimum interval is usually the minimum interval - grace period.
         */
        private TimePeriod absoluteMinimumInterval;
        private TimePeriod minimumInterval;
        private TimePeriod earliestRecommendedInterval;
        private TimePeriod latestRecommendedInterval;
    }

    /**
     * Construct deep copy of DoseRule Object and return newly created object which is encompassed by the same series as the DoseRule passed in to this method.
     */
    public static DoseRule constructDeepCopyOfDoseRuleObject(final DoseRule pDR)
    {
        if (pDR == null)
            return null;

        return new DoseRule(pDR);
    }

    private static TimePeriod getSingleInterval(final List<TimePeriod> intervals)
    {
        if (intervals.stream().map(TimePeriod::getTimePeriodStringRepresentation).distinct().count() > 1)
            throw new IllegalStateException("Conflicting intervals for the same dose pair; use the plural interval API");

        return intervals.isEmpty() ? null : intervals.getFirst();
    }

    @EqualsAndHashCode.Include
    private final String uniqueId = ICELogicHelper.generateUniqueString();

    private final List<DoseRuleInterval> doseRuleIntervals;

    private final Set<Vaccine> preferableVaccines;

    private final Set<Vaccine> allowableVaccines;

    private final SeriesRules encompassingSeriesRules;

    private final Map<VaccineComponent, TimePeriod> allowableVaccineMinimumAges;

    private final Map<VaccineComponent, TimePeriod> allowableVaccineMaximumAges;

    private int doseNumber;

    private TimePeriod absoluteMinimumAge;                // absolute minimum age is usually the minimum age - grace period

    private TimePeriod minimumAge;

    private TimePeriod maximumAge;

    private TimePeriod earliestRecommendedAge;

    private TimePeriod latestRecommendedAge;

    @Builder
    private DoseRule(final List<DoseRuleInterval> doseRuleIntervals, final Set<Vaccine> preferableVaccines,
            final Set<Vaccine> allowableVaccines, final SeriesRules encompassingSeriesRules,
            final Map<VaccineComponent, TimePeriod> allowableVaccineMinimumAges,
            final Map<VaccineComponent, TimePeriod> allowableVaccineMaximumAges, final int doseNumber,
            final TimePeriod absoluteMinimumAge, final TimePeriod minimumAge, final TimePeriod maximumAge,
            final TimePeriod earliestRecommendedAge, final TimePeriod latestRecommendedAge)
    {
        this.doseRuleIntervals = new ArrayList<>(Objects.requireNonNullElse(doseRuleIntervals, List.of()));
        this.preferableVaccines = new HashSet<>(Objects.requireNonNullElse(preferableVaccines, Set.of()));
        this.allowableVaccines = new HashSet<>(Objects.requireNonNullElse(allowableVaccines, Set.of()));
        this.encompassingSeriesRules = encompassingSeriesRules;
        this.allowableVaccineMinimumAges = new HashMap<>(Objects.requireNonNullElse(allowableVaccineMinimumAges, Map.of()));
        this.allowableVaccineMaximumAges = new HashMap<>(Objects.requireNonNullElse(allowableVaccineMaximumAges, Map.of()));
        this.doseNumber = doseNumber;
        this.absoluteMinimumAge = absoluteMinimumAge;
        this.minimumAge = minimumAge;
        this.maximumAge = maximumAge;
        this.earliestRecommendedAge = earliestRecommendedAge;
        this.latestRecommendedAge = latestRecommendedAge;
    }

    /**
     * Creates a dose level rule that is at the vaccine group level
     */
    public DoseRule(final SeriesRules pEncompassingSeriesRules)
    {
        final String _METHODNAME = "DoseRule(): ";

        if (pEncompassingSeriesRules == null)
        {
            final String lErrStr = "Encompassing SeriesRules not supplied for DoseRule; cannot continue";
            log.error(_METHODNAME + "{}", (Object) null);
            throw new ICECoreError(lErrStr);
        }

        this.encompassingSeriesRules = pEncompassingSeriesRules;
        this.doseRuleIntervals = new ArrayList<>();
        this.preferableVaccines = new HashSet<>();
        this.allowableVaccines = new HashSet<>();
        this.allowableVaccineMinimumAges = new HashMap<>();
        this.allowableVaccineMaximumAges = new HashMap<>();
    }

    private DoseRule(final DoseRule pDR)
    {
        this.doseNumber = pDR.doseNumber;
        this.encompassingSeriesRules = pDR.encompassingSeriesRules;
        this.absoluteMinimumAge = pDR.absoluteMinimumAge;
        this.minimumAge = pDR.minimumAge;
        this.maximumAge = pDR.maximumAge;
        this.earliestRecommendedAge = pDR.earliestRecommendedAge;
        this.latestRecommendedAge = pDR.latestRecommendedAge;
        this.doseRuleIntervals = pDR.doseRuleIntervals.stream()
                .map(doseRuleInterval -> doseRuleInterval.toBuilder().build())
                .collect(Collectors.toList());
        this.preferableVaccines =
                pDR.getPreferableVaccines().stream().map(Vaccine::constructDeepCopyOfVaccineObject).collect(Collectors.toSet());
        this.allowableVaccines =
                pDR.getAllowableVaccines().stream().map(Vaccine::constructDeepCopyOfVaccineObject).collect(Collectors.toSet());
        this.allowableVaccineMinimumAges = pDR.allowableVaccineMinimumAges.entrySet()
                .stream()
                .collect(Collectors.toMap(entry -> VaccineComponent.constructDeepCopyOfVaccineComponentObject(entry.getKey()),
                        Map.Entry::getValue));
        this.allowableVaccineMaximumAges = pDR.allowableVaccineMaximumAges.entrySet()
                .stream()
                .collect(Collectors.toMap(entry -> VaccineComponent.constructDeepCopyOfVaccineComponentObject(entry.getKey()),
                        Map.Entry::getValue));
    }

    /**
     * Relocate this rule's outgoing intervals with its dose number, preserving the gaps between doses.
     */
    public void setDoseNumber(final int doseNumber)
    {
        if (this.doseNumber == doseNumber)
            return;

        final int doseNumberOffset = doseNumber - this.doseNumber;
        doseRuleIntervals.replaceAll(interval -> interval.getFromDoseNumber() == this.doseNumber ? interval.toBuilder()
                .fromDoseNumber(doseNumber)
                .toDoseNumber(interval.getToDoseNumber() + doseNumberOffset)
                .build() : interval);
        this.doseNumber = doseNumber;
    }

    public TimePeriod getAllowableVaccineMinimumAge(final VaccineComponent pVaccineComponent)
    {
        if (pVaccineComponent == null)
            return null;

        return allowableVaccineMinimumAges.get(pVaccineComponent);
    }

    public TimePeriod getAllowableVaccineMaximumAge(final VaccineComponent pVaccineComponent)
    {
        if (pVaccineComponent == null)
            return null;

        return allowableVaccineMaximumAges.get(pVaccineComponent);
    }

    public List<Vaccine> getAllPermittedVaccines()
    {
        return Stream.concat(preferableVaccines != null ? preferableVaccines.stream() : Stream.empty(),
                        allowableVaccines != null ? allowableVaccines.stream() : Stream.empty())
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    public TimePeriod getAbsoluteMaximumAge()
    {
        return maximumAge;
    }

    public void setAbsoluteMaximumAge(final TimePeriod maximumAge)
    {
        this.maximumAge = maximumAge;
    }

    public void setDoseRuleIntervals(final List<DoseRuleInterval> intervals)
    {
        final List<DoseRuleInterval> replacement = intervals == null ? List.of() : new ArrayList<>(intervals);
        this.doseRuleIntervals.clear();
        this.doseRuleIntervals.addAll(replacement);
    }

    public TimePeriod getAbsoluteMinimumInterval()
    {
        return getAbsoluteMinimumInterval(this.doseNumber + 1);
    }

    public void setAbsoluteMinimumInterval(final TimePeriod absoluteMinimumInterval)
    {
        modifyInterval(this.doseNumber + 1, dri -> dri.setAbsoluteMinimumInterval(absoluteMinimumInterval));
    }

    public TimePeriod getAbsoluteMinimumInterval(final int toDoseNumber)
    {
        return getSingleInterval(getAbsoluteMinimumIntervals(this.doseNumber, toDoseNumber));
    }

    /**
     * Return the absolute minimum interval for the specified dose pair.
     *
     * @param fromDoseNumber dose number from which the interval is measured
     * @param toDoseNumber   dose number to which the interval is measured
     * @return the absolute minimum interval for the pair, or null if none is configured
     */
    public TimePeriod getAbsoluteMinimumInterval(final int fromDoseNumber, final int toDoseNumber)
    {
        return getSingleInterval(getAbsoluteMinimumIntervals(fromDoseNumber, toDoseNumber));
    }

    public List<TimePeriod> getAbsoluteMinimumIntervals(final int fromDoseNumber, final int toDoseNumber)
    {
        return getIntervalValues(fromDoseNumber, toDoseNumber, DoseRuleInterval::getAbsoluteMinimumInterval);
    }

    public TimePeriod getMinimumInterval()
    {
        return getMinimumInterval(this.doseNumber + 1);
    }

    public void setMinimumInterval(final TimePeriod minimumInterval)
    {
        modifyInterval(this.doseNumber + 1, dri -> dri.setMinimumInterval(minimumInterval));
    }

    public TimePeriod getMinimumInterval(final int toDoseNumber)
    {
        return getSingleInterval(getMinimumIntervals(this.doseNumber, toDoseNumber));
    }

    public TimePeriod getMinimumInterval(final int fromDoseNumber, final int toDoseNumber)
    {
        return getSingleInterval(getMinimumIntervals(fromDoseNumber, toDoseNumber));
    }

    public List<TimePeriod> getMinimumIntervals(final int fromDoseNumber, final int toDoseNumber)
    {
        return getIntervalValues(fromDoseNumber, toDoseNumber, DoseRuleInterval::getMinimumInterval);
    }

    public TimePeriod getEarliestRecommendedInterval()
    {
        return getEarliestRecommendedInterval(this.doseNumber + 1);
    }

    public void setEarliestRecommendedInterval(final TimePeriod earliestRecommendedInterval)
    {
        modifyInterval(this.doseNumber + 1, dri -> dri.setEarliestRecommendedInterval(earliestRecommendedInterval));
    }

    public TimePeriod getEarliestRecommendedInterval(final int toDoseNumber)
    {
        return getSingleInterval(getEarliestRecommendedIntervals(this.doseNumber, toDoseNumber));
    }

    public TimePeriod getEarliestRecommendedInterval(final int fromDoseNumber, final int toDoseNumber)
    {
        return getSingleInterval(getEarliestRecommendedIntervals(fromDoseNumber, toDoseNumber));
    }

    public List<TimePeriod> getEarliestRecommendedIntervals(final int fromDoseNumber, final int toDoseNumber)
    {
        return getIntervalValues(fromDoseNumber, toDoseNumber, DoseRuleInterval::getEarliestRecommendedInterval);
    }

    public TimePeriod getLatestRecommendedInterval()
    {
        return getLatestRecommendedInterval(this.doseNumber + 1);
    }

    public void setLatestRecommendedInterval(final TimePeriod latestRecommendedInterval)
    {
        modifyInterval(this.doseNumber + 1, dri -> dri.setLatestRecommendedInterval(latestRecommendedInterval));
    }

    public TimePeriod getLatestRecommendedInterval(final int toDoseNumber)
    {
        return getSingleInterval(getLatestRecommendedIntervals(this.doseNumber, toDoseNumber));
    }

    public TimePeriod getLatestRecommendedInterval(final int fromDoseNumber, final int toDoseNumber)
    {
        return getSingleInterval(getLatestRecommendedIntervals(fromDoseNumber, toDoseNumber));
    }

    public List<TimePeriod> getLatestRecommendedIntervals(final int fromDoseNumber, final int toDoseNumber)
    {
        return getIntervalValues(fromDoseNumber, toDoseNumber, DoseRuleInterval::getLatestRecommendedInterval);
    }

    public void setLatestRecommendedInterval(final int fromDoseNumber, final int toDoseNumber,
            final TimePeriod latestRecommendedInterval)
    {
        modifyInterval(fromDoseNumber, toDoseNumber, interval -> interval.setLatestRecommendedInterval(latestRecommendedInterval));
    }

    private Stream<DoseRuleInterval> getIntervals(final int fromDoseNumber, final int toDoseNumber)
    {
        return doseRuleIntervals.stream().filter(dri -> dri.fromDoseNumber == fromDoseNumber && dri.toDoseNumber == toDoseNumber);
    }

    private List<TimePeriod> getIntervalValues(final int fromDoseNumber, final int toDoseNumber,
            final Function<DoseRuleInterval, TimePeriod> intervalSelector)
    {
        return getIntervals(fromDoseNumber, toDoseNumber).map(intervalSelector).filter(Objects::nonNull).toList();
    }

    private void modifyInterval(final int toDoseNumber, final Consumer<DoseRuleInterval> modifier)
    {
        modifyInterval(doseNumber, toDoseNumber, modifier);
    }

    private void modifyInterval(final int fromDoseNumber, final int toDoseNumber, final Consumer<DoseRuleInterval> modifier)
    {
        final List<DoseRuleInterval> intervals = getIntervals(fromDoseNumber, toDoseNumber).toList();
        if (intervals.isEmpty())
        {
            final DoseRuleInterval doseRuleInterval =
                    DoseRuleInterval.builder().fromDoseNumber(fromDoseNumber).toDoseNumber(toDoseNumber).build();
            modifier.accept(doseRuleInterval);
            doseRuleIntervals.add(doseRuleInterval);
        }
        else
        {
            intervals.forEach(modifier);
        }
    }

    @Override
    public String toString()
    {
        final StringBuilder toString = new StringBuilder(
                "DoseRule [doseNumber=%d; absoluteMinimumAge=%s; minimumAge=%s; maximumAge=%s; earliestRecommendedAge=%s; latestRecommendedAge=%s; intervals=%s;".formatted(
                        doseNumber, absoluteMinimumAge, minimumAge, maximumAge, earliestRecommendedAge, latestRecommendedAge,
                        doseRuleIntervals));

        toString.append("\npreferableVaccines [[ ");

        int i = 1;
        for (final Vaccine v : preferableVaccines)
            toString.append("\n\tpreferableVaccine {").append(i++).append("}: ").append(v.toString());
        toString.append("\n\t]]");

        i = 1;
        for (final Vaccine v : allowableVaccines)
            toString.append("\n\tallowableVaccine {").append(i++).append("}: ").append(v.toString());

        toString.append("\n\t]]");
        toString.append("\n]");

        return toString.toString();
    }
}
