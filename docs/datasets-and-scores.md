---
title: Datasets and scores
---

[Home](index.md)

## Datasets (0.2.0)

Keep cases in a file and run one test per row:

```java
@EvalTest
@EvalDataset("src/test/resources/refund-questions.jsonl")
void answersRefundQuestions(EvalCase c) {
    assertThat(bot.answer(c.get("question"))).contains(c.get("mustMention"));
}
```

```json
{"id": "two-weeks", "question": "Can I get a refund two weeks after delivery?", "mustMention": "30 days"}
{"id": "cash", "question": "Can I have my refund in cash?", "mustMention": "original payment method"}
```

- **Formats:** JSONL (one object per line; `//` lines are comments), a `.json` file holding one array of objects, and CSV with a header row. Quoted CSV fields may hold commas, quotes (`""`) and line breaks. Nested JSON values arrive as JSON text.
- **CSV comments:** blank lines and lines starting with `#` after optional spaces or tabs are skipped outside quoted fields, including before the header. A `#` in a quoted field (including multiline fields) or in the middle of a value stays literal.
- **Ids:** an `id` column names each case; otherwise cases are `row-1`, `row-2`, ...
- **Reading values:** `c.get("name")` throws on a missing column, listing the columns, so typos fail loudly. `getInt`, `getDouble`, `getBoolean` and `find` are there too.
- **Repeats:** `@EvalDataset(value = "...", repeat = 5)` runs each row five times, for models that answer differently each time.
- **Result:** the pass rate over all rows is one baseline case. On a regression, the message lists the failed rows and why.

## Scores (0.2.0)

When a check is a matter of degree, record a score between 0 and 1:

```java
@EvalTest(runs = 10)
void summaryKeepsTheFacts(EvalTrial trial) {
    trial.score(factOverlap(summarise(article), expectedFacts));
}
```

The baseline file stores the count, sum and sum of squares of the scores. A test fails with `SCORE_DROP` when the mean falls by at least `minDrop` (0.10 by default) and a one-sided Welch t-test gives p below `alpha`. A scored run still counts as passed unless it fails an assertion.

## Without JUnit

`Datasets.read(path)` returns the `EvalCase` list, and `RepeatedRunner.run(id, runs, () -> Trial.scored(0.8))` gives a `CaseResult` you can pass to `EvalGate.verify`.

## Dataset provenance (unreleased)

Every JUnit dataset evaluation includes a SHA-256 fingerprint and row count in its Markdown report. The fingerprint covers the exact bytes read for parsing, including whitespace, encoding markers and line endings. Repeats do not inflate the reported dataset row count.

Add optional source and version labels:

```java
@EvalTest
@EvalDataset(value = "src/test/resources/refund-questions.jsonl",
    source = "https://example.org/refund-policy",
    version = "2026-12")
void answersRefundQuestions(EvalCase c) {
    assertThat(bot.answer(c.get("question"))).contains(c.get("mustMention"));
}
```

To pin a reviewed dataset, copy its 64-character digest from the report into the annotation's `sha256` attribute. A mismatch or invalid digest fails before trials execute, including when updating baselines. To accept an intentional dataset change, review the file and update the pinned digest explicitly. Existing annotations remain valid without pinning.

Without JUnit:

```java
var snapshot = Datasets.readSnapshot(path);
snapshot.verifySha256(expectedDigest);
List<EvalCase> cases = snapshot.cases();
String metadata = snapshot.toMarkdown("https://example.org/refund-policy", "2026-12");
```

A digest helps detect changed dataset bytes; it does not prove that the dataset is truthful or that an answer is correct. Source references and versions are author-supplied labels, rendered as text and never fetched. The hash covers the local dataset, not the remote document. This feature does not automatically compare dataset hashes against historical baselines; pinning provides that check against an explicitly supplied digest. Keep sensitive information out of source labels because reports may be shared in CI.
