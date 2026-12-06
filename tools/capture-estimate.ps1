$ErrorActionPreference = "Continue"
$adb = "C:\Users\Doberman\AppData\Local\Android\Sdk\platform-tools\adb.exe"
$root = "C:\Users\Doberman\AndroidStudioProjects\Airconcalc"
$out = "$root\shot"

function Top { (& $adb shell "dumpsys activity activities | grep -m1 topResumedActivity") -join " " }
function State {
    & $adb shell uiautomator dump /sdcard/s.xml 2>&1 | Out-Null
    & $adb pull /sdcard/s.xml "$root\s.xml" 2>&1 | Out-Null
    $x = Get-Content -Raw "$root\s.xml"
    $p = [regex]::Match($x, 'text="([^"]*)"[^>]*?resource-id="ru\.vik\.calc:id/tvProgress"')
    if (-not $p.Success) { $p = [regex]::Match($x, 'resource-id="ru\.vik\.calc:id/tvProgress"[^>]*?text="([^"]*)"') }
    $f = [regex]::Match($x, 'resource-id="([^"]*)"[^>]*?focused="true"')
    if (-not $f.Success) { $f = [regex]::Match($x, 'focused="true"[^>]*?resource-id="([^"]*)"') }
    return @{
        Progress = $(if ($p.Success) { $p.Groups[1].Value } else { "?" })
        Focus    = $(if ($f.Success) { $f.Groups[1].Value } else { "" })
    }
}

# открыть чек-лист
$opened = $false
for ($n = 1; $n -le 6; $n++) {
    & $adb shell am force-stop ru.vik.calc 2>&1 | Out-Null
    Start-Sleep -Milliseconds 800
    & $adb shell am start -n ru.vik.calc/.MainActivity 2>&1 | Out-Null
    Start-Sleep -Seconds 3
    for ($k = 0; $k -lt $n; $k++) {
        & $adb shell input keyevent 61 2>&1 | Out-Null
        Start-Sleep -Milliseconds 300
    }
    & $adb shell input keyevent 66 2>&1 | Out-Null
    Start-Sleep -Seconds 2
    if ((Top) -match "ChecklistActivity") { $opened = $true; Write-Output ("чек-лист: tabs=" + $n); break }
}
if (-not $opened) { Write-Output "не открылся чек-лист"; exit 1 }

for ($attempt = 1; $attempt -le 30; $attempt++) {
    $st = State
    Write-Output ("попытка " + $attempt + ": " + $st.Progress + " (focus " + $st.Focus + ")")
    if ($st.Progress -match "Шаг 10") { Write-Output "на смете"; break }

    $pressed = $false
    for ($t = 1; $t -le 40; $t++) {
        & $adb shell input keyevent 61 2>&1 | Out-Null
        Start-Sleep -Milliseconds 150
        $s2 = State
        if ($s2.Focus -match "btnNext") {
            & $adb shell input keyevent 66 2>&1 | Out-Null
            Start-Sleep -Seconds 2
            $pressed = $true
            break
        }
    }
    if (-not $pressed) { Write-Output "btnNext не найден"; break }
}

# закрыть клавиатуру, если открыта
$ime = (& $adb shell dumpsys input_method 2>&1 | Select-String "mInputShown" | Select-Object -First 1) -join ""
if ($ime -match "true") {
    & $adb shell input keyevent 4 2>&1 | Out-Null
    Start-Sleep -Seconds 1
}
Start-Sleep -Milliseconds 700
& $adb shell screencap -p /sdcard/estimate.png 2>&1 | Out-Null
& $adb pull /sdcard/estimate.png "$out\estimate.png" 2>&1 | Out-Null
Write-Output ("итог: " + (State).Progress)
& $adb shell am force-stop ru.vik.calc 2>&1 | Out-Null
Write-Output "DONE"
