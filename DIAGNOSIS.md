# DIAGNOSIS.md: why Odo Rides settlement is wrong, and how bad each defect is

## 1. Summary

The settlement job pays drivers from totals that are **wrong on essentially every busy run, and it never says so**.
It has one deterministic defect and one family of concurrency defects, and the lack of any error handling
turns all of them into silent underpayment.

| Rank | Defect | Type | Why it ranks here |
|---|---|---|---|
| 1 | **D1: lost updates on per-driver totals** (`HashMap` check-then-act) | Intermittent, load-only | Directly changes what each driver is paid, **never raises an error**, and cannot be caught by any error handling |
| 2 | **D4: failures are swallowed** (`execute`, ignored `awaitTermination`, caught `IOException`) | Deterministic | Turns every other defect into a confident but wrong payout |
| 3 | **D3: `warnings` list races** (`ArrayList` iterated while mutated) | Intermittent, load-only | The one loud failure, but each crash silently drops the rest of a file |
| 4 | **D2: lost updates on `poolFares`** (`long` read-modify-write) | Intermittent, load-only | Same class as D1, smaller blast radius (a report figure) |
| 5 | **D5: reader leak** (never closed) | Deterministic, slow-burn | Explains "stops reading new files after a while", and D4 hides the result |
| 6 | **D6: unknown trip type silently ignored** | Latent | Not wrong today, but it is exactly how the planned deliveries launch would silently lose money |
| 7 | **D7: smaller issues** (malformed lines, charset, O(n) dedupe, magic numbers) | Various | Hygiene and robustness |

**Most dangerous for this business: D1.** Everything else either throws, leaks slowly, or is latent.
D1 is wrong money with no symptom at all, so a driver is simply underpaid and nobody finds out.
D4 is a close second because it removes the safety net that would otherwise make D3 and D5 visible.

## 2. What I observed (before any fix)

Correct answer for the sample data (`data/EXPECTED.txt`): total paid **31,961,066** pesewas,
pool fares **2,916,834**, pool settlement notes **662**. All money is in pesewas (100 pesewas = GH₵1).

### 2.1 Stress harness, 16 threads (default), 200 runs each, three repetitions

| Repetition | Wrong | Wrong with **no** crash | Runs with a crashed worker | Correct | Readers opened / closed |
|---|---|---|---|---|---|
| 1 | **200 / 200** | at least 174 | 26 | 0 | 30,000 / **0** |
| 2 | **200 / 200** | at least 167 | 33 | 0 | 30,000 / **0** |
| 3 | **200 / 200** | at least 180 | 20 | 0 | 30,000 / **0** |

### 2.2 Stress harness, varying the number of threads, 100 runs each

| Threads | Wrong | With a crashed worker | Correct | Readers opened / closed |
|---|---|---|---|---|
| 1 | **0** | **0** | 100 | 15,000 / **0** |
| 2 | 79 | 1 | 21 | 15,000 / **0** |
| 4 | 100 | 12 | 0 | 15,000 / **0** |
| 64 | 100 | 9 | 0 | 15,000 / **0** |

### 2.3 Real job (`run`, 8 threads), two runs on identical data

| | Total paid | Pool fares | Pool notes | Short by | Short by (%) |
|---|---|---|---|---|---|
| Expected | 31,961,066 | 2,916,834 | 662 | n/a | n/a |
| Run 1 | 24,286,356 | 2,169,846 | 441 | 7,674,710 (about GH₵76,747) | about 24.0% |
| Run 2 | 24,864,978 | 2,291,689 | 460 | 7,096,088 (about GH₵70,961) | about 22.2% |

Both runs printed `Total paid to drivers: ...` as if nothing had gone wrong.
Both printed dozens of identical `java.util.ConcurrentModificationException` traces from
`addWarning` (`BatchTally.java:63`), and thread names reached `pool-1-thread-55` even though the pool has 8 threads.

### 2.4 Patterns in the numbers

1. **One thread is always correct; two threads is already broken** (0 wrong at 1 thread, 79 of 100 wrong at 2).
   The logic is right. The sharing is wrong.
2. **Most wrong runs have no crash at all.** At 16 threads, at least 167 to 180 of every 200 runs were wrong
   without any crashed worker. The silent failures far outnumber the loud ones.
3. **The three tallies fail independently.** In several runs pool fares are exactly right
   (2,916,834) while the grand total and the note count are short. That means different lines of code are
   losing updates, not one single cause.
