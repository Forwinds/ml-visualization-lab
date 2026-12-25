package com.mllearning.platform.experiment;

import java.util.List;
import java.util.stream.IntStream;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LabelPropagationStepRequest(
        @NotNull @Size(min = 3, max = 100) List<@NotNull @Valid LabelPropagationPoint> points,
        @Min(1) @Max(9) int k,
        @Min(2) @Max(6) Integer classCount,
        @Size(min = 3, max = 100) List<@NotNull LabelPropagationScore> scores
) {
    public LabelPropagationStepRequest {
        if (classCount == null) classCount = 2;
    }

    @AssertTrue
    @JsonIgnore
    public boolean isConfigurationValid() {
        if (points == null) return true;
        var labels = points.stream().filter(point -> point != null).map(LabelPropagationPoint::label).toList();
        return classCount >= 2 && classCount <= 6 && k < points.size() && labels.contains(null)
                && labels.stream().allMatch(label -> label == null || (label >= 0 && label < classCount))
                && IntStream.range(0, classCount).allMatch(labels::contains)
                && (scores == null || (scores.size() == points.size()
                        && scores.stream().allMatch(score -> score != null && score.withinBounds(classCount))));
    }
}
