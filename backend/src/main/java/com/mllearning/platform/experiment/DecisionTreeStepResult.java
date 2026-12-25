package com.mllearning.platform.experiment;

import java.util.List;

public record DecisionTreeStepResult(List<DecisionTreeRegion> regions, List<DecisionTreeCut> cuts,
                                     boolean finished, double accuracy) {
    public record DecisionTreeRegion(int id, double minX, double maxX, double minY, double maxY,
                                     int aCount, int bCount, double impurity) {}

    public record DecisionTreeCut(String axis, double threshold, double start, double end, double before, double after) {}

    boolean matches(DecisionTreeStepRequest request) {
        return cuts != null && regions != null && cuts.size() <= request.step()
                && (finished || cuts.size() == request.step()) && regions.size() == cuts.size() + 1
                && regions.stream().allMatch(region -> region != null && region.aCount() >= 0 && region.bCount() >= 0)
                && regions.stream().mapToInt(region -> region.aCount() + region.bCount()).sum() == request.samples().size()
                && cuts.stream().allMatch(cut -> cut != null && ("x".equals(cut.axis()) || "y".equals(cut.axis())))
                && accuracy >= 0 && accuracy <= 1;
    }
}
