package com.mllearning.platform.experiment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record KNearestNeighborsSample(
        @NotNull @Valid ExperimentPoint point,
        @NotNull @Min(0) @Max(5) Integer label
) {
}
