package com.mllearning.platform.experiment;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record KNearestNeighborsSnapshot(
        @NotNull @Valid KNearestNeighborsStepRequest request,
        @NotNull KNearestNeighborsStepResult result,
        @Min(1) int step
) {
    @AssertTrue
    @JsonIgnore
    public boolean isResultConsistent() {
        return request == null || result == null || result.matches(request);
    }

    public double voteShare() {
        return result.averageVoteShare(request.k());
    }
}
