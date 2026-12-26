package com.mllearning.platform.experiment;

import java.util.List;

public record SvmStepResult(
        Model model, List<Double> scores, List<Double> margins,
        Double metric, int step, Boolean finished
) {
    public record Model(double wx, double wy, double bias) {}
}
