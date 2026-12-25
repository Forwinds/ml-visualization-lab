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
@RequestMapping("/api/experiments/knn")
public class KNearestNeighbors {

    private static final String ALGORITHM = "knn";

    private final AlgorithmClient algorithmClient;
    private final ExperimentRepository experiments;

    public KNearestNeighbors(AlgorithmClient algorithmClient, ExperimentRepository experiments) {
        this.algorithmClient = algorithmClient;
        this.experiments = experiments;
    }

    @PostMapping("/step")
    public KNearestNeighborsStepResult classify(@Valid @RequestBody KNearestNeighborsStepRequest request) {
        var result = algorithmClient.step("/knn/step", request, KNearestNeighborsStepResult.class);
        if (!result.matches(request)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The ML service returned an invalid vote");
        }
        return result;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public KNearestNeighborsSummary save(@Valid @RequestBody KNearestNeighborsSnapshot snapshot) {
        return persist(snapshot, null);
    }

    @PutMapping("/{id}")
    public KNearestNeighborsSummary update(@Valid @RequestBody KNearestNeighborsSnapshot snapshot, @PathVariable long id) {
        return persist(snapshot, id);
    }

    private KNearestNeighborsSummary persist(KNearestNeighborsSnapshot snapshot, Long id) {
        return summary(experiments.save(id, ALGORITHM, snapshot.step(), snapshot.voteShare(), snapshot));
    }

    @GetMapping
    public List<KNearestNeighborsSummary> history(@RequestParam(defaultValue = "public") String scope) {
        return experiments.list(ALGORITHM, scope).stream().map(KNearestNeighbors::summary).toList();
    }

    @GetMapping("/{id}")
    public KNearestNeighborsSavedExperiment get(@PathVariable long id) {
        return experiments.find(ALGORITHM, id, KNearestNeighborsSnapshot.class)
                .map(record -> new KNearestNeighborsSavedExperiment(summary(record.summary()), record.snapshot()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found"));
    }

    private static KNearestNeighborsSummary summary(ExperimentRepository.Summary row) {
        return new KNearestNeighborsSummary(row.id(), row.createdAt(), row.step(), row.metricValue());
    }
}
