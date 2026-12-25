package com.mllearning.platform.experiment;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record LabelPropagationSnapshot(
        @NotNull @Valid LabelPropagationStepRequest request,
        @NotNull LabelPropagationStepResult result,
        @Min(1) int step
) {
    @AssertTrue
    @JsonIgnore
    public boolean isResultConsistent() {
        return request == null || result == null || result.matches(request);
    }
}
