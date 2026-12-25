package com.mllearning.platform.experiment;

import java.time.Instant;

public record LabelPropagationSummary(long id, Instant createdAt, int step, double coverage) {
}
