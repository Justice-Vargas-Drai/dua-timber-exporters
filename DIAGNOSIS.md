# Diagnosis: Dua Timber Exporters daily manifest tally

Sections 1 to 3 were written and committed before any code change. All runs on JDK 21.0.13
(Temurin), Windows 11, against the unchanged sample data: 150 manifests, 9,000 containers.
Correct answer (`data/EXPECTED.txt`): 191,802,923 kg loaded, 251 overweight containers, 251 flags.

**Result after the fixes:** 200 of 200 stress runs correct (before: 199 to 200 wrong), every
reader closed (30,000 of 30,000; before: 0), at the starter's speed (4.8 s against 4.8 to
5.4 s). A bad manifest line now stops the run with its file and line, where it was dropped
without a word. Before-and-after evidence is in section 4; design notes in section 5.

## 1. What the stress harness shows

| Command | Wrong runs | Runs with a crashed worker | Readers opened / closed | Time |
|---|---|---|---|---|
| `stress` (200 runs, 16 threads), first | 199 | 8 | 30,000 / 0 | 5.41 s |
| `stress` (200 runs, 16 threads), second | 200 | 10 | 30,000 / 0 | 4.82 s |
| `stress 50 1` (50 runs, 1 thread) | 0 | 0 | 7,500 / 0 | 2.38 s |

The daily report (`run`, 8 threads), as a clerk sees it:

| Report | Vessels | Total kg | Overweight containers |
|---|---|---|---|
| Correct | 150 | 191,802,923 | 251 |
| First run | 150 | 181,183,288 | 240 |
| Second run | 149 | 178,955,590 | 233 |

Raw output is in [`evidence/before/`](evidence/before/).

### How the failures behave

- **Intermittent, only under load:** wrong totals and wrong overweight counts. Two identical
  runs give different results (199 and 200 wrong), and a single thread gives none.
- **Intermittent, only under load:** worker threads dying with `ConcurrentModificationException`
  (8 and 10 runs out of 200; none on one thread).
- **Deterministic:** no manifest reader is ever closed, on 16 threads or on 1. Every manifest
  read leaks one file handle, which is what eventually stops the job opening new manifests.
- **Silent:** every bad report still prints normally, with no sign that it is incomplete. The
  first run even shows the right number of vessels while being 10.6 million kg short and
  missing 11 overweight containers.

## 2. Defects, ranked by risk to the business

Ranking criteria, applied to every defect, in this order:
1. Can it let an overweight container sail without a flag (a fine or a refused shipment)?
2. Is it silent, so the clerks cannot tell the report is wrong?
3. How often does it happen on a busy day?

### 1. Failures are swallowed, so a partial tally is published as complete
- **Where:** `tally()` starts workers with `pool.execute` and ignores the result of
  `awaitTermination`; `processFile` catches `IOException`, prints it and carries on.
- **Root cause:** an exception in an `execute`d task never reaches `tally()`. The worker dies,
  the pool starts a replacement and the other manifests carry on. `tally()` cannot tell a
  complete run from a partial one, so `runOnce` prints whatever was gathered. A run that takes
  longer than a minute is also printed while workers are still adding to it.
- **Why intermittent:** it only shows when something fails, and the crashes behind it are
  themselves timing-dependent (defect 2).
- **Risk:** it turns every other failure into a normal-looking report. Stack traces scroll past
  on the console, but nothing in the report says it is incomplete.
- **Fix:** collect every task's result through `Future.get()`, so a failure reaches the
  caller; stop the run with an error naming the manifest instead of printing totals.

### 2. The overweight-flag list is shared without protection
- **Where:** `warnings` (an `ArrayList`) and `addWarning`.
- **Root cause:** `addWarning` loops over the list while other workers add to it. The list's
  iterator detects the change and throws `ConcurrentModificationException`, killing that worker
  with the rest of its manifest unread. Two unprotected `add` calls can also write into the same
  slot, losing a flag, and "check if seen, then add" lets two workers both add the same flag.
- **Why intermittent:** another worker has to add a flag in the middle of the loop. With 16
  threads that happens in a few runs per hundred; with one thread nothing else can add, so never.
- **Risk:** overweight containers disappear from the list the clerks act on, and the rest of that
  vessel's weight is lost with them.
