package com.mllearning.platform.experiment;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LinearRegressionSnapshot(
        @NotNull @Size(min = 2, max = 100)
        List<@NotNull @Valid ExperimentPoint> points,
        @NotNull @Valid LinearRegressionLine line,
        @NotNull @Valid LinearRegressionLine previousLine,
        @Min(1) int step,
        @NotNull @DecimalMin("0") @DecimalMax("5000000000000") BigDecimal mse,
        @NotNull @DecimalMin("0") @DecimalMax("5000000000000") BigDecimal previousMse,
        @DecimalMin("0.01") @DecimalMax("0.5") BigDecimal learningRate
) {
    public LinearRegressionSnapshot {
        if (learningRate == null) {
            learningRate = new BigDecimal("0.2");
        }
    }
}
