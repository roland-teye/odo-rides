# EVIDENCE.md: proof that the settlement job is fixed, and stays fixed

All figures come from the stress harness (`BatchTally stress <runs> <threads>`) on the committed
sample data. The correct answer for that data (`data/EXPECTED.txt`) is a total paid of
**31,961,066** pesewas, pool fares of **2,916,834** and **662** pool settlement notes.
Every raw output quoted here is in `evidence/`.

## 1. Before and after, at a glance

16 threads (the harness default), 200 runs each:

| | Wrong totals | Runs with a crashed worker | Runs that failed loudly | Correct | Readers opened / closed |
|---|---|---|---|---|---|
| **Before**, repetition 1 | **200 / 200** | 26 | not reported | 0 | 30,000 / **0** |
| **Before**, repetition 2 | **200 / 200** | 33 | not reported | 0 | 30,000 / **0** |
| **Before**, repetition 3 | **200 / 200** | 20 | not reported | 0 | 30,000 / **0** |
| **After**, repetitions 1 to 3 | **0** | fals job, no payout | 0 | **200 / 200** | 30,000 / **30,000** |

Files: `before-stress-16t-run{1,2,3}.txt`, `after-d1-d2-d3-stress-16t-run{1,2,3}.txt`.

## 2. The thread sweep: correct at every level of load

| Threads | Before: wrong (100 runs) | After: wrong (200 runs) | After: readers opened / closed |
|---|---|---|---|
| 1 | 0 | 0 | 30,000 / 30,000 |
| 2 | **79** | 0 | 30,000 / 30,000 |
| 4 | **100** | 0 | 30,000 / 30,000 |
| 16 | **200 of 200** (see 1) | 0 | 30,000 / 30,000 |
| 64 | **100** | 0 | 30,000 / 30,000 |

Before the fixes, one thread was always right and two threads were already wrong in 79% of runs:
the arithmetic was correct, the sharing was not (DIAGNOSIS.md §2.4).

Files: `before-stress-threads-{1,2,4,64}.txt`, `after-d1-d2-d3-stress-{1,2,4,16,64}t.txt`.

## 3. Each fix moved exactly the number it was meant to move

The fixes were committed one at a time, and the harness was re-run after each. Every step changes the
metric its defect controls and nothing else, which is how I know each diagnosis was right.

| After commit | Wrong | Crashed worker | Failed loudly | Readers closed | What it shows |
|---|---|---|---|---|---|
| Original | 200 | 20 to 33 | (not reported) | **0** of 30,000 | All four symptoms at once |
| D5: close readers (`4ee54c7`) | 200 | 36 | (not reported) | **30,000** of 30,000 | The leak is gone; totals still wrong, so the leak was not the cause of the wrong money |
| D4: stop swallowing failures (`8800412`, `c26a2b6`) | 173 | **0** | **27** | 30,000 | Every crash is now a loud failure, not a silent short total. 173 silent wrong totals remain: D1 to D3 |
| D1 to D3: per-file results merged on the caller (`1f2df7f`) | **0** | 0 | **0** | 30,000 | No shared mutable state, so nothing left to race |

Files: `after-d5-stress-16t.txt`, `after-d4-stress-16t.txt`, `after-d1-d2-d3-stress-*.txt`.

## 4. The report is unchanged

The brief requires the fixed job to report exactly what the original reports.

| | Total paid | Pool fares | Pool notes |
|---|---|---|---|
| Expected | 31,961,066 | 2,916,834 | 662 |
| Before, `run` attempt 1 (8 threads) | 24,286,356 (short by about GH₵76,747) | 2,169,846 | 441 |
| Before, `run` attempt 2 (8 threads) | 24,864,978 (short by about GH₵70,961) | 2,291,689 | 460 |
| After, `run` (8 threads) | **31,961,066** | **2,916,834** | **662** |

Files: `before-run-{1,2}.txt`.

## 5. Bad data now stops the payout instead of shrinking it

Before, an unreadable file was printed to the console and skipped, and an unknown trip type was ignored,
so the job printed a confident but short total. Now each case fails the whole job, names the file and
line, and prints **no** payout.

| Case | What the job says | Exit code | Payout printed |
|---|---|---|---|
| Unknown trip type (`DELIVERY`) | `data/trips_001_h06.log:61: unknown trip type 'DELIVERY' (record: ...)` | 1 | **no** |
| Fare is not a number | `data/trips_001_h06.log:61: fare is not a whole number: 'abc' (record: ...)` | 1 | **no** |
| A log file cannot be read | `could not read data/trips_999_h06.log` | 1 | **no** |

In every case the readers opened equal the readers closed, so even a failed run leaks nothing.

Files: `after-d4-unreadable-file.txt`, `after-d6-unknown-type.txt`,
`after-malformed-record.txt`
