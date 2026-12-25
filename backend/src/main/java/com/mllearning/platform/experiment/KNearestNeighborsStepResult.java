package com.mllearning.platform.experiment;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record KNearestNeighborsStepResult(
        List<Integer> neighbors,
        List<Integer> votes,
        Integer prediction,
        List<KNearestNeighborsPrediction> predictions
) {
    public boolean matches(KNearestNeighborsStepRequest request) {
        if (request.queries() == null) {
            return predictions == null && singlePrediction().matches(request);
        }
        return neighbors == null && votes == null && prediction == null
                && predictions != null && predictions.size() == request.queries().size()
                && predictions.stream().allMatch(result -> result != null && result.matches(request));
    }

    public double averageVoteShare(int k) {
        return predictions == null ? singlePrediction().voteShare(k)
                : predictions.stream().mapToDouble(result -> result.voteShare(k)).average().orElseThrow();
    }

    private KNearestNeighborsPrediction singlePrediction() {
        return new KNearestNeighborsPrediction(neighbors, votes, prediction);
    }
}
