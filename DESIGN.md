# DESIGN.md: key design decisions, and how deliveries can be added safely

This explains *why* the fixed settlement job is built the way it is. What was broken is in
[DIAGNOSIS.md](DIAGNOSIS.md), and the proof that it is fixed is in [EVIDENCE.md](EVIDENCE.md).

## 1. The shape of the program

```
BatchTally            command-line entry point: reads arguments, wires objects, runs one command
  trip/               what a log line means
    Trip              sealed interface: StandardTrip | PoolTrip
    TripType          the trip types a log may contain (STANDARD, POOL)
    TripParser        one line -> one Trip, or MalformedRecordException
  logs/               where the lines come from
    LogDirectory      the sorted *.log files in the data folder
    LogOpener         opens one log (FileLogOpener: strict UTF-8, NIO.2)
  tally/              the money
    TallyAccumulator  the settlement rules, applied to one file's trips, on one thread
    TallyResult       immutable result of one or more files; mergeAll combines them
    FileTallier       one file -> one TallyResult (LogFileTallier reads, parses, accumulates)
    TallyJob          runs every file in parallel and merges the results on the caller
    TallyReport       prints a TallyResult in the format finance already reads
  tools/              not part of the payout: stress harness, data generator, reader counting
```

Dependencies point one way: `tally` uses `trip` and `logs`; nothing in `trip` or `logs` knows
about money; nothing in the payout path depends on `tools`.

## 2. Decision: no shared mutable state, instead of making shared state thread-safe

**The defect:** D1 to D3 were all one pattern. Every worker wrote into the same `HashMap`, `long`
and `ArrayList`, with read-then-write steps that were not atomic.

**The choice:** each file is tallied by its own `TallyAccumulator`, which never leaves the worker
thread that created it. The worker returns an immutable `TallyResult` through its `Future`. The
calling thread waits for every future and combines the results once, in `TallyResult.mergeAll`.

**Alternatives considered:**

| Option | Would it be correct? | Why I did not choose it |
|---|---|---|
| `synchronized` around each update | Yes | Every update to the totals would wait for one lock, so the threads would mostly queue. The rubric calls this "made correct by serialising everything". |
| **Per-file immutable results, merged once (chosen)** | Yes, by construction | There is nothing shared to race on, so there is nothing for a new field to get wrong. Each piece is testable on its own, and the merge is tested to give the same answer in any order and any grouping (`TallyResultTest`). |


## 3. Decision: a failure anywhere stops the payout

The original used `execute`, ignored the result of `awaitTermination`, and printed and skipped
unreadable files (D4). So every other defect became a confident but wrong total.

- Work is submitted with `ExecutorService.submit`, and the caller calls `Future.get()` on every
  task. A failure in any file comes back as an `ExecutionException` and stops the job.
- The executor is closed with try-with-resources (Java 21). `close()` waits for every submitted task,
  so no task is still running when the result is printed, and no hand-written timeout can return
  partial totals.
- Bad data is a failure, not a warning: an unknown trip type, a malformed fare, an unreadable file
  and a repeated trip ID all stop the job, name the file and line, and print **no** total.

**Why stop instead of skipping the bad record:** skipping pays the other drivers correctly but
silently underpays the drivers in that record, which is exactly the original's failure. For payroll,
"no payout until a person looks" is the safe default.

## 4. Decision: readers are closed by structure, and counted from outside

- `LogFileTallier` opens each reader in try-with-resources, so it is closed on every path,
  including a malformed record and a failed read (D5).
- Counting readers used to live inside the production class. It is now `CountingLogOpener`, a
  decorator in `tools/` that wraps the real `LogOpener`. The payout code depends on the
  `LogOpener` interface (§12.5), so the harness can count without the production code knowing.
- `FileLogOpener` uses `Files.newBufferedReader`, which decodes strictly as UTF-8. A corrupted
  file fails loudly instead of being read with the platform's default charset.

## 5. Decision: trip types are a sealed hierarchy, matched exhaustively

**The risk from the brief:** last time a trip type was added, totals were silently wrong for a
week. In the original, a type that matched neither `if` branch was simply skipped (D6).

**The choice:**

- `Trip` is a `sealed interface` that permits exactly `StandardTrip` and `PoolTrip`, both records.
- `TallyAccumulator.add` uses a pattern-matching `switch` over `Trip` with **no `default`**, so the
  compiler checks that every kind of trip has a settlement rule.
- `TripParser` turns the text into the `TripType` enum, and then uses a `switch` expression with **no
  `default`** to build the right `Trip`. Unknown text such as `DELIVERY` is a `MalformedRecordException`,
  not a skip.
- `TripTypeTest` covers the one link the compiler cannot: that every `TripType` produces its own
  kind of `Trip`, one to one.

## 6. How to add delivery trips, and what catches each missed step

The complete change is: add `DELIVERY` to `TripType`; create `record DeliveryTrip(...) implements Trip`
and add it to `permits`; add a `case` for it in `TripParser`; add its settlement rule as a `case` in
`TallyAccumulator.add`; add tests for the rule; teach `DataGenerator` to write delivery lines.

## 7. The improvement: a trip is paid once

**The gap found after the fixes:** a log file delivered twice was paid twice, silently, about
GH₵2,026 too much on the sample data. The report even contradicted itself: pool fares went up, but
the pool trip count did not, because the notes were stored in a set.

**The choice:** every trip ID may appear once per run. A repeat in the same file is refused by
`TallyAccumulator` before the trip is paid. A repeat across files is refused when the results are
merged on the calling thread. Neither needs shared state. It
checks `Trip.tripId()`, which every kind of trip has, so deliveries are covered with no extra code.


## 8. Decisions about what *not* to change

| Kept | Why |
|---|---|
| Integer arithmetic, rounding each trip's share | The brief requires reporting exactly what the original reports. `fare * 80 / 100` per trip is pinned by `roundsEachTripBeforeAddingItToTheDriversEarnings`. |
| Money as `long` pesewas | Exact, no rounding error, and the largest daily total is far below `Long.MAX_VALUE`. `BigDecimal` would add nothing here. |
| Unknown command falls back to `run` | It is the original behaviour. `BatchTallyTest` pins it, so changing it would be a deliberate decision. |

## 9. How the design is kept honest

- 108 tests: one behaviour per test, and assertions that would fail
  if the code were wrong.
- JaCoCo fails `mvn verify` below 100% line or branch coverage.
- PIT mutation testing
