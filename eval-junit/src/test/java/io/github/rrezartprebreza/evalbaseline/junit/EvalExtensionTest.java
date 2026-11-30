package io.github.rrezartprebreza.evalbaseline.junit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import io.github.rrezartprebreza.evalbaseline.Baseline;
import io.github.rrezartprebreza.evalbaseline.CaseResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.junit.platform.testkit.engine.Events;

class EvalExtensionTest {

    static final AtomicInteger CALLS = new AtomicInteger();

    /** Passes on every second run: a 50% pass rate. */
    static class HalfPassing {
        @EvalTest(runs = 10)
        void flaky(EvalTrial trial) {
            CALLS.incrementAndGet();
            trial.addCost(0.001);
            trial.check(trial.runIndex() % 2 == 0, "odd run");
        }
    }

    /** Uses a plain assertion, as most users will. */
    static class AlwaysPassing {
        @EvalTest(runs = 4, caseId = "always")
        void stable() {
            CALLS.incrementAndGet();
            assertTrue(true);
        }
    }

    /** Every run crashes: a broken test, not a weak model. */
    static class Broken {
        @EvalTest(runs = 3)
        void crashes() {
            throw new IllegalStateException("no recording");
        }
    }

    static class PartlyBroken {
        @EvalTest(runs = 3)
        void mixed(EvalTrial trial) {
            if (trial.runIndex() == 1) throw new IllegalArgumentException("provider unavailable");
        }
    }

    static class ParallelBroken {
        @EvalTest(runs = 4, parallel = 2)
        void mixed(EvalTrial trial) {
            if (trial.runIndex() == 1) throw new IllegalArgumentException("provider unavailable");
        }
    }

    static class ExpectedErrors {
        @EvalTest(runs = 3, failOnError = false)
        void mixed(EvalTrial trial) {
            if (trial.runIndex() == 1) throw new IllegalStateException("timeout");
        }
    }

    static class InvalidParallelism {
        @EvalTest(parallel = 0)
        void invalid() { CALLS.incrementAndGet(); }
    }

    static class TwoCases {
        @EvalTest(runs = 1) void firstCase() { }
        @EvalTest(runs = 1) void secondCase() { }
    }

    static class FatalTrial {
        @EvalTest(runs = 3, failOnError = false)
        void fatal() {
            CALLS.incrementAndGet();
            throw new LinkageError("broken dependency");
        }
    }

    @TempDir
    Path dir;

    @BeforeEach
    void settings() {
        CALLS.set(0);
        System.setProperty("eval.baseline-dir", dir.resolve("baselines").toString());
        System.setProperty("eval.report-dir", dir.resolve("reports").toString());
    }

    @AfterEach
    void clear() {
        System.clearProperty("eval.baseline-dir");
        System.clearProperty("eval.report-dir");
        System.clearProperty("eval.update-baseline");
        System.clearProperty("eval.require-baseline");
    }

    private static Events run(Class<?> c) {
        return EngineTestKit.engine("junit-jupiter").selectors(selectClass(c)).execute().testEvents();
    }

    private static Throwable failure(Events events) {
        return events.failed().stream().findFirst().orElseThrow()
                .getRequiredPayload(TestExecutionResult.class).getThrowable().orElseThrow();
    }

    @Test
    void runsTheMethodManyTimesAndPassesWithoutBaseline() throws Exception {
        run(HalfPassing.class).assertStatistics(s -> s.started(1).succeeded(1));
        assertEquals(10, CALLS.get());
        String report = Files.readString(dir.resolve("reports/HalfPassing.md"));
        assertTrue(report.contains("50%"), report);
        assertTrue(report.contains("NEW"), report);
    }

    @Test
    void failsWhenThePassRateDropsAgainstTheBaseline() throws Exception {
        Baseline.of(List.of(new CaseResult("flaky", 10, 10, -1, 0)))
                .write(dir.resolve("baselines/HalfPassing.tsv"));
        Events events = run(HalfPassing.class);
        events.assertStatistics(s -> s.failed(1));
        assertTrue(failure(events).getMessage().contains("PASS_RATE_DROP"));
    }

