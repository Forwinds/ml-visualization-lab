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
@RequestMapping("/api/experiments/pca")
public class Pca {
    private static final String ALGORITHM = "pca";

    private final AlgorithmClient algorithmClient;
    private final ExperimentRepository experiments;

    public Pca(AlgorithmClient algorithmClient, ExperimentRepository experiments) {
        this.algorithmClient = algorithmClient;
        this.experiments = experiments;
    }

    @PostMapping("/step")
    public PcaStepResult step(@Valid @RequestBody PcaStepRequest request) {
        var result = algorithmClient.step("/pca/step", request, PcaStepResult.class);
        if (result.step() != request.step() || result.finished() == null || result.metric() == null
                || !Double.isFinite(result.metric()) || result.mean() == null || result.axis() == null
                || result.covariance() == null || result.coordinates() == null
                || result.coordinates().size() != request.samples().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid pca result");
        }
        return result;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExperimentRepository.Summary save(@Valid @RequestBody PcaStepRequest request) {
        return persist(request, null);
    }

    @PutMapping("/{id}")
    public ExperimentRepository.Summary update(@Valid @RequestBody PcaStepRequest request, @PathVariable long id) {
        return persist(request, id);
    }

    private ExperimentRepository.Summary persist(PcaStepRequest request, Long id) {
        var result = step(request);
        return experiments.save(id, ALGORITHM, request.step(), result.metric(), new PcaSnapshot(request, result));
    }

    @GetMapping
    public List<ExperimentRepository.Summary> history(@RequestParam(defaultValue = "public") String scope) {
        return experiments.list(ALGORITHM, scope);
    }

    @GetMapping("/{id}")
    public ExperimentRepository.Saved<PcaSnapshot> get(@PathVariable long id) {
        return experiments.find(ALGORITHM, id, PcaSnapshot.class)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found"));
    }
}
