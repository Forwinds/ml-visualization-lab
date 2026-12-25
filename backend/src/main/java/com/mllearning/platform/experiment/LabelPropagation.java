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
@RequestMapping("/api/experiments/label-propagation")
public class LabelPropagation {
    private static final String ALGORITHM = "label-propagation";

    private final AlgorithmClient algorithmClient;
    private final ExperimentRepository experiments;

    public LabelPropagation(AlgorithmClient algorithmClient, ExperimentRepository experiments) {
        this.algorithmClient = algorithmClient;
        this.experiments = experiments;
    }

    @PostMapping("/step")
    public LabelPropagationStepResult step(@Valid @RequestBody LabelPropagationStepRequest request) {
        var result = algorithmClient.step("/label-propagation/step", request, LabelPropagationStepResult.class);
        if (!result.matches(request)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The ML service returned invalid propagation data");
        }
        return result;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LabelPropagationSummary save(@Valid @RequestBody LabelPropagationSnapshot snapshot) {
        return persist(snapshot, null);
    }

    @PutMapping("/{id}")
    public LabelPropagationSummary update(@Valid @RequestBody LabelPropagationSnapshot snapshot, @PathVariable long id) {
        return persist(snapshot, id);
    }

    private LabelPropagationSummary persist(LabelPropagationSnapshot snapshot, Long id) {
        var coverage = snapshot.result().coverage(snapshot.request().points());
        return summary(experiments.save(id, ALGORITHM, snapshot.step(), coverage, snapshot));
    }

    @GetMapping
    public List<LabelPropagationSummary> history(@RequestParam(defaultValue = "public") String scope) {
        return experiments.list(ALGORITHM, scope).stream().map(LabelPropagation::summary).toList();
    }

    @GetMapping("/{id}")
    public LabelPropagationSavedExperiment get(@PathVariable long id) {
        return experiments.find(ALGORITHM, id, LabelPropagationSnapshot.class)
                .map(record -> new LabelPropagationSavedExperiment(summary(record.summary()), record.snapshot()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found"));
    }

    private static LabelPropagationSummary summary(ExperimentRepository.Summary row) {
        return new LabelPropagationSummary(row.id(), row.createdAt(), row.step(), row.metricValue());
    }
}
