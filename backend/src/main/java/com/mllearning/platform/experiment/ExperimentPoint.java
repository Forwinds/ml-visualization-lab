package com.mllearning.platform.experiment;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record ExperimentPoint(
        @NotNull @DecimalMin("-1") @DecimalMax("1") BigDecimal x,
        @NotNull @DecimalMin("-1") @DecimalMax("1") BigDecimal y
) {
}
