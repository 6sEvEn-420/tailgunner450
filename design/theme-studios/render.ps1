param(
    [Parameter(Mandatory = $true)][string]$Id,
    [int]$W = 1052,
    [int]$H = 600,
    [int]$WaitMs = 2500
)
# Renders design/theme-studios/<Id>.html to design/theme-studios/raw/<Id>.png with headless Chrome.
$dir = $PSScriptRoot
$raw = Join-Path $dir 'raw'
New-Item -ItemType Directory -Force -Path $raw | Out-Null
$chrome = 'C:\Program Files\Google\Chrome\Application\chrome.exe'
$out = Join-Path $raw "$Id.png"
$ud = Join-Path ([System.IO.Path]::GetTempPath()) "gd-chrome-$Id-$W"
Remove-Item $ud -Recurse -Force -ErrorAction SilentlyContinue
Remove-Item $out -Force -ErrorAction SilentlyContinue
$url = 'file:///' + ((Join-Path $dir "$Id.html") -replace '\\', '/') + "?w=$W&h=$H"
$args = @(
    '--headless=new', '--disable-gpu-sandbox', '--enable-webgl', '--ignore-gpu-blocklist',
    '--hide-scrollbars', '--force-device-scale-factor=1', "--window-size=$W,$H",
    "--virtual-time-budget=$WaitMs", "--screenshot=`"$out`"", "--user-data-dir=`"$ud`"", "`"$url`""
)
$sw = [System.Diagnostics.Stopwatch]::StartNew()
$p = Start-Process -FilePath $chrome -ArgumentList $args -PassThru -WindowStyle Hidden
if (-not $p.WaitForExit(180000)) {
    $p.Kill()
    throw "render $Id timed out after $($sw.ElapsedMilliseconds) ms"
}
Remove-Item $ud -Recurse -Force -ErrorAction SilentlyContinue
if (-not (Test-Path $out)) { throw "render $Id produced no screenshot (exit $($p.ExitCode))" }
Add-Type -AssemblyName System.Drawing
$img = [System.Drawing.Image]::FromFile($out)
try {
    if ($img.Width -ne $W -or $img.Height -ne $H) {
        throw "render $Id produced $($img.Width)x$($img.Height), expected ${W}x${H}"
    }
    $bytes = (Get-Item $out).Length
    "rendered $Id ${W}x${H} in $($sw.ElapsedMilliseconds) ms, $bytes bytes -> $out"
} finally {
    $img.Dispose()
}
