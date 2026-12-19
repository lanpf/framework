# Unit Testing Rules

## Phase and boundaries

- **TEST-PHASE-001** **[DEFAULT][BASELINE]** — Prefer fast unit and module-contract tests during development. Write and run a focused integration regression with the change when SQL, transaction commit, wiring, or middleware semantics matter.
- **TEST-LOCATION-001** **[REQUIRED][BASELINE]** — Keep unit and module contract tests in the tested module's `src/test`.
- **TEST-BEHAVIOR-001** **[REQUIRED][BASELINE]** — Verify observable behavior and public contracts rather than unnecessary implementation details.
- **TEST-MOCK-001** **[REQUIRED][BASELINE]** — In unit tests, mock only injected external collaborators; do not partially mock or spy on the subject under test.

## Structure and naming

- **TEST-REUSE-001** **[DEFAULT][BASELINE]** — Extract test support only for stable and meaningful reuse; do not create a common test base merely to remove small duplication.
- **TEST-UNIT-CLASS-NAME-001** **[REQUIRED][BASELINE]** — Name unit and module contract tests `*Test`.
- **TEST-UNIT-RUNNER-001** **[REQUIRED][BASELINE]** — Run unit and module contract tests with Maven Surefire in the test phase.
- **TEST-METHOD-NAME-001** **[DEFAULT][BASELINE]** — Name test methods `should<ExpectedBehavior>` to state the observable behavior directly.
