# Dua Timber Exporters: Daily Manifest Tally

![build](https://github.com/Justice-Vargas-Drai/dua-timber-exporters/actions/workflows/build.yml/badge.svg)

Reads the port's manifest files, one per vessel, totals the weight loaded on each vessel and
flags every container over its legal limit (domestic 28,000 kg, export 26,000 kg) before the
ship sails.

The starter version was wrong under load, crashed now and then and leaked a file handle per
manifest. This version is correct under load, closes every file, and stops with a clear error
instead of printing a partial report. The full account is in [DIAGNOSIS.md](DIAGNOSIS.md):
the defects ranked by business risk, before-and-after stress evidence, and the design notes.

| Stress mode, 200 runs on 16 threads | Before | After |
|---|---|---|
| Wrong runs | 199 to 200 | 0 |
| Runs with a crashed worker | 8 to 10 | 0 |
| Readers closed of 30,000 opened | 0 | 30,000 |

## Requirements

- JDK 21 (`java -version` and `mvn -v` should both report 21)
- Maven 3.9 or later

If several JDKs are installed, point `JAVA_HOME` at JDK 21 before building.

## Build and test

Run every command from the project root; the program reads its manifests from `data/`.
The commands are the same in Git Bash, PowerShell and macOS or Linux terminals.

```bash
mvn -q clean package
```

This compiles the code, runs the unit tests and the concurrency regression test (200 full
tallies on 16 threads against the known answer), and builds `target/dua-timber-exporters.jar`.

## Run

```bash
# print today's report: vessels, total weight, overweight containers
java -jar target/dua-timber-exporters.jar run

# check the tally under load against the known answer (default 200 runs on 16 threads)
java -jar target/dua-timber-exporters.jar stress
java -jar target/dua-timber-exporters.jar stress 500 8

# regenerate the sample data and its expected answer (rewrites data/)
java -jar target/dua-timber-exporters.jar generate

# read manifests from another directory (quoted so PowerShell passes it whole)
java "-Dduatimber.data=path/to/manifests" -jar target/dua-timber-exporters.jar run
```

Exit codes: `0` success; `1` the tally failed, so no report was printed and the manifest and
line are logged with the stack trace; `2` the command line was wrong, so the usage is printed.

## Project structure

| Package | Responsibility |
|---|---|
| `com.amalitech.duatimber.manifest` | Reads manifest files and turns each line into a `Consignment`, a sealed type with `DomesticConsignment` and `ExportConsignment` records; rejects bad lines with the file and line number |
| `com.amalitech.duatimber.tally` | Applies the legal limits (`LegalWeightLimits`) and tallies every manifest on a worker pool (`TallyJob`), with no mutable state shared between threads |
| `com.amalitech.duatimber.cli` | The `run`, `stress` and `generate` commands |

Adding a consignment type, such as the coming transhipment loads, is described step by step in
[DIAGNOSIS.md, section 5](DIAGNOSIS.md#5-design-notes).

## Evidence and continuous integration

- `evidence/before/`: stress and report output from the starter, captured before any change.
- `evidence/after/`: the same stress run after each fix, and a bad manifest before and after.
- GitHub Actions (`.github/workflows/build.yml`) builds, runs every test and runs a 500-run
  stress check on JDK 21 for every push and pull request.

## Code style

Follows the AmaliTech Coding Standards (Java Edition). Indentation is four spaces, kept from
the starter so that the before-and-after diffs show only real changes.