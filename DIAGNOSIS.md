# Diagnosis: Dua Timber Exporters daily manifest tally

Written before any code change, against the
unchanged sample data: 150 manifests, 9,000 containers.
Correct answer (`data/EXPECTED.txt`): 191,802,923 kg loaded, 251 overweight containers, 251 flags.

**Result after the fixes:** 200 of 200 stress runs correct (before: 199 to 200 wrong), every
fix 2 removed the races and was faster still. The final version validates every line and
builds immutable records, yet runs at the starter's speed, so correctness was not bought by
making threads wait.
manifest line now stops the run with its file and line, where it was dropped without a word.
Before-and-after evidence is in section 4; design notes in section 5.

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