- **Fix:** stop sharing it. Each manifest task builds its own flags, and the main thread
  merges them into a `LinkedHashSet`, a set because each flag must appear once.

### 3. Manifest readers are never closed
- **Where:** `processFile` opens `openLog(f)` and never closes it.
- **Root cause:** no try-with-resources, so every manifest keeps an operating-system file handle
  open until the garbage collector happens to release it.
- **Why deterministic:** it happens on every read, with any number of threads (7,500 opened and
  0 closed on one thread). The failure it causes, being unable to open new manifests, only
  appears once enough handles pile up, which is why it shows "after processing enough".
- **Risk:** on a long busy day the job cannot open manifests, and because of defect 1 those
  manifests are skipped without anyone being told.
- **Fix:** try-with-resources, so every reader is closed on every path; opened must
  equal closed.

### 4. The overweight count loses updates
- **Where:** `overweightContainers = overweightContainers + 1`.
- **Root cause:** this is three steps: read, add one, write. Two workers read 240 at the same
  moment, both write 241, and one overweight container is no longer counted. The field is also
  not `volatile`, so nothing guarantees one thread even sees another thread's write.
- **Why intermittent:** the two workers' steps must interleave within nanoseconds, so it depends
  on timing and load.
- **Risk:** the headline count understates the overweight containers (240 and 233 against 251).
- **Fix:** each task counts its own manifest; the main thread adds the counts together.

### 5. Per-vessel totals live in a shared `HashMap`
- **Where:** `totals.put(key, totals.getOrDefault(key, 0L) + value)`.
- **Root cause:** each vessel is written by only one worker, but every worker shares the map's
  internal table. When the map grows, one worker copies its entries into a larger table while
  another inserts into the old one: that entry is lost, the vessel's total restarts from zero or
  the vessel is stored twice. That is how a report shows 149 vessels when there are 150. Marking
  the field `final` does not help: it fixes which map the field points to, not the map's contents.
- **Why intermittent:** an insert must overlap a resize or another insert in the same bucket.
- **Risk:** wrong weight per vessel and in total (10 to 13 million kg short in the runs above).
- **Fix:** each task totals its own manifest; the main thread merges the per-task totals.

### 6. An unknown consignment type is silently ignored (latent)
- **Where:** `if DOMESTIC ... else if EXPORT`, with no final `else`; the limits 28000 and
  26000 are written inline in two copied branches.
- **Root cause:** any other type falls through both branches: it adds 0 kg and is never checked
  against a limit. The code compiles and runs as normal.
- **Why deterministic but latent:** all 9,000 sample lines are DOMESTIC or EXPORT, so nothing
  shows today. When transhipment loads arrive, every one of them is affected, every time.
- **Risk:** next quarter, every transhipment container sails without a weight check.
- **Fix:** model consignment types as a sealed hierarchy with a `switch` that has no
  `default`, so a new type does not compile until its limit is defined; reject unknown codes
  with the file and line.

### 7. A malformed line kills its worker (latent)
- **Where:** `line.split(",")` followed by `p[3]` and `Long.parseLong`, with no validation.
- **Root cause:** a short or non-numeric line throws an exception that is not caught, which
  follows the path of defect 1: the rest of that manifest is silently dropped.
- **Why latent:** today's sample data is clean; one bad line in a real manifest triggers it.
- **Fix:** validate each line and fail with the manifest name and line number.

## 3. The most dangerous defect for this business

Defect 1. On its own it loses nothing, but it is the reason every other failure is invisible.
A crashed worker, a manifest that could not be opened, a bad line or a slow run all produce a
report that looks complete. For a business where one missed overweight container means a fine or
a refused shipment, a wrong report that looks right is worse than a crash: the clerks trust it,
and stop checking by hand.

## 4. Evidence: before and after

Every row is `stress` (200 runs, 16 threads) unless stated. Raw output is in `evidence/`.

| Stage | Wrong | Crashed | Readers opened / closed | Time | File |
|---|---|---|---|---|---|
| Before, first run | 199 | 8 | 30,000 / 0 | 5.41 s | `before/stress-200x16-a.txt` |
| Before, second run | 200 | 10 | 30,000 / 0 | 4.82 s | `before/stress-200x16-b.txt` |
| Fix 1: close every reader | 199 | 10 | 30,000 / 30,000 | 4.82 s | `after/01-close-readers.txt` |
| Fix 2: stop sharing tallies | 0 | 0 | 30,000 / 30,000 | 3.81 s | `after/02-stop-sharing-tallies.txt` |
| Packages and sealed types | 0 | 0 | 30,000 / 30,000 | 4.80 s | `after/03-packages-and-sealed-types.txt` |

