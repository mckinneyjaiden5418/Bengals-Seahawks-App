# No network, credentials, Gradle or publishing. Run with pwsh or Windows PowerShell.
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/checks.ps1"

function Expect-Rejection([string]$Reason, [scriptblock]$Action) {
    try { & $Action | Out-Null }
    catch {
        if ($_.Exception.Message -notlike "*$Reason*") { throw }
        Write-Output "Rejected: $Reason"
        return
    }
    throw "Accepted invalid fixture: $Reason"
}

$commit = 'a' * 40
$wrong = 'b' * 40
$hash = 'c' * 64
$v = Get-ReleaseVersion ("versionCode = 18" + [Environment]::NewLine + 'versionName = "1.15"')
$refs = @{'refs/heads/master'=$commit; 'refs/tags/build-17'=$wrong}
Assert-NewBuild $v $commit $refs 17
Expect-Rejection 'not remote master' { Assert-NewBuild $v $wrong $refs 17 }
Expect-Rejection 'must increase' { Assert-NewBuild $v $commit $refs 18 }
$refs['refs/tags/build-19'] = $wrong
Expect-Rejection 'superseded' { Assert-NewBuild $v $commit $refs 17 }
$refs.Remove('refs/tags/build-19')
$refs['refs/tags/build-18'] = $commit
Expect-Rejection 'already used' { Assert-NewBuild $v $commit $refs 17 }

$asset = @{name='team-news.apk';size=1234;digest="sha256:$hash";
    browser_download_url="https://github.com/$Repository/releases/download/build-18/team-news.apk"}
$live = @{draft=$false;prerelease=$false;tag_name='build-18';assets=@($asset)}
$null = Assert-LiveRelease $v $commit $refs $live $hash
Expect-Rejection 'SHA-256 mismatch' { Assert-LiveRelease $v $commit $refs $live ('d' * 64) }
Expect-Rejection 'wrong commit' { Assert-LiveRelease $v $wrong $refs $live $hash }
$refs['refs/tags/build-18^{}'] = $wrong
Expect-Rejection 'wrong commit' { Assert-LiveRelease $v $commit $refs $live $hash }
$refs.Remove('refs/tags/build-18^{}')
$live.tag_name = 'build-17'
Expect-Rejection 'non-stable' { Assert-LiveRelease $v $commit $refs $live $hash }
$live.tag_name = 'build-18'
# A bad build-18 tag stays reserved after restoring build-17 as Latest.
$good = Get-ReleaseVersion ("versionCode = 17" + [Environment]::NewLine + 'versionName = "1.14"')
$fixed = Get-ReleaseVersion ("versionCode = 19" + [Environment]::NewLine + 'versionName = "1.16"')
$refs['refs/tags/build-18'] = $wrong
$live.tag_name = 'build-17'
$asset.browser_download_url = $asset.browser_download_url.Replace('build-18','build-17')
$null = Assert-LiveRelease $good $wrong $refs $live $hash
Expect-Rejection 'already used' { Assert-NewBuild $v $commit $refs $good.Code }
Assert-NewBuild $fixed $commit $refs $good.Code

$asset.name = 'app-debug.apk'
Expect-Rejection 'Expected one' { Assert-LiveRelease $good $wrong $refs $live $hash }

$badge = "package: name='$Package' versionCode='18' versionName='1.15'"
$source = "git:$commit"
$manifest = 'alerts.FeedMessagingService com.google.firebase.provider.FirebaseInitProvider'
Assert-ApkInfo $v $commit $badge @($TrustedSigner) $source $manifest
Expect-Rejection 'certificate' { Assert-ApkInfo $v $commit $badge @($hash) $source $manifest }
Expect-Rejection 'certificate' { Assert-ApkInfo $v $commit $badge @($TrustedSigner,$hash) $source $manifest }
Expect-Rejection 'source commit' { Assert-ApkInfo $v $commit $badge @($TrustedSigner) "git:$wrong" $manifest }
Expect-Rejection 'Firebase' { Assert-ApkInfo $v $commit $badge @($TrustedSigner) $source '' }
foreach ($bad in @($badge.Replace('18','17'),$badge.Replace('1.15','1.14'),
        $badge.Replace($Package,'different'), "$badge application-debuggable")) {
    Expect-Rejection 'Wrong package/version' { Assert-ApkInfo $v $commit $bad @($TrustedSigner) $source $manifest }
}

$dir = Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory $dir | Out-Null
try {
    Set-Content "$dir/team-news.apk" 'fixture'
    $digest = (Get-FileHash "$dir/team-news.apk").Hash
    Compress-Archive "$dir/team-news.apk" "$dir/good.zip"
    Assert-Archive "$dir/good.zip" $digest
    Expect-Rejection 'SHA-256 mismatch' { Assert-Archive "$dir/good.zip" $hash }
    Set-Content "$dir/extra.apk" 'extra'
    Compress-Archive "$dir/*.apk" "$dir/bad.zip"
    Expect-Rejection 'ZIP contents' { Assert-Archive "$dir/bad.zip" $digest }
} finally {
    foreach ($file in 'team-news.apk','extra.apk','good.zip','bad.zip') {
        Remove-Item -LiteralPath (Join-Path $dir $file) -ErrorAction SilentlyContinue
    }
    [IO.Directory]::Delete($dir)
}
'Release checks passed'
