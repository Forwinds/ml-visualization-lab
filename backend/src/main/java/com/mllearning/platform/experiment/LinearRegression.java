package com.mllearning.platform.experiment;

import java.util.List;

import jakarta.validation.Valid;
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
@RequestMapping("/api/experiments")
public class LinearRegression {

    private static final String ALGORITHM = "linear-regression";

    private final AlgorithmClient algorithmClient;
    private final ExperimentRepository experiments;

    public LinearRegression(AlgorithmClient algorithmClient, ExperimentRepository experiments) {
        this.algorithmClient = algorithmClient;
        this.experiments = experiments;
    }

    @PostMapping("/linear-regression/step")
    public LinearRegressionStepResult fitStep(@Valid @RequestBody LinearRegressionStepRequest request) {
        var result = algorithmClient.step("/linear-regression/step", request, LinearRegressionStepResult.class);
        if (result.line() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The ML service did not return a line");
        }
        return result;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LinearRegressionSummary save(@Valid @RequestBody LinearRegressionSnapshot snapshot) {
        return persist(snapshot, null);
    }

    @PutMapping("/{id}")
    public LinearRegressionSummary update(@Valid @RequestBody LinearRegressionSnapshot snapshot, @PathVariable long id) {
        return persist(snapshot, id);
    }

    private LinearRegressionSummary persist(LinearRegressionSnapshot snapshot, Long id) {
        return summary(experiments.save(id, ALGORITHM, snapshot.step(), snapshot.mse().doubleValue(), snapshot));
    }

    @GetMapping
    public List<LinearRegressionSummary> history(@RequestParam(defaultValue = "public") String scope) {
        return experiments.list(ALGORITHM, scope).stream().map(LinearRegression::summary).toList();
    }

    @GetMapping("/{id:[+-]?\\d+}")
    public LinearRegressionSavedExperiment get(@PathVariable long id) {
        return experiments.find(ALGORITHM, id, LinearRegressionSnapshot.class)
                .map(record -> new LinearRegressionSavedExperiment(summary(record.summary()), record.snapshot()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found"));
    }

    private static LinearRegressionSummary summary(ExperimentRepository.Summary row) {
        return new LinearRegressionSummary(row.id(), row.createdAt(), row.step(), row.metricValue());
    }
}
