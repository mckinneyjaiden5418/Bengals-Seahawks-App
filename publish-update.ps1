# Run from the original signing PC. Only -Publish can write to GitHub.
[CmdletBinding(DefaultParameterSetName='Prepare')]
param(
    [Parameter(Mandatory, ParameterSetName='Verify')][switch]$Verify,
    [Parameter(Mandatory, ParameterSetName='Live')][switch]$CheckLive,
    [Parameter(Mandatory, ParameterSetName='Publish')][switch]$Publish,
    [Parameter(Mandatory, ParameterSetName='Verify')]
    [Parameter(Mandatory, ParameterSetName='Live')]
    [Parameter(Mandatory, ParameterSetName='Publish')]
    [ValidatePattern('^[a-f0-9]{40}$')][string]$ExpectedCommit,
    [Parameter(Mandatory, ParameterSetName='Verify')]
    [Parameter(Mandatory, ParameterSetName='Live')]
    [Parameter(Mandatory, ParameterSetName='Publish')]
    [ValidatePattern('^[a-f0-9]{64}$')][string]$TestedSha256
)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
. "$PSScriptRoot/release/checks.ps1"
if (!$env:JAVA_HOME) { $env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr" }
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk" }
$Tools = "$env:ANDROID_HOME/build-tools/36.1.0"
$remote = "https://github.com/$Repository.git"

function Get-PublicRefs {
    $rows = git ls-remote $remote refs/heads/master 'refs/tags/build-*'
    if ($LASTEXITCODE) { throw 'Cannot verify GitHub refs' }
    $refs = @{}
    foreach ($row in $rows) {
        $sha, $ref = $row -split '\s+', 2
        $refs[$ref] = $sha
    }
    if (!$refs['refs/heads/master']) { throw 'Missing master' }
    return $refs
}

function Assert-Checkout {
    $branch = git branch --show-current
    $commit = git rev-parse HEAD
    $changes = git status --porcelain --untracked-files=all
    if ($LASTEXITCODE -or $branch -cne 'master' -or $commit -cne $head -or $changes) {
        throw 'Use a clean checkout of the expected master commit'
    }
}

function Read-Version([string]$Commit) {
    $file = git show "${Commit}:app/build.gradle.kts"
    if ($LASTEXITCODE) { throw 'Fetch master and tags first' }
    Get-ReleaseVersion ($file -join [Environment]::NewLine)
}

function Get-LiveApk($Version, [string]$Commit, [string]$Digest) {
    $asset = Assert-LiveRelease $Version $Commit $refs $latest $Digest
    $file = "$temp/public.apk"
    Invoke-WebRequest -UseBasicParsing -Uri $asset.browser_download_url -OutFile $file
    if ((Get-Item $file).Length -ne $asset.size) { throw 'Public size mismatch' }
    Assert-Hash (Get-FileHash $file).Hash $Digest
    Get-ApkInfo $file $Version $Commit
}

$head = git rev-parse HEAD
if ($LASTEXITCODE) { throw 'Expected a git checkout' }
if (!$CheckLive) {
    Assert-Checkout
    if ($ExpectedCommit -and $ExpectedCommit -cne $head) { throw 'Unexpected source commit' }
}
$refs = Get-PublicRefs
$latest = Invoke-RestMethod "https://api.github.com/repos/$Repository/releases/latest"
$temp = Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory $temp | Out-Null
try {
    if ($CheckLive) {
        $version = Read-Version $ExpectedCommit
        $info = Get-LiveApk $version $ExpectedCommit $TestedSha256
        "Verified live $($version.Tag) at $ExpectedCommit, SHA-256 $TestedSha256, signer $($info.Signer)"
        return
    }
    $version = Read-Version $head
    $previous = $refs["refs/tags/$($latest.tag_name)^{}"]
    if (!$previous) { $previous = $refs["refs/tags/$($latest.tag_name)"] }
    if (!$previous) { throw 'Missing previous release tag' }
    $oldVersion = Read-Version $previous
    Assert-NewBuild $version $head $refs $oldVersion.Code
    git merge-base --is-ancestor $previous $head
    if ($LASTEXITCODE) { throw 'Previous release not in master history' }
    $folder = "build/$($version.Stem)"
    $zipName = "$($version.Stem).zip"
    $notes = "release/$($version.Tag).md"
    if (!(Test-Path $notes -PathType Leaf)) { throw "Missing versioned notes $notes" }
    git ls-files --error-unmatch -- $notes | Out-Null
    if ($LASTEXITCODE) { throw 'Release notes must be committed' }
    $priorAsset = @($latest.assets | Where-Object { $_.name -ceq 'team-news.apk' })
    if ($priorAsset.Count -ne 1) { throw 'Missing prior APK' }
    $prior = Get-LiveApk $oldVersion $previous ($priorAsset[0].digest -replace '^sha256:', '')
    $apk = "$temp/team-news.apk"
    if ($PSCmdlet.ParameterSetName -eq 'Prepare') {
        if (Test-Path $folder) { throw "Already prepared. Verify the existing ZIP in $folder" }
        if (!(Test-Path app/google-services.json)) { throw 'Missing Android Firebase config' }
        & .\gradlew.bat --no-daemon --no-build-cache -PpersonalUpdate "-PreleaseSource=$head" :app:clean :app:assembleRelease
        if ($LASTEXITCODE) { throw 'Release build failed' }
        Copy-Item 'app/build/outputs/apk/release/app-release.apk' $apk
    } else {
        Assert-Archive "$folder/$zipName" $TestedSha256
        Expand-Archive -LiteralPath "$folder/$zipName" -DestinationPath $temp
        Assert-Hash (Get-FileHash $apk).Hash $TestedSha256
    }
    $info = Get-ApkInfo $apk $version $head
    if ($prior.Signer -ne $info.Signer -or $prior.Firebase -cne $info.Firebase) {
        throw 'Signing certificate or Firebase project changed'
    }
    $hash = (Get-FileHash $apk).Hash.ToLowerInvariant()
    $size = (Get-Item $apk).Length
    if ($size -gt 64MB) { throw 'APK exceeds updater limit' }
    Assert-Checkout
    Assert-NewBuild $version $head (Get-PublicRefs) $oldVersion.Code
    $tag = $version.Tag
    $title = "v$($version.Name)"
    if ($PSCmdlet.ParameterSetName -eq 'Prepare') {
        $stage = "$temp/packet"
        New-Item -ItemType Directory $stage | Out-Null
        Compress-Archive -LiteralPath $apk -DestinationPath "$stage/$zipName"
        Assert-Archive "$stage/$zipName" $hash
        $zipHash = (Get-FileHash "$stage/$zipName").Hash.ToLowerInvariant()
        @("$hash  team-news.apk","$zipHash  $zipName") | Set-Content "$stage/SHA256SUMS.txt" -Encoding ascii
        Copy-Item $notes "$stage/Release-notes.md"
        @"
# Team News $title

- versionName $($version.Name), versionCode $($version.Code)
- New tag $tag on [commit $head](https://github.com/$Repository/commit/$head)
- Extract $zipName and attach only team-news.apk ($size bytes).
- APK SHA-256 $hash
- Certificate SHA-256 $($info.Signer) matches $($oldVersion.Tag).
- Non-debuggable, package $Package, Firebase identifiers match.

Before publishing, compare the extracted file hash with the tested hash and run

    .\publish-update.ps1 -Verify -ExpectedCommit $head -TestedSha256 $hash

[Create a stable latest release](https://github.com/$Repository/releases/new) with title $title and Release-notes.md. After publishing run

    .\publish-update.ps1 -CheckLive -ExpectedCommit $head -TestedSha256 $hash
"@ | Set-Content "$stage/Publishing.md" -Encoding utf8
        New-Item -ItemType Directory -Force build | Out-Null
        Move-Item -LiteralPath $stage -Destination $folder
        "Prepared $folder/$zipName. Read Publishing.md. Nothing published."
    } elseif ($Publish) {
        if ((Read-Host "Type $tag to publish this public GitHub release") -cne $tag) { throw 'Cancelled' }
        Assert-Checkout
        Assert-NewBuild $version $head (Get-PublicRefs) $oldVersion.Code
        Assert-Hash (Get-FileHash $apk).Hash $TestedSha256
        gh release create $tag $apk --repo $Repository --target $head --title $title --notes-file $notes --latest
        if ($LASTEXITCODE) { throw 'Check GitHub before retrying' }
    } else {
        'Dry run passed. Nothing published.'
    }
    "$tag $head APK SHA-256 $hash"
} finally {
    # Remove only the private temporary directory we created for this invocation.
    if ((Split-Path $temp -Leaf) -match '^[0-9a-f]{32}$' -and
        (Split-Path $temp -Parent) -eq [IO.Path]::GetTempPath().TrimEnd('\','/')) {
        Remove-Item -LiteralPath $temp -Recurse -Force
    }
}
