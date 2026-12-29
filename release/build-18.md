## Added

- A source commit identifier in signed release builds so the APK can be checked against its GitHub tag.
- A read-only check for the published update, including its signing certificate, build number and checksum.

## Changed

- The update screen explains what the app verified and when to stop if Play Protect reports a problem.
- Release packages now include a separate publishing checklist with the exact tag, target commit and checksums.

## Fixed

- Prevented debuggable APKs from being accepted as in-app updates.
- Added checks to catch reused build numbers, stale APKs and incorrect release targets before publishing.
