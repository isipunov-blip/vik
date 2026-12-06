$ErrorActionPreference = "Continue"
$adb = "C:\Users\Doberman\AppData\Local\Android\Sdk\platform-tools\adb.exe"
$root = "C:\Users\Doberman\AndroidStudioProjects\Airconcalc"
$out = "$root\shot"

function GetState {
  & $adb shell uiautomator dump /sdcard/s.xml 2>&1 | Out-Null
  & $adb pull /sdcard/s.xml "$root\s.xml" 2>&1 | Out-Null
  $x = Get-Content -Raw "$root\s.xml"
  $prog = [regex]::Match($x, 'text="([^"]*)"[^>]*?resource-id="ru\.vik\.calc:id/tvProgress"')
  if (-not $prog.Success) { $prog = [regex]::Match($x, 'resource-id="ru\.vik\.calc:id/tvProgress"[^>]*?text="([^"]*)"') }
  $foc = [regex]::Match($x, 'resource-id="([^"]*)"[^>]*?focused="true"')
  if (-not $foc.Success) { $foc = [regex]::Match($x, 'focused="true"[^>]*?resource-id="([^"]*)"') }
  return @{
    Progress = $(if ($prog.Success) { $prog.Groups[1].Value } else { "?" })
    Focus    = $(if ($foc.Success) { $foc.Groups[1].Value } else { "" })
  }
}

function Advance {
  for ($t = 1; $t -le 24; $t++) {
    & $adb shell input keyevent 61 2>&1 | Out-Null
    Start-Sleep -Milliseconds 250
    $st = GetState
    if ($st.Focus -match "btnNext") {
      & $adb shell input keyevent 66 2>&1 | Out-Null
      Start-Sleep -Seconds 2
      return $true
    }
  }
  return $false
}

Write-Output "=== попытка сохранить без имени ==="
& $adb shell input keyevent 66 2>&1 | Out-Null
Start-Sleep -Seconds 2
$st = GetState
Write-Output ("после сохранения: " + $st.Progress)

Write-Output "=== заполняем имя клиента ==="
& $adb shell input keyevent 61 2>&1 | Out-Null
Start-Sleep -Milliseconds 500
& $adb shell input text "Ivan%sPetrov" 2>&1 | Out-Null
Start-Sleep -Milliseconds 700
Write-Output "имя введено"

Write-Output "=== идём по разделам ==="
for ($i = 1; $i -le 9; $i++) {
  $ok = Advance
  $st = GetState
  Write-Output ("шаг " + $i + ": ok=" + $ok + " -> " + $st.Progress)
  if (-not $ok) { break }
}

Write-Output "=== сохраняем ==="
$ok = Advance
Start-Sleep -Seconds 3
$top = (& $adb shell "dumpsys activity activities | grep -m1 topResumedActivity") -join " "
Write-Output ("после сохранения top: " + $top)

& $adb shell screencap -p /sdcard/after_save.png 2>&1 | Out-Null
& $adb pull /sdcard/after_save.png "$out\after_save.png" 2>&1 | Out-Null
Write-Output "DONE"
