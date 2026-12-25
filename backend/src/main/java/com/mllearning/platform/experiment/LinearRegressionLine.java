package com.mllearning.platform.experiment;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record LinearRegressionLine(
        @NotNull @DecimalMin("-1000000") @DecimalMax("1000000") BigDecimal slope,
        @NotNull @DecimalMin("-1000000") @DecimalMax("1000000") BigDecimal intercept
) {
}
