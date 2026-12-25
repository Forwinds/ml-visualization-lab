package com.mllearning.platform.experiment;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/me/experiments/{algorithm:linear-regression|knn|decision-tree|logistic-regression|svm|k-means|dbscan|pca|label-propagation}")
public class PersonalExperiments {
    private final ExperimentRepository experiments;

    public PersonalExperiments(ExperimentRepository experiments) {
        this.experiments = experiments;
    }

    @GetMapping
    public ExperimentRepository.Page list(@PathVariable String algorithm, @RequestParam(defaultValue = "1") int page) {
        if (page < 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return experiments.personalPage(algorithm, page);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String algorithm, @PathVariable long id) {
        experiments.deletePersonal(algorithm, id);
    }
}
