package com.mllearning.platform.experiment;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DecisionTreeStepRequest(
        @NotNull @Size(min = 2, max = 100) List<@NotNull @Valid DecisionTreeSample> samples,
        @Min(1) @Max(99) int step
) {
    public record DecisionTreeSample(@NotNull @Valid ExperimentPoint point, @Min(0) @Max(1) @NotNull Integer label) {}

    @JsonIgnore
    @AssertTrue
    public boolean isConfigurationValid() {
        if (samples == null) return true;
        var labels = samples.stream().filter(sample -> sample != null).map(DecisionTreeSample::label).toList();
        return step < samples.size() && labels.contains(0) && labels.contains(1);
    }
}
