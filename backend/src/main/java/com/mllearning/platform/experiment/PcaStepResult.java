package com.mllearning.platform.experiment;

import java.util.List;

public record PcaStepResult(
        Vector mean, Vector axis, Covariance covariance, boolean degenerate,
        List<Double> coordinates, Double metric, int step, Boolean finished
) {
    public record Vector(double x, double y) {}
    public record Covariance(double xx, double xy, double yy) {}
}
