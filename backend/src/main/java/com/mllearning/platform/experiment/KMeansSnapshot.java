package com.mllearning.platform.experiment;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record KMeansSnapshot(
        @NotNull @Size(min = 2, max = 100) List<@NotNull @Valid ExperimentPoint> points,
        @NotNull @Size(min = 2, max = 6) List<@NotNull @Valid ExperimentPoint> centers,
        @NotNull @Size(min = 2, max = 6) List<@NotNull @Valid ExperimentPoint> previousCenters,
        @NotNull @Size(min = 2, max = 100) List<@NotNull @Min(0) Integer> assignments,
        @NotNull @DecimalMin("0") @DecimalMax("800") BigDecimal inertia,
        @Min(1) int step,
        boolean converged
) {
    @AssertTrue
    @JsonIgnore
    public boolean isStateConsistent() {
        if (points == null || centers == null || previousCenters == null || assignments == null) return true;
        return centers.size() <= points.size() && centers.size() == previousCenters.size()
                && assignments.size() == points.size()
                && assignments.stream().allMatch(index -> index != null && index < centers.size());
    }
}
