---
name: pr-maintenance
description: Prepare or review focused Android pull requests, verify build evidence and resolve merge conflicts safely.
---

# PR maintenance

- Inspect the intended base, merge base, working tree and complete diff. Separate
  pre-existing edits. Exclude local.properties, SDK paths, signing files, secrets,
  generated build output and unrelated IDE changes.
- During authorized conflict resolution compare both sides with their common
  ancestor. Preserve independent changes and combine documentation entries once.
  Pause for incompatible source choices, schema changes or release versions.
  Check for conflict markers and whitespace errors after resolving.
- Follow AGENTS.md verification. Check CI for the actual head commit if available.
  Distinguish a built APK from a device-tested install. For device changes include
  reproduction steps, device and Android version if tested, and remaining checks.
- Summarize scope, user impact, checks, review findings and outstanding risks.
  Recheck the diff after fixes. Do not imply a PR was merged or checks passed
  without evidence. In review-only mode inspect and report without modifying state.
