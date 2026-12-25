package com.mllearning.platform.experiment;

import java.time.Instant;

public record LinearRegressionSummary(long id, Instant createdAt, int step, double mse) {
}
