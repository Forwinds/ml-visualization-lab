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
@RequestMapping("/api/experiments/svm")
public class Svm {
    private static final String ALGORITHM = "svm";

    private final AlgorithmClient algorithmClient;
    private final ExperimentRepository experiments;

    public Svm(AlgorithmClient algorithmClient, ExperimentRepository experiments) {
        this.algorithmClient = algorithmClient;
        this.experiments = experiments;
    }

    @PostMapping("/step")
    public SvmStepResult step(@Valid @RequestBody SvmStepRequest request) {
        var labels = request.samples().stream().map(ExperimentSample::label).toList();
        if (labels.contains(null) || !labels.contains(0) || !labels.contains(1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SVM requires samples from both classes");
        }
        var result = algorithmClient.step("/svm/step", request, SvmStepResult.class);
        if (result.step() != request.step() || result.finished() == null || result.metric() == null
                || !Double.isFinite(result.metric()) || result.model() == null
                || result.scores() == null || result.scores().size() != request.samples().size()
                || result.margins() == null || result.margins().size() != request.samples().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid svm result");
        }
        return result;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExperimentRepository.Summary save(@Valid @RequestBody SvmStepRequest request) {
        return persist(request, null);
    }

    @PutMapping("/{id}")
    public ExperimentRepository.Summary update(@Valid @RequestBody SvmStepRequest request, @PathVariable long id) {
        return persist(request, id);
    }

    private ExperimentRepository.Summary persist(SvmStepRequest request, Long id) {
        var result = step(request);
        return experiments.save(id, ALGORITHM, request.step(), result.metric(), new SvmSnapshot(request, result));
    }

    @GetMapping
    public List<ExperimentRepository.Summary> history(@RequestParam(defaultValue = "public") String scope) {
        return experiments.list(ALGORITHM, scope);
    }

    @GetMapping("/{id}")
    public ExperimentRepository.Saved<SvmSnapshot> get(@PathVariable long id) {
        return experiments.find(ALGORITHM, id, SvmSnapshot.class)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found"));
    }
}
