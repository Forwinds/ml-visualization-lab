package com.mllearning.platform.experiment;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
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
@RequestMapping("/api/experiments/{algorithm:svm|dbscan|pca}")
public class SvmDbscanPca {
    private final AlgorithmClient client;
    private final ExperimentRepository experiments;

    public SvmDbscanPca(AlgorithmClient client, ExperimentRepository experiments) {
        this.client = client;
        this.experiments = experiments;
    }

    @PostMapping("/step")
    public JsonNode step(@PathVariable String algorithm, @Valid @RequestBody RunRequest request) {
        boolean valid = switch (algorithm) {
            case "svm" -> request.samples().stream().anyMatch(sample -> Integer.valueOf(0).equals(sample.label()))
                    && request.samples().stream().anyMatch(sample -> Integer.valueOf(1).equals(sample.label()))
                    && request.samples().stream().noneMatch(sample -> sample.label() == null)
                    && request.step() <= 200 && within(request.penalty(), "0.1", "10");
            case "dbscan" -> request.step() <= request.samples().size() && within(request.epsilon(), "0.01", "2")
                    && request.minPoints() != null && request.minPoints() >= 2 && request.minPoints() <= request.samples().size();
            case "pca" -> request.step() <= 3;
            default -> false;
        };
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid experiment configuration");
        var result = client.step("/" + algorithm + "/step", request, JsonNode.class);
        if (result.path("step").asInt() != request.step() || !result.path("metric").isNumber()
                || !Double.isFinite(result.path("metric").asDouble()) || !result.path("finished").isBoolean()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid algorithm result");
        }
        return result;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExperimentRepository.Summary save(@PathVariable String algorithm, @Valid @RequestBody RunRequest request) {
        return persist(algorithm, request, null);
    }

    @PutMapping("/{id}")
    public ExperimentRepository.Summary update(@PathVariable String algorithm, @Valid @RequestBody RunRequest request, @PathVariable long id) {
        return persist(algorithm, request, id);
    }

    private ExperimentRepository.Summary persist(String algorithm, RunRequest request, Long id) {
        var result = step(algorithm, request);
        return experiments.save(id, algorithm, request.step(), result.path("metric").asDouble(), new Snapshot(request, result));
    }

    @GetMapping
    public List<ExperimentRepository.Summary> history(@PathVariable String algorithm, @RequestParam(defaultValue = "public") String scope) {
        return experiments.list(algorithm, scope);
    }

    @GetMapping("/{id}")
    public ExperimentRepository.Saved<Snapshot> get(@PathVariable String algorithm, @PathVariable long id) {
        return experiments.find(algorithm, id, Snapshot.class)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Experiment not found"));
    }

    private static boolean within(BigDecimal value, String minimum, String maximum) {
        return value != null && value.compareTo(new BigDecimal(minimum)) >= 0 && value.compareTo(new BigDecimal(maximum)) <= 0;
    }

    public record Sample(@NotNull @Valid ExperimentPoint point, @Min(0) @Max(1) Integer label) {}

    public record RunRequest(@NotNull @Size(min = 2, max = 100) List<@NotNull @Valid Sample> samples,
                             @Min(1) @Max(200) int step, BigDecimal penalty, BigDecimal epsilon, Integer minPoints) {}

    public record Snapshot(RunRequest request, JsonNode result) {}
}
