package com.mllearning.platform.experiment;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

public record KNearestNeighborsPrediction(List<Integer> neighbors, List<Integer> votes, Integer prediction) {

    public boolean matches(KNearestNeighborsStepRequest request) {
        int classCount = request.effectiveClassCount();
        if (classCount < 2 || classCount > 6 || request.samples() == null || request.k() < 1
                || neighbors == null || neighbors.size() != request.k() || votes == null
                || prediction == null || prediction < 0 || prediction >= classCount) {
            return false;
        }

        int[] counts = new int[classCount];
        var seen = new HashSet<Integer>();
        for (Integer index : neighbors) {
            if (index == null || index < 0 || index >= request.samples().size() || !seen.add(index)) return false;
            var sample = request.samples().get(index);
            if (sample == null || sample.label() == null || sample.label() < 0 || sample.label() >= classCount) return false;
            counts[sample.label()]++;
        }

        return votes.equals(Arrays.stream(counts).boxed().toList())
                && counts[prediction] == Arrays.stream(counts).max().orElseThrow();
    }

    public double voteShare(int k) {
        return votes.get(prediction) / (double) k;
    }
}