Each fix changed only the numbers it should: fix 1 balanced the readers but left the races;
fix 2 removed the races and was faster still. The final version validates every line and
builds immutable records, yet runs at the starter's speed, so correctness was not bought by
making threads wait.

A bad line, on a copy of the data with overweight export container DUA042-07 (26,500 kg)
relabelled `TRANSHIPMENT`:
- **Before** (`before/bad-manifest-original.txt`, one thread so no race interferes): 26,500 kg
  short, 250 overweight instead of 251, no crash, no warning. The overweight container sails.
- **After** (`after/04-bad-manifest-stops-the-run.txt`): no report; the error names
  `VESSEL_042_manifest.log line 7`, and the exit code is 1.

Every push also runs a 200-run regression test and a 500-run stress check on GitHub Actions.

## 5. Design notes

### Why no shared state, rather than thread-safe shared state
Three ways to make the tally correct under load were considered:
1. **Lock everything** with `synchronized`: correct, but workers queue for the lock, which the
   brief rules out.
2. **Concurrent collections** (`ConcurrentHashMap.merge`, `LongAdder`, a concurrent set): each
   structure is safe on its own, but the weight, count and flag of one container are three
   separate updates, and flags arrive in a different order every run.
3. **Share nothing (chosen):** each worker tallies one manifest into its own immutable `Tally`;
   only the calling thread combines them, after `Future.get()`.

Option 3 has nothing to lock, and `Future.get()` gives both a guarantee that the worker's
results are visible and every worker's failure. It merges in file order, so the report is the
same every run, and each part can be unit-tested without threads. The one object that is
genuinely shared, `ReaderCounter`, is a plain counter, so it uses `AtomicInteger`.

### Why a failure stops the run
A bad or unreadable manifest now produces no report and exit code 1, naming the file and line.
Skipping the bad line and reporting the rest was rejected: a skipped line can be an overweight
container, and a complete-looking report that is wrong is the failure this business fears most.
A wrong command or argument is a usage error instead: it prints the usage and exits with code
2, so an operator can tell a typo from a failed tally.

### How transhipment loads slot in
1. Add `TranshipmentConsignment` (a record) in `manifest`, and add it to the `permits` list of
   `Consignment`.
2. The build now fails in `tally/LegalWeightLimits.limitFor` ("the switch expression does not
   cover all possible input values") until its limit is added. It is the only place a limit is
   chosen, and it has no `default`, so it cannot be missed.
3. Add `case "TRANSHIPMENT"` to `ManifestParser`. This is the one step the compiler cannot
   check, because the type arrives as text; forgetting it fails at the first transhipment line
   with the file and line, never silently (`ManifestParserTest.rejectsUnknownConsignmentType`).

`TallyJob`, `ManifestTallier` and `Tally`, where all the concurrency lives, do not change, so
the new type cannot reintroduce the races; the CI guard would catch it if it did.

### Packages and visibility
Split by feature: `manifest` reads and validates files, `tally` applies limits and runs the
workers, `cli` handles commands and the stress harness. A new manifest format touches only
`manifest`; a new rule only `tally`. `TallyJob.create` builds the standard job inside `tally`,
so the command line, the stress harness and the tests all run the same assembly without
depending on each other. Only `ManifestReader` can record a reader as opened or closed,
because those methods are package-private. The report text, the harness's checks and its
output lines are unchanged from the starter, so before and after compare like for like.

## 6. Improvement: a concurrency guard on every push

`ConcurrencyRegressionTest` runs the full tally 200 times on 16 threads against the known
answer and checks every reader is closed, and GitHub Actions runs it, with a 500-run stress
check, on every push and pull request.

**Value:** the operations lead asked that adding transhipment must not bring these bugs back.
The stress mode only protects them if someone remembers to run it and read it; this makes the
check automatic, so a change that shares state again fails the build before it reaches the
clerks. Checked by putting a shared `HashMap` back: the test failed.
