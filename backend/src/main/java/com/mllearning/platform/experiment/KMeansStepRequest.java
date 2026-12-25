package com.mllearning.platform.experiment;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record KMeansStepRequest(
        @NotNull @Size(min = 2, max = 100) List<@NotNull @Valid ExperimentPoint> points,
        @NotNull @Size(min = 2, max = 6) List<@NotNull @Valid ExperimentPoint> centers
) {
    @AssertTrue
    @JsonIgnore
    public boolean isCenterCountValid() {
        return points == null || centers == null || centers.size() <= points.size();
    }
}
