---
name: android-news-review
description: Review Android feed, source, Room, lifecycle and notification changes in the Bengals and Seahawks app.
---

# Android news review

Trace one changed story from FeedClient through NewsRepository, Room, NewsViewModel
and MainActivity. Follow the actual paths on the branch. Apply only relevant checks.

- Hold a Bengals response, select Seattle, then finish the first request. Verify
  Seattle still refreshes and an old result cannot overwrite its status. Repeat
  after rotation and returning from the background. Keep I/O off the main thread.
- Try a timeout, malformed item and empty feed. Preserve cached headlines and
  distinguish stale data from a successful refresh. Check publication time versus
  fetch time, team assignment, attribution and safe HTTP(S) links.
- Replay an item, bookmark it during refresh and reopen offline. Verify stable
  identity, correct ordering, no duplicate rows, and survival of saved stories
  through cleanup and migrations. Check both teams when URLs overlap.
- When preferences or alerts change, trace disabled sources, denied permission,
  retries, initial sync, duplicate delivery and notification taps. Avoid alerting
  for historical imports. Check battery cost and distinguish polling from push.
- For UI changes check system bars, readable text at large font sizes, accessible
  controls and empty, loading and error states on the A35 or an emulator.

Report concrete triggers, expected and observed outcomes, and untested paths.
During read-only review trace these cases in code and flag missing runtime evidence.
