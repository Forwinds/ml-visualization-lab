package com.mllearning.platform.experiment;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LinearRegressionStepRequest(
        @NotNull @Size(min = 2, max = 100) List<@NotNull @Valid ExperimentPoint> points,
        @NotNull @Valid LinearRegressionLine line
) {
}
