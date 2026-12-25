package com.mllearning.platform.experiment;

import java.util.List;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record KNearestNeighborsStepRequest(
        @NotNull @Size(min = 2, max = 100) List<@NotNull @Valid KNearestNeighborsSample> samples,
        @Valid ExperimentPoint query,
        @Min(1) @Max(9) int k,
        @Min(2) @Max(6) Integer classCount,
        @Size(min = 1, max = 30) List<@NotNull @Valid ExperimentPoint> queries
) {
    public int effectiveClassCount() {
        return classCount == null ? 3 : classCount;
    }

    @AssertTrue
    @JsonIgnore
    public boolean isSampleSetSuitable() {
        if (samples == null) return true;
        var labels = samples.stream().filter(Objects::nonNull).map(KNearestNeighborsSample::label)
                .filter(Objects::nonNull).distinct().toList();
        return k <= samples.size() && labels.size() >= 2
                && labels.stream().allMatch(label -> label >= 0 && label < effectiveClassCount());
    }

    @AssertTrue
    @JsonIgnore
    public boolean isQueryShapeValid() {
        return (query != null) != (queries != null);
    }
}
