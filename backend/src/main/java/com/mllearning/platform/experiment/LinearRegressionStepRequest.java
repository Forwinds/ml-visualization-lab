package com.mllearning.platform.experiment;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LinearRegressionStepRequest(
        @NotNull @Size(min = 2, max = 100) List<@NotNull @Valid ExperimentPoint> points,
        @NotNull @Valid LinearRegressionLine line,
        @NotNull @DecimalMin("0.01") @DecimalMax("0.5") BigDecimal learningRate
) {
}
