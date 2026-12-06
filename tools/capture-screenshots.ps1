$ErrorActionPreference = "Continue"
$adb = "C:\Users\Doberman\AppData\Local\Android\Sdk\platform-tools\adb.exe"
$root = "C:\Users\Doberman\AndroidStudioProjects\Airconcalc"
$out = "$root\shot"
New-Item -ItemType Directory -Force -Path $out | Out-Null

function Top { (& $adb shell "dumpsys activity activities | grep -m1 topResumedActivity") -join " " }
function Snap($name) {
  & $adb shell screencap -p /sdcard/$name.png 2>&1 | Out-Null
  & $adb pull /sdcard/$name.png "$out\$name.png" 2>&1 | Out-Null
}
function Fresh {
  & $adb shell am force-stop ru.vik.calc 2>&1 | Out-Null
  Start-Sleep -Milliseconds 800
  & $adb shell am start -n ru.vik.calc/.MainActivity 2>&1 | Out-Null
  Start-Sleep -Seconds 3
}
function FocusedText {
  & $adb shell uiautomator dump /sdcard/f.xml 2>&1 | Out-Null
  & $adb pull /sdcard/f.xml "$root\f.xml" 2>&1 | Out-Null
  $x = Get-Content -Raw "$root\f.xml"
  $m = [regex]::Match($x, 'text="([^"]*)"[^>]*?focused="true"')
  if (-not $m.Success) { $m = [regex]::Match($x, 'focused="true"[^>]*?text="([^"]*)"') }
  if ($m.Success) { return $m.Groups[1].Value }
  return ""
}

Write-Output "=== главный экран ==="
Fresh
Snap "main"

Write-Output "=== разделы ==="
$targets = @(
    @{ act = "ChecklistActivity"; name = "checklist" },
    @{ act = "PriceListActivity"; name = "prices" },
    @{ act = "HistoryActivity"; name = "history" },
    @{ act = "TipsActivity"; name = "tips" }
)

foreach ($t in $targets) {
    $done = $false
    for ($n = 1; $n -le 8; $n++) {
        Fresh
        for ($k = 0; $k -lt $n; $k++) {
            & $adb shell input keyevent 61 2>&1 | Out-Null
            Start-Sleep -Milliseconds 300
        }
        & $adb shell input keyevent 66 2>&1 | Out-Null
        Start-Sleep -Seconds 2
        if ((Top) -match [regex]::Escape($t.act)) {
            Start-Sleep -Milliseconds 700
            Snap $t.name
            Write-Output ("{0}: tabs={1}" -f $t.name, $n)
            $done = $true
            break
        }
    }
    if (-not $done) { Write-Output ($t.name + ": НЕ найден") }
}

Write-Output "=== смета ==="
$opened = $false
for ($n = 1; $n -le 6; $n++) {
    Fresh
    for ($k = 0; $k -lt $n; $k++) {
        & $adb shell input keyevent 61 2>&1 | Out-Null
        Start-Sleep -Milliseconds 300
    }
    & $adb shell input keyevent 66 2>&1 | Out-Null
    Start-Sleep -Seconds 2
    if ((Top) -match "ChecklistActivity") { $opened = $true; Write-Output ("чек-лист открыт: tabs=" + $n); break }
}
if ($opened) {
    for ($step = 1; $step -le 9; $step++) {
        $advanced = $false
        for ($t = 1; $t -le 26; $t++) {
            & $adb shell input keyevent 61 2>&1 | Out-Null
            Start-Sleep -Milliseconds 200
            if ((FocusedText) -eq "Далее") {
                & $adb shell input keyevent 66 2>&1 | Out-Null
                Start-Sleep -Seconds 2
                $advanced = $true
                break
            }
        }
        Write-Output ("переход " + $step + ": " + $(if ($advanced) { "ок" } else { "застрял" }))
        if (-not $advanced) { break }
    }
    $ime = (& $adb shell dumpsys input_method 2>&1 | Select-String "mInputShown" | Select-Object -First 1) -join ""
    if ($ime -match "true") {
        & $adb shell input keyevent 4 2>&1 | Out-Null
        Start-Sleep -Seconds 1
    }
    Start-Sleep -Milliseconds 700
    Snap "estimate"
    Write-Output ("смета снята: " + (Top))
}
& $adb shell am force-stop ru.vik.calc 2>&1 | Out-Null
Write-Output "DONE"
