package com.mllearning.platform.experiment;

public record LinearRegressionStepResult(
        LinearRegressionLine line,
        double previousMse,
        double mse
) {
}
