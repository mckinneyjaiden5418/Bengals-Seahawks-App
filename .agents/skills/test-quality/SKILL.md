---
name: test-quality
description: Choose and review meaningful regression tests for Java Android changes, bug fixes and test cleanup.
---

# Test quality

1. Name the user-visible failure and the assertion that catches it. Choose the
   smallest layer that reproduces it. Use JVM tests for pure logic and Android
   tests when behavior depends on Room, framework APIs or lifecycle events.
2. Use small local feed fixtures, fixed timestamps and controlled completion order.
   Avoid live publishers, real credentials, sleeps and assertions on private fields.
3. For fixes, show the failure before the change when feasible. Check the corrected
   outcome and a nearby failure case, such as retry after an interrupted refresh.
4. Avoid generated examples, duplicate happy paths and tests that only verify
   mock calls. Before deleting a test, identify where its unique assertions remain
   covered or explain why the behavior is obsolete.
5. Run targeted checks then the repository checks. Report commands, results and
   skipped cases. In review-only mode inspect coverage and supplied results
   without executing builds. Explain which plausible regression would slip through.
