package io.github.rrezartprebreza.evalbaseline.junit;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class EvalTrialValidationTest {

    @Test void invalidCostsDoNotChangeTrialTotal() {
        EvalTrial trial = new EvalTrial(0, 1);
        trial.addCost(0.25);
        for (double v : new double[] {Double.NaN, Double.POSITIVE_INFINITY, -1}) {
            assertThrows(IllegalArgumentException.class, () -> trial.addCost(v));
            assertEquals(0.25, trial.cost());
        }
        trial.addCost(Double.MAX_VALUE);
        assertThrows(IllegalArgumentException.class, () -> trial.addCost(Double.MAX_VALUE));
        assertEquals(Double.MAX_VALUE, trial.cost());
    }

}
