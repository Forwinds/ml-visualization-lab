package com.mllearning.platform.experiment;

import java.util.List;

public record DbscanStepResult(
        List<List<Integer>> neighbors, List<Integer> clusters, List<String> kinds,
        Integer current, List<Integer> frontier, Integer metric, int step, Boolean finished
) {}
