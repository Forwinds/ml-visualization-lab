package com.mllearning.platform.experiment;

import java.util.HashSet;
import java.util.List;

public record LabelPropagationStepResult(
        List<LabelPropagationScore> scores,
        List<List<Integer>> neighbors,
        boolean converged
) {
    public boolean matches(LabelPropagationStepRequest request) {
        var points = request.points();
        if (points == null || scores == null || neighbors == null
                || scores.size() != points.size() || neighbors.size() != points.size()) return false;

        for (int index = 0; index < points.size(); index++) {
            var point = points.get(index);
            var score = scores.get(index);
            var adjacent = neighbors.get(index);
            if (point == null || score == null || !score.withinBounds(request.classCount()) || !score.matchesSeed(point.label())
                    || adjacent == null || adjacent.size() != request.k()) return false;

            var seen = new HashSet<Integer>();
            for (Integer neighbor : adjacent) {
                if (neighbor == null || neighbor < 0 || neighbor >= points.size()
                        || neighbor == index || !seen.add(neighbor)) return false;
            }
        }
        return true;
    }

    public double coverage(List<LabelPropagationPoint> points) {
        int unlabeled = 0;
        int classified = 0;
        for (int index = 0; index < points.size(); index++) {
            if (points.get(index).label() == null) {
                unlabeled++;
                if (scores.get(index).hasWinner()) classified++;
            }
        }
        return (double) classified / unlabeled;
    }
}
