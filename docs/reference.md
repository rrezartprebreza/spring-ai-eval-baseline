---
title: Reference
---

[Home](index.md)

## Annotations

| Annotation | Where | Settings |
| --- | --- | --- |
| `@EvalTest` | method | `runs` (10), `caseId` (method name), `parallel` (1, 0.2.0) |
| `@EvalDataset` | method, 0.2.0 | `value` (file), `repeat` (1) |
| `@EvalBaseline` | class | `value` (file), `alpha` (0.05), `minDrop` (0.10), `maxLatencyFactor` (1.5), `maxCostPerRun` (0, off) |

Method parameters: `EvalTrial` (run index, `score`, `addCost`, `check`, `fail`) and `EvalCase` (the dataset row).

## Statuses

| Status | Fails | Meaning |
| --- | --- | --- |
| `OK` | no | within limits |
| `NEW` | no | not in the baseline yet |
| `PASS_RATE_DROP` | yes | pass rate fell significantly |
| `SCORE_DROP` | yes | mean score fell significantly (0.2.0) |
| `SLOWER` | yes | p95 latency above the limit |
| `OVER_BUDGET` | yes | cost per run above the limit |

By default, any unexpected exception fails the evaluation with the original cause and prevents baseline updates. Assertions and `EvalTrial.fail` remain quality outcomes. Use `@EvalTest(failOnError = false)` only when exceptions intentionally count as failed trials; if every trial throws, the evaluation still fails.

## Settings

System properties, or environment variables in capitals with underscores (`EVAL_MODE`):

| Property | Default | Meaning |
| --- | --- | --- |
| `eval.mode` | – | `replay`, `record`, `record-missing`, `live` |
| `eval.update-baseline` | `false` | save results as the new baseline instead of failing |
| `eval.baseline-dir` | `src/test/resources/eval-baselines` | baseline folder when `@EvalBaseline` gives no file |
| `eval.report-dir` | `target/eval-reports` | Markdown reports |
| `eval.cassette-dir` | `src/test/resources/cassettes` | Spring Boot module only |
| `eval.price.input-per-million`, `eval.price.output-per-million` | 0 | Spring Boot module only; turns on cost tracking |

## Baseline file

Tab-separated, committed with the code:

```
caseId	runs	passes	p95Millis	totalCost
refundAnswerMentionsThe30DayLimit	10	9	-1	0.0
```

From 0.2.0, files with scores have three more columns: `scoreCount`, `scoreSum`, `scoreSumSq`. Five-column files stay valid.

## Input validation

Invalid configuration fails with `IllegalArgumentException`: `alpha` must be finite and strictly between 0 and 1, and `minDrop` must be between 0 and 1 inclusive. Latency factors and cost limits must be finite and non-negative; zero disables those gates. Costs and token prices must be finite and non-negative, and token counts cannot be negative. Cost accumulation rejects overflow. Latency is non-negative, or `-1` when unmeasured.

## Strict baselines for CI

Use `mvn verify -Deval.require-baseline=true` (or `EVAL_REQUIRE_BASELINE=true`) to fail with `MISSING_BASELINE` whenever an evaluated case has no accepted baseline. This covers both missing files and new case IDs in existing files, for JUnit evaluations and `EvalGate.verify`. The default remains permissive for first-time exploration.

To accept initial results deliberately, run with `-Deval.update-baseline=true`, review the generated baseline, and commit it. The update flag takes precedence over strict baseline checks, but does not suppress unexpected trial errors. Keep that flag out of normal CI runs.
