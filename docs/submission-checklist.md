# Submission rehearsal

Rehearsed on November 28, 2026 (America/Los_Angeles), from a clean local clone of
committed revision `4200851`. The implementation is also present in GitHub's
`main` branch through merge `2f14059`. The final documentation corrections below
do not change application behavior.

## Verified

- Clean committed checkout includes source, tests, Maven configuration, sample
  input, independent expected reports, README, UML, and the final design PDF.
- The exact README build command, `mvn clean verify`, passed under Oracle
  JDK 17.0.19: 143 unit/component cases and 3 packaged-JAR cases, with zero failures.
- Both README run commands succeeded from the clean checkout.
- All three assignment-sample outputs matched the committed independent JSON
  expectations. Accepted totals: 3 sensors, 4 device events, 5 access records;
  2 malformed/unrecognized lines skipped.
- Empty and malformed-only input produced three `{}` reports silently.
- Default output directory and explicit nested output directories worked.
- Missing `--file` exited 2 with a clear message; nonexistent input exited 1.
  Automated packaged tests also verified output-directory failures.
- Final `docs/design-document.pdf` opened and rendered on all seven pages.
  Its problem statement, pattern analysis, extension scenarios, and UML are present.
- README and architecture PDF links now use the actual committed filename.
- The optional PDF generator now writes `design-generated.pdf`, preserving the
  separately formatted final submission document.
- Markdown links and `git diff --check` passed.

The clean checkout shares the local Maven dependency cache. This verifies a clean
source checkout and Java 17 execution; it is not a test of downloading dependencies
on a machine without a populated cache.

## Submission

Repository link: https://github.com/ynguyen0/cmope-202-individual

Submit that link to the appropriate Canvas assignment and confirm the submission
receipt. Canvas submission has not been performed: no course/assignment destination
or authenticated Canvas session was provided in this chat. Confirm the grader can
access the repository if its visibility is private.
