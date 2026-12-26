package com.mllearning.platform.experiment;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Older snapshots use one request shape containing the other algorithms' parameters.
@JsonIgnoreProperties(ignoreUnknown = true)
public record SvmStepRequest(
        @NotNull @Size(min = 2, max = 100) List<@NotNull @Valid ExperimentSample> samples,
        @Min(1) @Max(200) int step,
        @NotNull @DecimalMin("0.1") @DecimalMax("10") BigDecimal penalty
) {}
