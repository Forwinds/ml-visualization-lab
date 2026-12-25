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
@RequestMapping("/api/experiments/k-means")
public class KMeans {

    private static final String ALGORITHM = "k-means";

    private final AlgorithmClient algorithmClient;
    private final ExperimentRepository experiments;

    public KMeans(AlgorithmClient algorithmClient, ExperimentRepository experiments) {
        this.algorithmClient = algorithmClient;
        this.experiments = experiments;
    }

    @PostMapping("/step")
    public KMeansStepResult step(@Valid @RequestBody KMeansStepRequest request) {
        var result = algorithmClient.step("/k-means/step", request, KMeansStepResult.class);
        if (result.centers() == null || result.centers().size() != request.centers().size()
                || result.assignments() == null || result.assignments().size() != request.points().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The ML service returned an invalid cluster state");
        }
        return result;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public KMeansSummary save(@Valid @RequestBody KMeansSnapshot snapshot) {
        return persist(snapshot, null);
    }

    @PutMapping("/{id}")
    public KMeansSummary update(@Valid @RequestBody KMeansSnapshot snapshot, @PathVariable long id) {
        return persist(snapshot, id);
    }

    private KMeansSummary persist(KMeansSnapshot snapshot, Long id) {
        return summary(experiments.save(id, ALGORITHM, snapshot.step(), snapshot.inertia().doubleValue(), snapshot));
    }

    @GetMapping
    public List<KMeansSummary> history(@RequestParam(defaultValue = "public") String scope) {
        return experiments.list(ALGORITHM, scope).stream().map(KMeans::summary).toList();
    }

    @GetMapping("/{id}")
    public KMeansSavedExperiment get(@PathVariable long id) {
        return experiments.find(ALGORITHM, id, KMeansSnapshot.class)
                .map(record -> new KMeansSavedExperiment(summary(record.summary()), record.snapshot()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found"));
    }

    private static KMeansSummary summary(ExperimentRepository.Summary row) {
        return new KMeansSummary(row.id(), row.createdAt(), row.step(), row.metricValue());
    }
}
