param(
    [ValidateSet('phone-light','phone-dark','tablet-light','tablet-dark')]
    [string]$Variant = 'phone-light',
    [string]$Device = '10ADBY2GH30038C',
    [ValidatePattern('^[a-zA-Z0-9-]*$')]
    [string]$EvidenceRun = '',
    [switch]$SkipInstall,
    [ValidateSet('', 'offline', 'send', 'resume')]
    [string]$RecoveryPhase = '',
    [ValidatePattern('^[a-zA-Z0-9-]*$')]
    [string]$RecoveryRun = '',
    [ValidateRange(1,65535)]
    [int]$BackendPort = 54321,
    [string]$AppPackage = 'com.example.booking_app.adminlocal',
    [string]$AppApk = 'app/build/outputs/apk/debug/app-debug.apk',
    [string]$TestApk = 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk',
    [ValidatePattern('^[a-zA-Z0-9_.#,]*$')]
    [string]$TestFilter = '',
    [string]$StatusFile = '.gradle/admin-local-status.json',
    [string]$Deno = 'C:/Users/ACER/AppData/Local/npm-cache/_npx/05b6ef7b13673c57/node_modules/deno/deno.exe'
)
$ErrorActionPreference = 'Stop'
$captureVariant = if ($EvidenceRun) { "$EvidenceRun/$Variant" } else { $Variant }
$adminRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
Set-Location -LiteralPath $adminRoot
$adb = Join-Path $env:LOCALAPPDATA 'Android/Sdk/platform-tools/adb.exe'
$attached = (& $adb devices -l) -match ("^" + [regex]::Escape($Device) + "\s+device(?:\s|$)")
if (!$attached) { throw 'ADB cannot reach the selected device' }
$status = Get-Content -LiteralPath $StatusFile -Raw | ConvertFrom-Json
if ($status.API_URL -notmatch '^http://127\.0\.0\.1:\d+$') { throw 'Only local Supabase is permitted' }
if ($RecoveryPhase -and (!$RecoveryRun -or $AppPackage -ne 'com.example.booking_app.adminlocal')) {
    throw 'Recovery requires a named run on the isolated app'
}
$env:SUPABASE_URL = $status.API_URL
$env:SUPABASE_SERVICE_ROLE_KEY = $status.SERVICE_ROLE_KEY
$env:FIREBASE_PROJECT_ID = 'demo-admin-repair'
$env:FIRESTORE_EMULATOR_HOST = '127.0.0.1:18080'
$env:FIREBASE_AUTH_EMULATOR_HOST = '127.0.0.1:19099'
$rulesPayload = @{ rules = @{ files = @(@{ content = [System.IO.File]::ReadAllText((Join-Path $adminRoot 'firestore.rules')) }) } } | ConvertTo-Json -Depth 5
Invoke-RestMethod -Method Put -Uri 'http://127.0.0.1:18080/emulator/v1/projects/demo-admin-repair:securityRules' -ContentType 'application/json' -Body ([System.Text.Encoding]::UTF8.GetBytes($rulesPayload)) | Out-Null
if ($RecoveryPhase -ne 'resume') {
    & $Deno run --allow-env --allow-net --no-lock supabase/functions/admin-ui-fixture.local.ts
    if ($LASTEXITCODE -ne 0) { throw 'Local fixture failed' }
}
if (-not $SkipInstall) {
    & $adb -s $Device install -r $AppApk
    if ($LASTEXITCODE -ne 0) { throw 'App install failed' }
    & $adb -s $Device install -r -t $TestApk
    if ($LASTEXITCODE -ne 0) { throw 'Test APK install failed' }
}
$density = (& $adb -s $Device shell wm density) -join "`n"
$previousOverride = if ($density -match 'Override density:\s*(\d+)') { $Matches[1] } else { $null }
$previousReverse = @{}
& $adb -s $Device reverse --list | ForEach-Object {
    if ($_ -match '\s(tcp:\d+)\s(tcp:\d+)\s*$') { $previousReverse[$Matches[1]] = $Matches[2] }
}
$mappedPorts = @()
$edgeLinkJob = $null
try {
    foreach ($port in @(18080,19099,54321)) {
        $hostPort = if ($port -eq 54321) { $BackendPort } else { $port }
        & $adb -s $Device reverse "tcp:$port" "tcp:$hostPort"
        if ($LASTEXITCODE -ne 0) { throw 'adb reverse failed' }
        $mappedPorts += "tcp:$port"
    }
    if ($Variant.StartsWith('tablet')) {
        & $adb -s $Device shell wm density 240
        if ($LASTEXITCODE -ne 0) { throw 'Tablet density override failed' }
    }
    & $adb -s $Device shell input keyevent KEYCODE_WAKEUP
    & $adb -s $Device shell wm dismiss-keyguard
    $recoveryTest = 'com.example.booking_app.feature.admin.AdminLocalInteractionTest#resumeCommittedCommandsAfterProcessStop'
    $selection = if ($RecoveryPhase) { @('-e','class',$recoveryTest,'-e','recoveryPhase',$RecoveryPhase,'-e','recoveryRun',$RecoveryRun) }
        elseif ($TestFilter) { @('-e','class',$TestFilter) }
        else { @('-e','package','com.example.booking_app.feature.admin','-e','notClass',$recoveryTest) }
    $arguments = @('-s',$Device,'shell','am','instrument','-w','-r') + $selection + @(
        '-e','localSupabaseKey',$status.PUBLISHABLE_KEY,'-e','captureVariant',$captureVariant,
        "${AppPackage}.test/com.example.booking_app.feature.admin.AdminLocalTestRunner")
    if ($RecoveryPhase -eq 'offline') {
        $edgeLinkJob = Start-Job -ArgumentList $adb,$Device,$BackendPort,$RecoveryRun -ScriptBlock {
            param($adb, $device, $backend, $run)
            foreach ($step in @('broadcast down','broadcast up','revocation down','revocation up')) {
                $marker = "EdgeLink $run $step"
                $deadline = [DateTime]::UtcNow.AddSeconds(40)
                do {
                    $lines = & $adb -s $device logcat -d -s 'AdminValidation:I'
                    if ($lines -match [regex]::Escape($marker)) { break }
                    if ([DateTime]::UtcNow -gt $deadline) { throw "Timed out waiting for $marker" }
                    Start-Sleep -Milliseconds 150
                } while ($true)
                if ($step.EndsWith('down')) { & $adb -s $device reverse --remove 'tcp:54321' }
                else { & $adb -s $device reverse 'tcp:54321' "tcp:$backend" }
                if ($LASTEXITCODE -ne 0) { throw "Could not change the isolated Edge link for $step" }
                Write-Output "ADB reverse $step ($run)"
            }
        }
    }
    $result = & $adb @arguments 2>&1
    if ($edgeLinkJob) {
        Wait-Job $edgeLinkJob -Timeout 5 | Out-Null
        Receive-Job $edgeLinkJob
    }
    $result | Tee-Object -FilePath ".gradle/admin-device-$Variant.log"
    if (($result -join "`n") -notmatch 'OK \(\d+ tests?\)' -or ($result -join "`n") -match 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed') {
        throw "Admin instrumentation failed: $Variant"
    }
    New-Item -ItemType Directory -Force -Path "specs/120-admin/validation/screenshots/$captureVariant" | Out-Null
    # adb emits successful transfer progress on stderr. Capture it as text while
    # still checking its exit code, including when this script is redirected.
    $ErrorActionPreference = 'Continue'
    $pullOutput = & $adb -s $Device pull "/sdcard/Android/data/$AppPackage/files/admin-validation/$captureVariant/." "specs/120-admin/validation/screenshots/$captureVariant" 2>&1
    $pullExit = $LASTEXITCODE
    $ErrorActionPreference = 'Stop'
    $pullOutput | ForEach-Object { $_.ToString() }
    if ($pullExit -ne 0) { throw 'Screenshot pull failed' }
} finally {
    if ($edgeLinkJob) { Stop-Job $edgeLinkJob; Remove-Job $edgeLinkJob }
    if ($Variant.StartsWith('tablet')) {
        if ($previousOverride) { & $adb -s $Device shell wm density $previousOverride }
        else { & $adb -s $Device shell wm density reset }
    }
    foreach ($port in $mappedPorts) {
        if ($previousReverse.ContainsKey($port)) { & $adb -s $Device reverse $port $previousReverse[$port] }
        else { & $adb -s $Device reverse --remove $port }
    }
}
