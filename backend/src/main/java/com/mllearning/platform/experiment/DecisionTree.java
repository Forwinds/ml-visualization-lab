package com.mllearning.platform.experiment;

import java.time.Instant;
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
@RequestMapping("/api/experiments/decision-tree")
public class DecisionTree {
    private static final String ALGORITHM = "decision-tree";

    private final AlgorithmClient algorithmClient;
    private final ExperimentRepository experiments;

    public DecisionTree(AlgorithmClient algorithmClient, ExperimentRepository experiments) {
        this.algorithmClient = algorithmClient;
        this.experiments = experiments;
    }

    @PostMapping("/step")
    public DecisionTreeStepResult step(@Valid @RequestBody DecisionTreeStepRequest request) {
        return calculate(request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DecisionTreeSummary save(@Valid @RequestBody DecisionTreeStepRequest request) {
        return persist(request, null);
    }

    @PutMapping("/{id}")
    public DecisionTreeSummary update(@Valid @RequestBody DecisionTreeStepRequest request, @PathVariable long id) {
        return persist(request, id);
    }

    private DecisionTreeSummary persist(DecisionTreeStepRequest request, Long id) {
        var result = calculate(request);
        if (result.cuts().size() != request.step()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No cut exists at the requested step");
        }
        return summary(experiments.save(id, ALGORITHM, request.step(), result.accuracy(), new DecisionTreeSnapshot(request, result)));
    }

    @GetMapping
    public List<DecisionTreeSummary> history(@RequestParam(defaultValue = "public") String scope) {
        return experiments.list(ALGORITHM, scope).stream().map(DecisionTree::summary).toList();
    }

    @GetMapping("/{id}")
    public DecisionTreeSavedExperiment get(@PathVariable long id) {
        return experiments.find(ALGORITHM, id, DecisionTreeSnapshot.class)
                .map(record -> new DecisionTreeSavedExperiment(summary(record.summary()), record.snapshot()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found"));
    }

    private DecisionTreeStepResult calculate(DecisionTreeStepRequest request) {
        var result = algorithmClient.step("/decision-tree/step", request, DecisionTreeStepResult.class);
        if (!result.matches(request)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The ML service returned invalid tree data");
        }
        return result;
    }

    private static DecisionTreeSummary summary(ExperimentRepository.Summary row) {
        return new DecisionTreeSummary(row.id(), row.createdAt(), row.step(), row.metricValue());
    }

    public record DecisionTreeSummary(long id, Instant createdAt, int step, double accuracy) {}

    public record DecisionTreeSnapshot(DecisionTreeStepRequest request, DecisionTreeStepResult result) {}

    public record DecisionTreeSavedExperiment(DecisionTreeSummary summary, DecisionTreeSnapshot snapshot) {}
}
