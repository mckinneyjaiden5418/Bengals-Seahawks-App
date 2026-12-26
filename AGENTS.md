# Bengals & Seahawks News

## Purpose

Build a reliable Java news reader for Bengals and Seahawks fans. The primary test
phone is a Samsung Galaxy A35. Source selection and timely alerts are goals.
Verify what exists in the current branch before describing features as shipped.
This is a learning-focused Android application. Prefer small, reviewable vertical
slices and explain non-obvious Java or Android decisions in the change summary.

## Technical constraints

- Write application code in Java unless the task explicitly calls for Kotlin.
- Keep activities and fragments focused on rendering and user interaction.
- Put feed/cache coordination behind a repository and persistence behind Room DAOs.
- Keep network and database work off the main thread.
- Do not add a dependency-injection framework or a new Gradle module without a
  concrete need and an explanation of the trade-off.
- Never commit API keys, signing credentials, `local.properties`, or machine-local
  Android SDK paths.

## Verification

Use the repository wrapper from the project root (on Windows use `.\gradlew.bat`).
Run the narrowest relevant tests while iterating. Before completing a change, run:

```bash
./gradlew test
./gradlew lint
./gradlew assembleDebug
```

For UI or device-dependent behavior, also describe the manual Android Studio or
physical-device check that remains to be performed.

## Change discipline

- Keep each task to one milestone or behavior.
- Add or update tests for business logic and regressions.
- Do not silently replace an RSS source or change its team assignment.
- Keep documentation honest about implemented versus planned functionality.

## Change workflow

1. Start from the intended base (normally `master`). Check local changes first.
   Keep unrelated work intact and explain non-obvious design choices.
2. For feed, UI, storage or notification changes, use
   [$android-news-review](.agents/skills/android-news-review/SKILL.md).
   For behavior changes, fixes and test edits, use
   [$test-quality](.agents/skills/test-quality/SKILL.md).
3. For nontrivial work and before opening a PR, ask the independent
   [reviewer](.codex/agents/reviewer.toml) to review the final diff. Supply the
   original request, base, changed paths and check results. Resolve confirmed
   issues, rerun affected checks and request another review after substantive fixes.
   If unavailable, perform a separate self-review and disclose that limitation.
4. Use [$pr-maintenance](.agents/skills/pr-maintenance/SKILL.md) for PR preparation,
   CI checks and conflicts. Follow the [PR template](.github/pull_request_template.md). Only publish or merge when authorized.