    @Test
    void updateFlagWritesTheBaseline() throws Exception {
        System.setProperty("eval.update-baseline", "true");
        run(HalfPassing.class).assertStatistics(s -> s.succeeded(1));
        CaseResult saved = Baseline.read(dir.resolve("baselines/HalfPassing.tsv")).get("flaky").orElseThrow();
        assertEquals(5, saved.passes());
        assertEquals(0.01, saved.totalCost(), 1e-9);
    }

    @Test
    void usesTheGivenCaseId() throws Exception {
        System.setProperty("eval.update-baseline", "true");
        run(AlwaysPassing.class).assertStatistics(s -> s.succeeded(1));
        assertEquals(4, CALLS.get());
        assertTrue(Baseline.read(dir.resolve("baselines/AlwaysPassing.tsv")).get("always").isPresent());
    }

    @Test
    void brokenTestFailsWithItsOwnError() {
        Events events = run(Broken.class);
        events.assertStatistics(s -> s.failed(1));
        assertTrue(failure(events) instanceof IllegalStateException);
    }
    @Test
    void strictModeRejectsMissingCaseAndWritesReport() throws Exception {
        System.setProperty("eval.require-baseline", "true");
        Baseline.of(List.of(new CaseResult("other", 4, 4, -1, 0)))
                .write(dir.resolve("baselines/AlwaysPassing.tsv"));
        Events events = run(AlwaysPassing.class);
        events.assertStatistics(s -> s.failed(1));
        assertTrue(failure(events).getMessage().contains("MISSING_BASELINE"));
        assertTrue(Files.readString(dir.resolve("reports/AlwaysPassing.md")).contains("MISSING_BASELINE"));
    }

    @Test
    void strictModeCanBootstrapAndThenVerifyBaseline() {
        System.setProperty("eval.require-baseline", "true");
        System.setProperty("eval.update-baseline", "true");
        run(AlwaysPassing.class).assertStatistics(s -> s.succeeded(1));
        System.clearProperty("eval.update-baseline");
        run(AlwaysPassing.class).assertStatistics(s -> s.succeeded(1));
    }

    @Test
    void partialInfrastructureErrorsFailAndNeverUpdateBaseline() {
        System.setProperty("eval.update-baseline", "true");
        for (Class<?> type : List.of(PartlyBroken.class, ParallelBroken.class)) {
            Events events = run(type);
            events.assertStatistics(s -> s.failed(1));
            Throwable error = failure(events);
            assertTrue(error.getMessage().contains("unexpected trial errors"));
            assertTrue(error.getCause() instanceof IllegalArgumentException);
            assertTrue(!Files.exists(dir.resolve("baselines/" + type.getSimpleName() + ".tsv")));
        }
    }

    @Test
    void expectedExceptionsCanCountAsQualityFailures() throws Exception {
        run(ExpectedErrors.class).assertStatistics(s -> s.succeeded(1));
        assertTrue(Files.readString(dir.resolve("reports/ExpectedErrors.md")).contains("67%"));
    }

    @Test
    void rejectsInvalidParallelismBeforeRunningTrials() {
        run(InvalidParallelism.class).assertStatistics(s -> s.failed(1));
        assertEquals(0, CALLS.get());
    }
    @Test
    void independentExecutionsDoNotShareReportFindings() throws Exception {
        for (String method : List.of("firstCase", "secondCase")) {
            EngineTestKit.engine("junit-jupiter")
                    .selectors(org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod(TwoCases.class, method))
                    .execute().testEvents().assertStatistics(stats -> stats.succeeded(1));
        }
        String report = Files.readString(dir.resolve("reports/TwoCases.md"));
        assertTrue(report.contains("secondCase"));
        assertTrue(!report.contains("firstCase"));
    }

    @Test
    void fatalErrorsAreNeverCountedAsQualityFailures() {
        Events events = run(FatalTrial.class);
        events.assertStatistics(s -> s.failed(1));
        assertTrue(failure(events) instanceof LinkageError);
        assertEquals(1, CALLS.get());
    }
}
