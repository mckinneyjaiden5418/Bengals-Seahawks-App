# Run from a trusted checkout on the original signing PC.
[CmdletBinding()]
param([switch]$Publish, [string]$TestedSha256)
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
$repo = "mckinneyjaiden5418/Bengals-Seahawks-App"
$dir = "app/build/outputs/apk/release"
$apk = "$dir/team-news.apk"
if (!$Publish) {
    if (!(Test-Path app/google-services.json)) { throw "Missing Android Firebase config" }
    if (!$env:JAVA_HOME) { $env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr" }
    & .\gradlew.bat --no-daemon -PpersonalUpdate assembleRelease
    if ($LASTEXITCODE -ne 0) { throw "Build failed" }
    Copy-Item "$dir/app-release.apk" $apk -Force
    (Get-FileHash $apk).Hash
    return
}
if ($TestedSha256 -notmatch '^[a-fA-F0-9]{64}$' -or (Get-FileHash $apk).Hash -ne $TestedSha256) {
    throw "Supply -TestedSha256 matching the tested APK"
}
$head = git rev-parse HEAD
if ($LASTEXITCODE -ne 0) { throw "Use a git checkout" }
$master = gh api "repos/$repo/commits/master" --jq .sha
if ($LASTEXITCODE -ne 0 -or $head -ne $master) { throw "Update to the current master commit" }
$changes = git status --porcelain
if ($LASTEXITCODE -ne 0 -or $changes) { throw "Use a clean checkout" }
$meta = Get-Content "$dir/output-metadata.json" -Raw | ConvertFrom-Json
$item = $meta.elements[0]
if ($item.outputFile -ne "app-release.apk" -or !$item.versionCode -or
        (Get-FileHash "$dir/app-release.apk").Hash -ne $TestedSha256) { throw "Mismatched release output" }
$tag = "build-$($item.versionCode)"
gh release create $tag $apk --repo $repo --target $head --title "Team News $($item.versionName)" --generate-notes --latest
if ($LASTEXITCODE -ne 0) { throw "Release failed. Check GitHub before retrying." }
