#requires -Version 5.1
<#
.SYNOPSIS
Build TailGunner and install it on a connected Android phone with adb.

.DESCRIPTION
One command for users who have already set up JDK 17+ and Android SDK platform-tools.
It finds adb from ANDROID_HOME, ANDROID_SDK_ROOT, local.properties or the default SDK path,
reuses a working JDK 21 from the shell or ~/.jdks, builds the debug APK (or the release APK with
-Release, which is unminified and debug-signed for personal sideloading only), then runs
`adb install -r`.

.PARAMETER Release
Build and install app-release.apk instead of app-debug.apk.

.PARAMETER SkipBuild
Install the APK that already exists in app/build/outputs/apk without rebuilding.

.PARAMETER CheckOnly
Only report which adb, JDK and device were found. Nothing is built or installed.

.PARAMETER Serial
Target a specific adb device serial when more than one phone is connected.

.EXAMPLE
.\scripts\install.ps1

.EXAMPLE
.\scripts\install.ps1 -CheckOnly
#>
[CmdletBinding()]
param(
    [switch]$Release,
    [switch]$SkipBuild,
    [switch]$CheckOnly,
    [string]$Serial
)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$gradlew = Join-Path $root 'gradlew.bat'
$appId = 'com.tailgunner450.app'
$variant = if ($Release) { 'release' } else { 'debug' }
$apk = Join-Path $root "app\build\outputs\apk\$variant\app-$variant.apk"

function Fail([string]$Message) {
    Write-Host "TailGunner installer: $Message" -ForegroundColor Red
    exit 1
}

function Find-Adb {
    $sdks = @()
    if ($env:ANDROID_HOME) { $sdks += $env:ANDROID_HOME }
    if ($env:ANDROID_SDK_ROOT) { $sdks += $env:ANDROID_SDK_ROOT }
    $localProps = Join-Path $root 'local.properties'
    if (Test-Path $localProps) {
        foreach ($line in Get-Content $localProps) {
            if ($line -match '^\s*sdk\.dir\s*=\s*(.+?)\s*$') {
                $sdks += ($Matches[1] -replace '\\(.)', '$1')
            }
        }
    }
    if ($env:LOCALAPPDATA) { $sdks += (Join-Path $env:LOCALAPPDATA 'Android\Sdk') }
    if ($env:HOME) { $sdks += (Join-Path $env:HOME 'Android/Sdk') }
    foreach ($sdk in $sdks) {
        if ([string]::IsNullOrWhiteSpace($sdk)) { continue }
        foreach ($name in @('adb.exe', 'adb')) {
            $candidate = Join-Path (Join-Path $sdk 'platform-tools') $name
            if (Test-Path -LiteralPath $candidate) { return $candidate }
        }
    }
    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    return $null
}

function Find-JavaHome {
    if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
        return $env:JAVA_HOME
    }
    if ($HOME) {
        $jdkDir = Join-Path $HOME '.jdks'
        if (Test-Path -LiteralPath $jdkDir) {
            $jbr = Get-ChildItem -LiteralPath $jdkDir -Directory -Filter 'jbr-*' -ErrorAction SilentlyContinue |
                Sort-Object Name -Descending | Select-Object -First 1
            if ($jbr -and (Test-Path -LiteralPath (Join-Path $jbr.FullName 'bin\java.exe'))) {
                return $jbr.FullName
            }
        }
    }
    $java = Get-Command java -ErrorAction SilentlyContinue
    if ($java) { return (Split-Path (Split-Path $java.Source -Parent) -Parent) }
    return $null
}

function Get-AdbArgs([string[]]$Rest) {
    if ($Serial) { return @('-s', $Serial) + $Rest }
    return $Rest
}

$adb = Find-Adb
$javaHome = Find-JavaHome
Write-Host "TailGunner installer ($variant)"
Write-Host "  repository : $root"
Write-Host "  adb        : $(if ($adb) { $adb } else { 'NOT FOUND' })"
Write-Host "  JAVA_HOME  : $(if ($javaHome) { $javaHome } else { 'NOT FOUND' })"

if ($CheckOnly) {
    if (-not $adb) { Fail 'adb not found. Install Android SDK Platform-Tools and set ANDROID_HOME.' }
    $devices = @(& $adb devices | Where-Object { $_ -match '^(\S+)\s+device$' })
    if ($devices.Count -eq 0) {
        Write-Host '  devices    : none authorised yet (connect a phone with USB debugging on)'
    } else {
        Write-Host "  devices    : $($devices -replace '\s+device$', '' -join ', ')"
    }
    Write-Host 'Check only: nothing was built or installed.'
    exit 0
}

if (-not $adb) {
    Fail 'adb not found. Install Android SDK Platform-Tools, or set ANDROID_HOME / ANDROID_SDK_ROOT (see docs/SETUP.md).'
}
if (-not $SkipBuild) {
    if (-not $javaHome) {
        Fail 'No working JDK found. Install JDK 17+ (JDK 21 tested) and set JAVA_HOME, then run this again.'
    }
    if ($env:JAVA_HOME -ne $javaHome) {
        Write-Host "  using JDK   : $javaHome"
        $env:JAVA_HOME = $javaHome
    }
    if (-not (Test-Path -LiteralPath $gradlew)) { Fail "Gradle wrapper missing at $gradlew" }
    $task = if ($Release) { ':app:assembleRelease' } else { ':app:assembleDebug' }
    Write-Host "Building $task (first run downloads Gradle and dependencies)..."
    Push-Location $root
    try {
        & $gradlew $task --console=plain
        if ($LASTEXITCODE -ne 0) { Fail "Gradle build failed (exit $LASTEXITCODE)." }
    } finally {
        Pop-Location
    }
}

if (-not (Test-Path -LiteralPath $apk)) {
    Fail "APK not found at $apk. Run without -SkipBuild first."
}

$deviceLines = @(& $adb devices | Where-Object { $_ -match '^(\S+)\s+device$' })
if (-not $Serial -and $deviceLines.Count -gt 1) {
    $serials = ($deviceLines | ForEach-Object { ($_ -split '\s+')[0] }) -join ', '
    Fail "More than one phone is connected ($serials). Re-run with -Serial <serial>."
}
if ($deviceLines.Count -eq 0) {
    Fail 'No authorised Android phone found. Unlock it, enable USB debugging, accept the RSA prompt and retry.'
}

Write-Host "Installing $apk ..."
& $adb @(Get-AdbArgs @('install', '-r', $apk))
if ($LASTEXITCODE -ne 0) { Fail "adb install failed (exit $LASTEXITCODE)." }

if ($Release) {
    Write-Host 'Installed the release build. It is unminified and debug-signed for personal sideloading only.'
}
Write-Host "Done. Open TailGunner on the phone, then follow docs/SETUP.md for Shizuku and first-run steps."
Write-Host "  package: $appId"
