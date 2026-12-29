# Shared by the Windows release script and the offline fixture tests.
$Repository = 'mckinneyjaiden5418/Bengals-Seahawks-App'
$Package = 'com.mckinneyjaiden.bengalsseahawksapp'
# Public SHA-256 fingerprint independently checked against build-16 and build-17.
$TrustedSigner = '49d45fee3bbc8a4d1773f8f528017d6541ba41cc451d0d536d34871f80de7b3f'

function Get-ReleaseVersion([string]$Gradle) {
    if ($Gradle -notmatch '(?m)^\s*versionCode\s*=\s*([1-9]\d{0,8})\s*$') { throw 'Invalid versionCode' }
    $code = [int]$Matches[1]
    if ($Gradle -notmatch '(?m)^\s*versionName\s*=\s*"([0-9]+(?:\.[0-9]+)+)"\s*$') { throw 'Invalid versionName' }
    $name = $Matches[1]
    [pscustomobject]@{ Code=$code; Name=$name; Tag="build-$code"; Stem="Team-News-v$name-build-$code" }
}

function Assert-NewBuild($Version, [string]$Commit, $Refs, [int]$PreviousCode) {
    if ($Refs['refs/heads/master'] -cne $Commit) { throw 'Commit is not remote master' }
    if ($Version.Code -le $PreviousCode) { throw 'Build must increase from the previous release' }
    foreach ($ref in $Refs.Keys) {
        if ($ref -cmatch '^refs/tags/build-(\d+)$' -and [long]$Matches[1] -ge $Version.Code) {
            throw "Build already used or superseded by $ref"
        }
    }
}

function Assert-Hash([string]$Actual, [string]$Expected) {
    if ($Expected -notmatch '^[0-9a-f]{64}$' -or $Expected -ne $Actual) { throw 'APK SHA-256 mismatch' }
}

function Assert-LiveRelease($Version, [string]$Commit, $Refs, $Release, [string]$Expected) {
    $tag = $Version.Tag
    $target = $Refs["refs/tags/$tag^{}"]
    if (!$target) { $target = $Refs["refs/tags/$tag"] }
    if ($target -cne $Commit) { throw 'Live tag points at the wrong commit' }
    if ($Release.tag_name -cne $tag -or $Release.draft -ne $false -or $Release.prerelease -ne $false) {
        throw 'Wrong or non-stable latest release'
    }
    $assets = @($Release.assets | Where-Object { $_.name -ceq 'team-news.apk' })
    if ($assets.Count -ne 1) { throw 'Expected one team-news.apk' }
    $asset = $assets[0]
    if ($asset.browser_download_url -cne "https://github.com/$Repository/releases/download/$tag/team-news.apk" -or
        $asset.size -lt 1 -or $asset.size -gt 64MB -or $asset.digest -cnotmatch '^sha256:[a-f0-9]{64}$') {
        throw 'Invalid release asset'
    }
    Assert-Hash $asset.digest.Substring(7) $Expected
    return $asset
}

function Assert-ApkInfo($Version, [string]$Commit, [string]$Badging, [string[]]$Signers,
                        [string]$Source, [string]$Manifest) {
    $identity = "package: name='$Package' versionCode='$($Version.Code)' versionName='$($Version.Name)'"
    if (!$Badging.StartsWith($identity) -or $Badging.Contains('application-debuggable')) {
        throw 'Wrong package/version or debuggable APK'
    }
    if ($Signers.Count -ne 1 -or $Signers[0] -ne $TrustedSigner) { throw 'Unexpected signing certificate' }
    if ($Version.Code -ge 18 -and $Source -cne "git:$Commit") { throw 'Wrong embedded source commit' }
    if (!$Manifest.Contains('alerts.FeedMessagingService') -or !$Manifest.Contains('com.google.firebase.provider.FirebaseInitProvider')) {
        throw 'Firebase components missing'
    }
}

function Get-ApkInfo([string]$Path, $Version, [string]$Commit) {
    $sig = & "$Tools/apksigner.bat" verify --verbose --print-certs $Path
    if ($LASTEXITCODE -or !($sig -match 'Verified using v2 scheme .*: true')) { throw 'APK signature verification failed' }
    $certs = @($sig | ForEach-Object {
        if ($_ -match '^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]{64})$') { $Matches[1] }
    })
    $badging = & "$Tools/aapt2.exe" dump badging $Path
    if ($LASTEXITCODE) { throw 'Cannot inspect package' }
    $manifest = & "$Tools/aapt2.exe" dump xmltree $Path --file AndroidManifest.xml
    if ($LASTEXITCODE) { throw 'Cannot inspect manifest' }
    $resources = & "$Tools/aapt2.exe" dump resources $Path
    if ($LASTEXITCODE) { throw 'Cannot inspect resources' }
    $values = @{}
    foreach ($key in 'release_source','google_app_id','project_id','gcm_defaultSenderId') {
        $entry = $resources | Select-String " string/$key$" -Context 0,1 | Select-Object -First 1
        if ($entry -and $entry.Context.PostContext[0] -match '^\s*\(\) "([^"]+)"') {
            $values[$key] = $Matches[1]
        } elseif ($key -ne 'release_source') { throw "Missing Firebase resource $key" }
    }
    Assert-ApkInfo $Version $Commit ($badging -join [Environment]::NewLine) $certs $values.release_source ($manifest -join [Environment]::NewLine)
    [pscustomobject]@{ Signer=$certs[0]; Firebase="$($values.google_app_id)|$($values.project_id)|$($values.gcm_defaultSenderId)" }
}

function Assert-Archive([string]$Path, [string]$Hash) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $Path).Path)
    try {
        if ($zip.Entries.Count -ne 1 -or $zip.Entries[0].FullName -cne 'team-news.apk') { throw 'Unexpected ZIP contents' }
        $stream = $zip.Entries[0].Open()
        try { Assert-Hash (Get-FileHash -InputStream $stream -Algorithm SHA256).Hash $Hash }
        finally { $stream.Dispose() }
    } finally { $zip.Dispose() }
}
