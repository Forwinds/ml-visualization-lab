package com.mllearning.platform.experiment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ExperimentSample(@NotNull @Valid ExperimentPoint point, @Min(0) @Max(1) Integer label) {}
