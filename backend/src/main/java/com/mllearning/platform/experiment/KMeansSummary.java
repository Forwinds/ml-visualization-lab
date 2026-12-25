package com.mllearning.platform.experiment;

import java.time.Instant;

public record KMeansSummary(long id, Instant createdAt, int step, double inertia) {
}
