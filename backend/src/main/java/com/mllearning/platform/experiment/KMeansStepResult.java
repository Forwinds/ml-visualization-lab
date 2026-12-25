package com.mllearning.platform.experiment;

import java.util.List;

public record KMeansStepResult(
        List<ExperimentPoint> centers,
        List<Integer> assignments,
        double inertia,
        boolean converged
) {
}
