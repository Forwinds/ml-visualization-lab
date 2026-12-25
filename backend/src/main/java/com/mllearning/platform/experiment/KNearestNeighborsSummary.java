package com.mllearning.platform.experiment;

import java.time.Instant;

public record KNearestNeighborsSummary(long id, Instant createdAt, int step, double voteShare) {
}