4. **The size of the error varies enormously.** The worst run was 6,588,614 against 31,961,066
   (note count 17 of 662, about 79% of the money missing). A typical non-crash run was short by
   a few hundred thousand pesewas (for example 31,746,737, short by 214,329, about GH₵2,143).
   The smallest error I saw was 3,410 pesewas (31,957,656 at 2 threads, about GH₵34), small enough to pass a casual spot-check.
5. **More threads does not mean monotonically more crashes** (crashes: 1, 12, about 26, 9 for 2, 4, 16, 64 threads).
   My hypothesis is that true parallelism is bounded by the number of CPU cores, so extra threads beyond that
   time-slice rather than overlap. I have not tested this.
6. **Readers: opened equals runs times 150 files, closed is always 0**, regardless of thread count. That is deterministic.

## 3. The defects

### D1: Per-driver totals lose updates (`HashMap` check-then-act)

- **Where:** lines 19, 49 and 51: `totals.put(key, totals.getOrDefault(key, 0L) + ...)`.
- **Root cause:** this is three separate steps (read the old value, add, write the new value) on a plain `HashMap`
  that is shared by every worker. If two threads read 100 and each add 80, both write 180, and one
  80 is lost. `final` on the field only makes the *reference* unchangeable; it says nothing about
  the map's contents (the comment on line 18, "These are final, so they are safe to share... right?", is the trap).
  `HashMap` is also not documented as safe for concurrent writes at all.
- **Why intermittent:** the damage needs two threads to be between the read and the write on the *same driver*
  at the same instant. With only 12 drivers and 16 threads that overlap is common, but exactly which updates collide
  depends on OS scheduling, so the result differs every run.
- **Why only under load:** with one thread the three steps can never interleave. This matches 0 wrong at 1 thread and
  79 of 100 wrong at 2 threads.
- **Business risk:** **highest.** It changes drivers' pay directly, silently. No exception, no log line, and
  the total still looks plausible.

### D2: Pool fares total loses updates (`long` read-modify-write)

- **Where:** lines 20 and 52: `poolFares = poolFares + value`.
- **Root cause:** the same read, add, write shape on a plain `long` field. `volatile` would **not** fix it:
  `volatile` guarantees visibility, not atomicity of a compound operation.
- **Why intermittent / load-only:** same reasoning as D1. It only fails when two threads interleave.
- **Business risk:** medium. It is a reporting figure (pool fares collected), not a payout, but the finance
  team spot-checks it.

### D3: The settlement-notes list crashes and loses notes (`ArrayList` iterated while mutated)

- **Where:** lines 21 and 61 to 67 (`addWarning`): a `for` loop over `warnings` to check whether the message is already there,
  then `warnings.add(msg)`.
- **Root cause, two bugs in one place:**
  1. `ArrayList` is not thread safe. Iterating it while another thread adds throws
     `ConcurrentModificationException`, which is exactly what the traces show (line 63). Concurrent `add`
     calls can also overwrite each other, so notes disappear without any exception.
  2. "Scan the list, then add if absent" is a check-then-act race: two threads can both find the
     message absent and both add it. It is also O(n) per pool trip, so it gets slower as the day grows.
- **Why intermittent:** the exception needs an `add` to land in the middle of someone else's scan,
  so it happens in only 10 to 16% of runs even though the notes are short in almost all of them.
- **What the crash really costs:** the exception is thrown **inside `processFile`**, so the worker abandons the
  file at that record. Every later record in that file (standard rides included) is never counted. This is the best
  explanation I have for the 22 to 24% of money missing in section 2.3 and for the run that lost 79% (2.4).
- **Business risk:** high. It is the only loud failure, but its consequence is silent underpayment.

### D4: Failures are swallowed, so the job reports success on partial data

- **Where:** line 72 (`pool.execute`), line 74 (`awaitTermination`, result ignored), lines 56 to 58 (`catch (IOException)`),
  and the totals are read straight away on lines 75 to 77.
- **Root cause:**
  1. `execute` gives the caller no handle on the task. An exception inside a worker goes to the thread's default
     handler (a stack trace on stderr) and nothing else. The job carries on.
  2. `awaitTermination(1, MINUTES)` returns `false` on timeout. The code never looks, so a slow run reports
     partial totals as final.
  3. A file that cannot be read is caught and printed with `System.out.println`, then skipped. Its drivers are
     simply underpaid.
  4. Even a crashed task is not noticed: the stack trace printing happens *after* the pool considers the
     task finished, which is why the traces appear interleaved with the report (section 2.3).
