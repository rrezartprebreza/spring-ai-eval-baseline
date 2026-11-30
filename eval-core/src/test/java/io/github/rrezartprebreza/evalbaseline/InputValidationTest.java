package io.github.rrezartprebreza.evalbaseline;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class InputValidationTest {

    @Test void rejectsInvalidThresholds() {
        for (double v : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, -1}) {
            assertThrows(IllegalArgumentException.class, () -> RegressionCheck.Options.defaults().withAlpha(v));
            assertThrows(IllegalArgumentException.class, () -> RegressionCheck.Options.defaults().withMinDrop(v));
            assertThrows(IllegalArgumentException.class, () -> RegressionCheck.Options.defaults().withMaxLatencyFactor(v));
            assertThrows(IllegalArgumentException.class, () -> RegressionCheck.Options.defaults().withMaxCostPerRun(v));
        }
        assertThrows(IllegalArgumentException.class, () -> RegressionCheck.Options.defaults().withAlpha(0));
        assertThrows(IllegalArgumentException.class, () -> RegressionCheck.Options.defaults().withAlpha(1));
        assertThrows(IllegalArgumentException.class, () -> RegressionCheck.Options.defaults().withMinDrop(1.1));
        assertDoesNotThrow(() -> new RegressionCheck.Options(.05, 0, 0, 0));
        assertDoesNotThrow(() -> RegressionCheck.Options.defaults().withMinDrop(1));
    }
    @Test void rejectsInvalidMeasurements() {
        for (double v : new double[] {Double.NaN, Double.POSITIVE_INFINITY, -1}) {
            assertThrows(IllegalArgumentException.class, () -> new CaseResult("a", 1, 1, 0, v));
            assertThrows(IllegalArgumentException.class, () -> CostRecorder.add(v));
        }
        assertThrows(IllegalArgumentException.class, () -> new CaseResult("a\rb", 1, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CaseResult("a", 1, 1, -2, 0));
        assertDoesNotThrow(() -> new CaseResult("a", 1, 1, -1, 0));
    }
    @Test void costOverflowDoesNotCorruptAccumulatedCost() {
        CostRecorder.start();
        try {
            CostRecorder.add(Double.MAX_VALUE);
            assertThrows(IllegalArgumentException.class, () -> CostRecorder.add(Double.MAX_VALUE));
        } finally {
            assertEquals(Double.MAX_VALUE, CostRecorder.stop());
        }
    }
    @Test void invalidBaselineCostReportsFileAndLine(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var file = dir.resolve("baseline.tsv");
        java.nio.file.Files.writeString(file, "a\t1\t1\t0\tNaN\n");
        var error = assertThrows(java.io.IOException.class, () -> Baseline.read(file));
        assertTrue(error.getMessage().contains("line 1"));
        assertTrue(error.getMessage().contains("totalCost"));
    }

}
