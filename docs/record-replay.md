---
title: Record and replay
---

[Home](index.md)

`RecordingChatModel` wraps any Spring AI `ChatModel`. Each distinct prompt gets one JSON file in the cassette folder with every answer recorded for it, in order, so a model that answered correctly 9 times in 10 still does in replay.

## Modes

| Mode | Calls the model | Use it for |
| --- | --- | --- |
| `replay` | no | every push and pull request |
| `record` | yes, saves every answer | after changing a prompt or model |
| `record-missing` (0.2.0) | only for prompts without a recording | after changing one prompt |
| `live` | yes, saves nothing | a nightly job that catches provider-side model changes |

Set the mode with `-Deval.mode=...` or the `EVAL_MODE` environment variable, and read it with `EvalMode.fromEnvironment(EvalMode.REPLAY)`.

## When a prompt changed (0.2.0)

Replaying a prompt with no recording fails with a message that points at the change:

```
No recording 5db7b183edefb602.json for this prompt in src/test/resources/cassettes.
The closest recording, 71d4d1045a4d5561.json, differs from line 1 of the prompt:
  recorded: SYSTEM: Answer in two sentences.
  now:      SYSTEM: Answer in three sentences.
If the prompt change is intended, run with -Deval.mode=record-missing ...
```

`record-missing` records only the prompts that changed and replays the rest.

## Cost from token counts (0.2.0)

Recordings keep each answer's token counts. Wrap the recorder in a `CostTrackingChatModel` and every run's cost is computed from them, in replay too:

```java
ChatModel model = new CostTrackingChatModel(
        new RecordingChatModel(real, cassettes, mode),
        TokenPrices.perMillion(0.15, 0.60));
```

With `@EvalBaseline(maxCostPerRun = 0.002)` a test fails with `OVER_BUDGET` when a prompt change makes runs too expensive. Code that knows its own cost can call `CostRecorder.add(amount)` or `trial.addCost(amount)`.

## Parallel runs (0.2.0)

`@EvalTest(runs = 20, parallel = 4)` runs four trials at a time. Recording calls the model outside its lock, so parallel recording is fast too. The code under test must be thread-safe.

## Privacy

Prompts are stored in plain text. Never record personal or confidential data; use synthetic cases.

## Recording integrity

Replay validates the stored prompt against the requested prompt and rejects malformed recordings with the file path in the error. Responses must be non-null and non-empty as a list (an empty answer string is allowed). If token usages are present, there must be one entry per answer and token counts cannot be negative. Older recordings without usage data remain supported.

Replay cycles through the recorded answers when trials outnumber recordings. Repeating those answers does not add independent model samples: use fresh live recordings when evaluating model variability or statistical significance.

## Nightly live evaluations

Copy this recipe into `.github/workflows/nightly-evals.yml` in your repository. It is a documentation example, not an enabled workflow in this project. It targets this repository's `SupportBotEvalTest`; adapt the module and test selector for your application. That test reads `EVAL_MODE`, `EVAL_API_KEY`, `EVAL_BASE_URL`, and `EVAL_MODEL` when constructing the real provider model.

Set the `EVAL_API_KEY` repository secret. Optionally set the `EVAL_BASE_URL` and `EVAL_MODEL` repository variables for an OpenAI-compatible provider. Commit an accepted baseline first. Scheduled runs use the default branch; `workflow_dispatch` lets you run the workflow manually.

```yaml
name: Nightly live evaluations

on:
  schedule:
    - cron: '17 3 * * *' # 03:17 UTC, on the default branch
  workflow_dispatch:

permissions:
  contents: read

concurrency:
  group: nightly-live-evals
  cancel-in-progress: false

jobs:
  evaluate:
    runs-on: ubuntu-latest
    timeout-minutes: 20
    env:
      EVAL_MODE: live
      EVAL_API_KEY: ${{ secrets.EVAL_API_KEY }}
      EVAL_BASE_URL: ${{ vars.EVAL_BASE_URL || 'https://api.openai.com' }}
      EVAL_MODEL: ${{ vars.EVAL_MODEL || 'gpt-4o-mini' }}
    steps:
      - uses: actions/checkout@v5
      - uses: actions/setup-java@v5
        with:
          distribution: temurin
          java-version: '21'
          cache: maven
      - name: Check provider credentials
        shell: bash
        run: |
          if [[ -z "$EVAL_API_KEY" ]]; then
            echo 'Set the EVAL_API_KEY repository secret before running live evaluations.' >&2
            exit 1
          fi
      - name: Run live evaluations against the committed baseline
        run: >-
          mvn -B -pl eval-example -am
          -Dtest=SupportBotEvalTest -Dsurefire.failIfNoSpecifiedTests=false
          -Deval.require-baseline=true verify
      - name: Add evaluation reports to summary
        if: always()
        shell: bash
        run: |
          shopt -s globstar nullglob
          reports=(**/target/eval-reports/*.md)
          {
            echo '## Nightly live evaluation reports'
            echo
            if (( ${#reports[@]} == 0 )); then
              echo 'No reports were produced. Check the evaluation step logs for setup or provider errors.'
            fi
            for report in "${reports[@]}"; do
              cat "$report"
              echo
            done
          } >> "$GITHUB_STEP_SUMMARY"
      - name: Upload evaluation reports
        if: always()
        uses: actions/upload-artifact@v4
        with:
          name: nightly-eval-reports
          path: '**/target/eval-reports/*.md'
          if-no-files-found: warn
          retention-days: 14
```

Live runs call the provider and can cost money. This example runs two cases ten times each (20 model calls before any provider retries). Use small datasets and trial counts and set provider-side spending limits. A provider free tier may be suitable within its quota; check the provider's current terms. Ollama avoids paid API tokens, but needs compute and a running model: use a suitably isolated self-hosted runner that can reach it, set `EVAL_BASE_URL` to its endpoint, `EVAL_MODEL` to an installed model, and `EVAL_API_KEY` to a non-empty placeholder. A GitHub-hosted runner cannot reach Ollama on your laptop's localhost.

Never set `eval.update-baseline=true` in this scheduled job: regressions should fail for review rather than become the new baseline. The summary and artifact steps run even after a failure; setup or provider errors can leave no Markdown report, in which case inspect the job logs. Source text and evaluation details may appear in reports, so use datasets appropriate for your repository's visibility.
