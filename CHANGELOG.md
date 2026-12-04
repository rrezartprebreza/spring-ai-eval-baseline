# Changelog

## Unreleased

### Issue fixes
- Allow CSV comment lines outside quoted fields and leading blank lines (#7).
- Show passed/total counts in current and baseline report cells without changing columns (#8).
- Document a scheduled/manual live-evaluation workflow with summaries and report artifacts (#9).

### Dataset provenance
- Report exact-byte SHA-256 fingerprints, row counts, and optional dataset source/version labels.
- Add `Datasets.readSnapshot` and optional `@EvalDataset(sha256 = "...")` pinning before trials run.

### Added
- Opt-in strict baseline checks through `eval.require-baseline` / `EVAL_REQUIRE_BASELINE`, including new case IDs.

### Changed
- JUnit evaluations now fail on any unexpected trial exception by default and preserve its cause. Use `@EvalTest(failOnError = false)` to deliberately count exceptions as quality failures.

### Fixed
- Scope accumulated JUnit reports to the current execution and reject non-positive parallelism.
- Propagate fatal JVM errors instead of treating them as quality outcomes.
- Reject invalid thresholds, non-finite costs and prices, negative token counts, and cost overflow.
- Validate recording structure and prompt identity before replay; keep legacy recordings compatible.

### Added
- Datasets can be a JSON array file (`.json`).
- `ModelComparison.writeReport` saves the comparison table to the report folder.
- A Kotlin eval test in `eval-example` and a Gradle quickstart in `examples/gradle-quickstart`.
- Provider recipes for Anthropic Claude and Azure OpenAI.

## 0.2.0 (2026-11-24)

### Added
- `@EvalDataset`: run an `@EvalTest` once per row of a JSONL or CSV file; failures list the rows that failed.
- Scores: `EvalTrial.score(0..1)`; the mean is compared with the baseline by a one-sided Welch t-test (`SCORE_DROP`).
- `@EvalTest(parallel = n)` runs trials on several threads.
- `CostRecorder`, `CostTrackingChatModel` and `TokenPrices`: cost per run from token counts, in replay too.
- `EvalMode.RECORD_MISSING` (`-Deval.mode=record-missing`): record only prompts without a recording.
- A missing recording names the closest recording and the first prompt line that changed.
- New module `eval-spring-boot`: wraps `ChatModel` beans when `eval.mode` is set.
- Documentation site under `docs/`.

### Changed
- Cassettes store token counts; files from 0.1.0 still replay.
- Baseline files gain three optional score columns; five-column files still read.
- Recording calls the model outside the lock, so parallel runs record concurrently.

## 0.1.0

First release: `@EvalTest`, `@EvalBaseline`, `EvalTrial`, Wilson intervals, Fisher exact test, baseline files, Markdown reports, `RecordingChatModel`, model comparison.
