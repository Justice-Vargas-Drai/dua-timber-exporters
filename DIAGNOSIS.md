# Diagnosis: Dua Timber Exporters daily manifest tally

Written before any code change, against the
unchanged sample data: 150 manifests, 9,000 containers.
Correct answer (`data/EXPECTED.txt`): 191,802,923 kg loaded, 251 overweight containers, 251 flags.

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