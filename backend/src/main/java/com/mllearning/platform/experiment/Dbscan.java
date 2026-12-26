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
@RequestMapping("/api/experiments/dbscan")
public class Dbscan {
    private static final String ALGORITHM = "dbscan";

    private final AlgorithmClient algorithmClient;
    private final ExperimentRepository experiments;

    public Dbscan(AlgorithmClient algorithmClient, ExperimentRepository experiments) {
        this.algorithmClient = algorithmClient;
        this.experiments = experiments;
    }

    @PostMapping("/step")
    public DbscanStepResult step(@Valid @RequestBody DbscanStepRequest request) {
        int count = request.samples().size();
        if (request.step() > count || request.minPoints() > count) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Step and MinPts cannot exceed sample count");
        }
        var result = algorithmClient.step("/dbscan/step", request, DbscanStepResult.class);
        if (result.step() != request.step() || result.finished() == null || result.metric() == null
                || result.current() == null || result.current() < 0 || result.current() >= count
                || result.neighbors() == null || result.neighbors().size() != count
                || result.clusters() == null || result.clusters().size() != count
                || result.kinds() == null || result.kinds().size() != count || result.frontier() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid dbscan result");
        }
        return result;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExperimentRepository.Summary save(@Valid @RequestBody DbscanStepRequest request) {
        return persist(request, null);
    }

    @PutMapping("/{id}")
    public ExperimentRepository.Summary update(@Valid @RequestBody DbscanStepRequest request, @PathVariable long id) {
        return persist(request, id);
    }

    private ExperimentRepository.Summary persist(DbscanStepRequest request, Long id) {
        var result = step(request);
        return experiments.save(id, ALGORITHM, request.step(), result.metric(), new DbscanSnapshot(request, result));
    }

    @GetMapping
    public List<ExperimentRepository.Summary> history(@RequestParam(defaultValue = "public") String scope) {
        return experiments.list(ALGORITHM, scope);
    }

    @GetMapping("/{id}")
    public ExperimentRepository.Saved<DbscanSnapshot> get(@PathVariable long id) {
        return experiments.find(ALGORITHM, id, DbscanSnapshot.class)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found"));
    }
}
