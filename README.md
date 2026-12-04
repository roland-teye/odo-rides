# Odo Rides: Daily Driver Settlement

The end-of-day job that reads the day's trip logs and totals what each driver earned: 80% of the
fare on a standard ride and 70% on a pool ride, in pesewas.



| Document | What it covers |
|---|---|
| [DIAGNOSIS.md](DIAGNOSIS.md) | The defects, their root causes, why they were intermittent, and their risk to the business. Committed before the first fix. |
| [EVIDENCE.md](EVIDENCE.md) | Break fown of Stress-harness results before and after. |
| [DESIGN.md](DESIGN.md) | Key design decisions and the alternatives considered, how to add delivery trips safely, and the improvement (a trip is paid once). |

## Running it

You need JDK 21 or later. Sample data is in `data/`.

```bash
javac -d target/classes -sourcepath src/main/java \
      src/main/java/com/amalitech/odorides/BatchTally.java

# run the job once and print the driver earnings
java -cp target/classes com.amalitech.odorides.BatchTally run

# run the job many times and check each result against data/EXPECTED.txt
# (default 200 runs on 16 threads; both numbers must be whole numbers from 1)
java -cp target/classes com.amalitech.odorides.BatchTally stress
java -cp target/classes com.amalitech.odorides.BatchTally stress 500 8     # runs, then threads

# regenerate the sample data (rewrites the logs in data/ and the expected answer)
java -cp target/classes com.amalitech.odorides.BatchTally generate
```

The stress summary shows how many runs gave a wrong total, how many failed loudly (an exception
from the job), and how many log readers were opened and closed. On the fixed code it should always
read 0 wrong, 0 failed and opened equal to closed.

## When the data is bad

The job refuses to print a payout if any log file has a problem, and names the file and line:

- a trip type it does not know (for example `DELIVERY`, until deliveries are added: see DESIGN.md §6)
- a fare that is not a whole number, or a line without exactly 4 fields
- a log file that cannot be read, or is not valid UTF-8
- a trip ID that appears more than once, in one file or across files (for example, a log delivered twice)

Fix the data and run again. A partial total is never printed.

## Tests and checks

```bash
mvn verify                                    # 108 tests, and fails below 100% line or branch coverage
mvn -Djacoco.skip=true test-compile org.pitest:pitest-maven:mutationCoverage   # mutation testing
```

Coverage report: `target/site/jacoco/index.html`. Mutation report: `target/pit-reports/index.html`.
