# Testing_Project

Team 27

Banking system for the Software Testing term project: a Java back end, three web pages
(login, client dashboard, admin) and the tests for them.

## Requirements

- JDK 17 or newer
- Maven (IntelliJ IDEA already includes it)
- Google Chrome, only for the GUI tests

## Run the application

```
mvn compile exec:java
```

Then open http://localhost:8080/login.html

| ID | Password | Role | Account state | Credit score |
|---|---|---|---|---|
| ACC-1001 | 1234 | Client | Verified | 720 |
| ACC-1002 | 1234 | Client | Verified | 550 |
| ACC-1003 | 1234 | Client | Suspended | 680 |
| ACC-1004 | 1234 | Client | Closed | 640 |
| ACC-1005 | 1234 | Client | Unverified | 700 |
| ACC-0001 | admin123 | Administrator | | |

The data is kept in memory, so it is reset when the application restarts.

## Run the tests

| What | Command | Result |
|---|---|---|
| Unit, integration and server tests, with coverage | `mvn test` | `target/site/jacoco/index.html` |
| GUI tests (Selenium) | `mvn test -Pgui` | console |
| Mutation testing | `mvn test-compile org.pitest:pitest-maven:mutationCoverage` | `target/pit-reports/index.html` |
| Defect tests against the code as given | `mvn clean test -Poriginal` | 9 failures expected, one per defect |

Run `mvn clean` after the last command, before running the other ones again.

In IntelliJ IDEA: File > Open, choose this folder, then open the Maven panel and its Terminal
or "Execute Maven Goal" button. To start the application, run `BankingServer`.

## Folders

- `original/` the code as it was given to us, unchanged
- `src/main/java/banking/` the corrected and extended code
- `src/main/resources/web/` the three pages
- `src/test/java/banking/` the tests
- `docs/Test_Report.docx` the test report
- `docs/tdd/` test output from each step of the TDD cycle
