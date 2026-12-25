package com.mllearning.platform.experiment;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/experiments/logistic-regression")
public class LogisticRegression {
    private static final String ALGORITHM = "logistic-regression";

    private final AlgorithmClient algorithmClient;
    private final ExperimentRepository experiments;

    public LogisticRegression(AlgorithmClient algorithmClient, ExperimentRepository experiments) {
        this.algorithmClient = algorithmClient;
        this.experiments = experiments;
    }

    @PostMapping("/step")
    public LogisticRegressionResult step(@Valid @RequestBody LogisticRegressionRequest request) {
        return calculate(request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LogisticRegressionSummary save(@Valid @RequestBody LogisticRegressionRequest request) {
        return persist(request, null);
    }

    @PutMapping("/{id}")
    public LogisticRegressionSummary update(@Valid @RequestBody LogisticRegressionRequest request, @PathVariable long id) {
        return persist(request, id);
    }

    private LogisticRegressionSummary persist(LogisticRegressionRequest request, Long id) {
        var result = calculate(request);
        return summary(experiments.save(id, ALGORITHM, request.step(), result.loss(), new LogisticRegressionSnapshot(request, result)));
    }

    @GetMapping
    public List<LogisticRegressionSummary> history(@RequestParam(defaultValue = "public") String scope) {
        return experiments.list(ALGORITHM, scope).stream().map(LogisticRegression::summary).toList();
    }

    @GetMapping("/{id}")
    public LogisticRegressionSavedExperiment get(@PathVariable long id) {
        return experiments.find(ALGORITHM, id, LogisticRegressionSnapshot.class)
                .map(record -> new LogisticRegressionSavedExperiment(summary(record.summary()), record.snapshot()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found"));
    }

    private LogisticRegressionResult calculate(LogisticRegressionRequest request) {
        var result = algorithmClient.step("/logistic-regression/step", request, LogisticRegressionResult.class);
        if (result.model() == null || !result.model().finite() || result.previousModel() == null
                || !result.previousModel().finite() || !Double.isFinite(result.loss()) || result.loss() < 0
                || !Double.isFinite(result.previousLoss()) || result.previousLoss() < 0
                || !(result.accuracy() >= 0 && result.accuracy() <= 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The ML service returned invalid logistic regression data");
        }
        return result;
    }

    private static LogisticRegressionSummary summary(ExperimentRepository.Summary row) {
        return new LogisticRegressionSummary(row.id(), row.createdAt(), row.step(), row.metricValue());
    }

    public record LogisticRegressionSample(@NotNull @Valid ExperimentPoint point, @NotNull @Min(0) @Max(1) Integer label) {}

    public record LogisticRegressionRequest(
            @NotNull @Size(min = 2, max = 100) List<@NotNull @Valid LogisticRegressionSample> samples,
            @Min(1) @Max(1000) int step
    ) {
        @JsonIgnore
        @AssertTrue
        public boolean isConfigurationValid() {
            if (samples == null) return true;
            var labels = samples.stream().filter(sample -> sample != null).map(LogisticRegressionSample::label).toList();
            return labels.contains(0) && labels.contains(1);
        }
    }

    public record LogisticRegressionModel(double wx, double wy, double bias) {
        boolean finite() {
            return Double.isFinite(wx) && Double.isFinite(wy) && Double.isFinite(bias);
        }
    }

    public record LogisticRegressionResult(LogisticRegressionModel model, LogisticRegressionModel previousModel,
                                           double loss, double previousLoss, double accuracy) {}

    public record LogisticRegressionSummary(long id, Instant createdAt, int step, double loss) {}

    public record LogisticRegressionSnapshot(LogisticRegressionRequest request, LogisticRegressionResult result) {}

    public record LogisticRegressionSavedExperiment(LogisticRegressionSummary summary, LogisticRegressionSnapshot snapshot) {}
}
