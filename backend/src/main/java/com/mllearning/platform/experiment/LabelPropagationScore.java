package com.mllearning.platform.experiment;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public record LabelPropagationScore(List<BigDecimal> values) {
    @JsonCreator
    public static LabelPropagationScore fromJson(@JsonProperty("values") List<BigDecimal> values,
                                                @JsonProperty("a") BigDecimal a, @JsonProperty("b") BigDecimal b) {
        // Experiments saved before class counts stored their two scores as a and b.
        return new LabelPropagationScore(values == null ? Arrays.asList(a, b) : values);
    }

    public boolean withinBounds(int classCount) {
        return values != null && values.size() == classCount && values.stream().allMatch(LabelPropagationScore::inRange);
    }

    public boolean hasWinner() {
        double highest = values.stream().mapToDouble(BigDecimal::doubleValue).max().orElse(0);
        return highest > 1e-9 && values.stream().filter(value -> highest - value.doubleValue() <= 1e-9).count() == 1;
    }

    public boolean matchesSeed(Integer label) {
        if (label == null) return true;
        if (label < 0 || label >= values.size()) return false;
        for (int index = 0; index < values.size(); index++) {
            var expected = index == label ? BigDecimal.ONE : BigDecimal.ZERO;
            if (values.get(index).compareTo(expected) != 0) return false;
        }
        return true;
    }

    private static boolean inRange(BigDecimal value) {
        return value != null && value.signum() >= 0 && value.compareTo(BigDecimal.ONE) <= 0;
    }
}
