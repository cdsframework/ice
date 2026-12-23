package org.cdsframework.ice.supportingdata;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record SeriesData(@NotNull
                         Series series,
                         @NotNull
                         Integer numberOfDosesInSeries,
                         Boolean recurringDosesAfterSeriesComplete,
                         Map<String, Season> seasons,
                         @NotEmpty
                         Map<String, @Valid VaccineGroup> vaccineGroup,
                         Integer seriesGroup,
                         String patientStartAge,
                         String patientEndAge,
                         Boolean doseNumberCalculationBasedOnDiseasesTargetedByVaccinesAdministered,
                         @NotEmpty
                         Map<String, @Valid Dose> doses,
                         List<@Valid DoseInterval> doseIntervals)
{
}