- **Why it matters for "intermittent":** it is the reason an intermittent bug becomes a *silent* one.
  Nothing connects "a worker died" to "do not print a payout".
- **Business risk:** very high. This is the defect that removes the safety net. Even a perfect fix for D1 to D3
  could be undone by a single unreadable file.

### D5: Log readers are never closed

- **Where:** line 40 (`BufferedReader r = openLog(f)`), `openLog` on lines 88 to 96. `close()` is never called on any path,
  including the exception path.
- **Root cause:** no try-with-resources. Each file leaves one open file handle behind, until the garbage collector
  happens to clean it up. Observed: opened 30,000 or 15,000 and closed **0** in every stress run, regardless of
  thread count.
- **Why it only shows up "after a while":** one run leaks 150 handles, which is harmless. In a long-running process, on a
  busier day with more files, or under a handle limit (commonly 1024 on Linux), they pile up, and
  eventually opening a file fails with "Too many open files". Whether and when depends on GC timing, so it appears
  random. On Windows an open handle can also stop a file being moved or deleted.
- **Business risk:** medium to high. It is the root of the "failing to read new trip files" complaint,
  and because of D4, each such failure is silently converted into missing earnings.

### D6: An unknown trip type is silently ignored

- **Where:** lines 48 to 54: `if STANDARD ... else if POOL ...` with no final `else`.
- **Root cause:** trip types are raw strings, and anything that matches neither is skipped without a trace.
  Nothing in the language forces a new type to be handled everywhere it matters.
- **Business risk:** latent but important. The brief says the last time a trip type was added, totals went wrong for
  a week unnoticed. Deliveries are coming, and today a `DELIVERY` line would simply vanish from the earnings.
- **Plan:** model trip types as a sealed hierarchy handled by an exhaustive pattern-matching
  `switch`, so adding a type without handling it is a **compile error**. Treat an unrecognised
  type in the data as a hard failure, not a skip.

### D7: Smaller issues (still worth fixing)

- **Charset:** `FileReader` uses the platform default charset. NIO.2's reader is UTF-8 by default and consistent
  across machines.
- **Magic numbers:** `80`, `70`, `"data"`, `8` and the one-minute timeout are hard-coded and repeated.
- **Integer arithmetic must be preserved:** `value * 80 / 100` truncates per trip. The brief requires reporting
  *exactly* what the original reports, so a fix must keep this per-record `long` arithmetic and must not switch to
  `double` or round differently.

## 4. Why the failures are intermittent and only appear under load

All of D1 to D3 follow the same pattern: **shared mutable state plus a multi-step operation that is not atomic**.
Whether two threads overlap inside that window is decided by the OS scheduler, not by the program, so:

- The same code with the same data gives different answers every run (section 2.3).
- With one thread there is no overlap, so the program is correct (0 wrong in 100 runs).
- With more threads and more contention, overlap becomes near certain: 79 of 100 wrong at 2 threads,
  200 of 200 at 16.
- A reviewer who runs the program once on a quiet machine may see a correct answer and conclude it works.
  That is the danger of this class of bug.

D5 is different: it is **deterministic** (always 0 closed) but its *visible effect* is delayed and depends on
the garbage collector and the handle limit, which is why it looks random.

## 5. Fix plan and how I will prove it

1. **D5**: try-with-resources and NIO.2. Evidence: readers opened equals closed.
2. **D4**: surface failures (`Future`s, checked wait, fail the job loudly). Evidence: a deliberately unreadable or malformed file
   makes the job fail with a clear message instead of printing a total.
3. **D1 to D3**: eliminate shared mutable state, using the right tool for each (per-file immutable partial results
   merged once, or atomic per-key merge), not one global lock. Evidence: stress at 1, 2, 4, 16 and 64 threads shows 0 wrong.
4. **D6**: sealed trip types with an exhaustive `switch`. Evidence: a test that adds a new variant and fails to compile until handled.
5. **Preserve output**: compare the fixed program's `run` output with the original's single-thread output byte for byte.
6. Re-run the stress harness repeatedly after each fix and keep before/after files in `evidence/`.

**Raw before-evidence:** `evidence/before-stress-16t-run1.txt` to `-run3.txt`, `evidence/before-stress-threads-{1,2,4,64}.txt`,
`evidence/before-run-1.txt` and `evidence/before-run-2.txt`.