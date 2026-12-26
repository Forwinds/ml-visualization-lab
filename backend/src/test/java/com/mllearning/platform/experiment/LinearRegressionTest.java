package com.mllearning.platform.experiment;

import java.math.BigDecimal;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LinearRegressionTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private static final String LEGACY = """
            {"points":[{"x":-0.5,"y":-0.5},{"x":0.5,"y":0.5}],
             "line":{"slope":0.1,"intercept":0},"previousLine":{"slope":0,"intercept":0},
             "step":1,"mse":0.2025,"previousMse":0.25}
            """;

    @Test
    void legacySnapshotUsesOriginalLearningRate() throws Exception {
        var snapshot = mapper.readValue(LEGACY, LinearRegressionSnapshot.class);
        assertEquals(new BigDecimal("0.2"), snapshot.learningRate());
    }

    @Test
    void customRateSurvivesSnapshotRoundTrip() throws Exception {
        var json = mapper.readValue(LEGACY, com.fasterxml.jackson.databind.node.ObjectNode.class);
        json.put("learningRate", 0.35);
        var snapshot = mapper.treeToValue(json, LinearRegressionSnapshot.class);
        assertEquals(new BigDecimal("0.35"), snapshot.learningRate());
        assertEquals(snapshot, mapper.readValue(mapper.writeValueAsString(snapshot), LinearRegressionSnapshot.class));
    }

    @Test
    void stepRequiresRateAndBothModelsEnforceBounds() throws Exception {
        var s = mapper.readValue(LEGACY, LinearRegressionSnapshot.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var missing = new LinearRegressionStepRequest(s.points(), s.line(), null);
            assertEquals(1, validator.validate(missing).size());
            for (var value : new String[]{"0.01", "0.35", "0.5", "0", "0.51"}) {
                var rate = new BigDecimal(value);
                var step = new LinearRegressionStepRequest(s.points(), s.line(), rate);
                var snapshot = new LinearRegressionSnapshot(s.points(), s.line(), s.previousLine(),
                        s.step(), s.mse(), s.previousMse(), rate);
                boolean valid = !value.equals("0") && !value.equals("0.51");
                assertEquals(valid, validator.validate(step).isEmpty(), value);
                assertEquals(valid, validator.validate(snapshot).isEmpty(), value);
            }
            assertTrue(validator.validate(s).isEmpty());
        }
    }
}
