# Manual release checklist

## Why this changed

The old prepare step copied whichever APK Gradle produced into a reusable path.
The publish step compared a supplied hash with two copies and read build output
metadata. It could associate an old APK with a newer clean HEAD. In the public
history, build-10 and build-11 both resolve to b79c63e. Leave published tags
alone. Starting with build 18, a release prepared here carries its source SHA
inside the signed APK. This is a consistency check for a trusted signing PC,
not an independent proof of how the binary was built.

The phone looks for the latest stable release, an increasing build-N tag and
the exact GitHub team-news.apk URL. It checks the size (up to 64 MiB),
SHA-256, package, versionCode and matching single signing identity. From
build 18 it rejects debuggable APKs. The desktop script additionally verifies
the tag's actual commit, source marker, versionName, APK v2 signature and
Firebase components. The device does not query Git history.

## Prepare on the original Windows PC

1. Keep the original signing identity and app/google-services.json private.
   Use Git, Windows PowerShell 5.1 or pwsh, Android Studio JBR, SDK 36.1
   and build-tools 36.1.0. No gh login is needed for manual releases.
   The source repository and prior stable release must be publicly readable.
2. Before merging, increase versionCode above **every** existing build tag and
   update versionName in app/build.gradle.kts. Commit release/build-N.md
   with Added, Changed and Fixed sections. Review CI and the diff.
3. After merge approval and passing CI, run from the repository root.

~~~powershell
git switch master
git fetch origin master --tags
git merge --ff-only origin/master
git status --short
.\release\test-checks.ps1
.\publish-update.ps1
~~~

The script checks clean local master against the live repository before
and after building. It downloads and verifies the previous stable APK
against its published digest and the pinned public certificate fingerprint,
checks Firebase app, project and sender IDs against it, and builds from clean
app output without the build cache. It never exports signing keys.
If the versioned folder exists, reuse its verified ZIP. Do not overwrite it.

## Verify, publish, check again

1. Open build/Team-News-vVERSION-build-N/Publishing.md. Extract the named ZIP
   to a new empty directory. **Upload only team-news.apk from that ZIP.**
   Ignore app/build, debug and CI artifacts. Keep SHA256SUMS.txt and the
   release packet for comparison. Compare the extracted APK with the checklist.

~~~powershell
Get-FileHash -Algorithm SHA256 -LiteralPath .\team-news.apk
~~~

2. Record the tested hash independently. From the repository root run the
   generated -Verify command using that hash and the full commit you reviewed.
   It rechecks the ZIP, embedded source, signer, live master and unused build.
   A successful dry run does not test installation. Check the A35 in place
   when available. If you test through the updater after publishing, record
   that the hardware check is pending. Never bypass a harmful-app warning.
3. On [GitHub](https://github.com/mckinneyjaiden5418/Bengals-Seahawks-App/releases/new)
   create the exact new build-N tag on that full commit. Use the generated
   title and Release-notes.md. Mark latest, leave pre-release unchecked,
   confirm the single attachment and publish manually.
4. Run the generated -CheckLive command with the same SHA and tested hash.
   It reads the latest stable release, resolves lightweight or annotated
   tags, downloads the actual APK to temporary storage and verifies it.
   It makes no GitHub changes. A fresh checkout needs the target commit
   locally. Older builds lack the source marker, so historical checks cannot
   prove their APK came from a given source tree.
5. On the A35 verify update detection, bookmarks, searches, source preferences,
   alerts, Firebase delivery, Game Day connection and update checks after
   restarting. Compare the [measurement snapshots](measurements.md).

Only with explicit publishing approval, an authenticated GitHub CLI and the
tested artifact, replace -Verify with -Publish and type the exact requested
tag when prompted. Never use this in unattended CI. On any error inspect
GitHub before retrying. If a wrong build was distributed, stop rolling it
out, preserve evidence and ship a corrected higher build with a new tag.
Do not repoint tags or replace an APK under the same versionCode. An existing
installation will skip that code. Do not uninstall to fix a signing mismatch.

## Recover from an incorrect latest release

Preparation deliberately stops if the latest stable release fails validation.
If, for example, build-18 was published against build-17 source, keep the bad
tag in place. With the maintainer's approval, mark the last known good,
independently verified release as **Latest** on GitHub. Only use a release
cleared for distribution. Never use a build under active safety investigation
as a rollback target. Run that good release's -CheckLive command with its
original commit and hash. If no trusted baseline is available, stop and
investigate rather than bypassing the certificate or digest checks.

Build the correction from merged master with a versionCode higher than every
tag and every distributed APK, including the bad one. In the example use
at least build-19. Even while build-17 is Latest, build-18 remains reserved.
This does not downgrade devices that already installed build-18. Verify the
corrected update in place and repeat the normal preflight and live checks.

## Installer warnings

A checksum and signature match do not resolve a Play Protect finding.
Cancel installation on a harmful-app warning. Keep Play Protect enabled,
run a scan and follow the device's remediation prompt. Record the exact
warning, Android version and package/build details. Review the
[warning categories](https://developers.google.com/android/play-protect/warning-dev-guidance)
and use [Google's appeal form](https://support.google.com/googleplay/android-developer/contact/protectappeals)
if review indicates a mistaken classification. Never share credentials,
private keys or an app access code.
