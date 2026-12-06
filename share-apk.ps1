param(
    [string]$Root = (Join-Path $PSScriptRoot "share"),
    [int]$Port = 8080
)

$ErrorActionPreference = 'Stop'

function Get-LanIp {
    $ips = [System.Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces() |
        Where-Object { $_.OperationalStatus -eq 'Up' -and $_.NetworkInterfaceType -ne 'Loopback' } |
        ForEach-Object { $_.GetIPProperties().UnicastAddresses } |
        Where-Object { $_.Address.AddressFamily -eq 'InterNetwork' } |
        ForEach-Object { $_.Address.ToString() }
    return ($ips | Select-Object -First 1)
}

function Send-Response {
    param($Stream, [string]$Status, [string]$ContentType, [byte[]]$Body, [string]$ExtraHeaders = "")
    $head = "HTTP/1.1 $Status`r`n" +
            "Content-Type: $ContentType`r`n" +
            "Content-Length: $($Body.Length)`r`n" +
            $ExtraHeaders +
            "Connection: close`r`n`r`n"
    $headBytes = [System.Text.Encoding]::ASCII.GetBytes($head)
    $Stream.Write($headBytes, 0, $headBytes.Length)
    if ($Body.Length -gt 0) { $Stream.Write($Body, 0, $Body.Length) }
    $Stream.Flush()
}

if (-not (Test-Path $Root)) { New-Item -ItemType Directory -Path $Root | Out-Null }

$ip = Get-LanIp
$listener = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Any, $Port)
$listener.Start()

Write-Host ""
Write-Host "  === Раздача APK запущена ==="
Write-Host ("  Папка:  " + $Root)
Write-Host ""
Write-Host "  Откройте на телефоне друга (в той же Wi-Fi):"
Write-Host ("      http://" + $ip + ":" + $Port + "/")
Write-Host ""
Write-Host "  Остановить: Ctrl+C или закрыть это окно"
Write-Host ""

$pageTemplate = @"
<!doctype html>
<html lang="ru"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Вик — скачать</title></head>
<body style="font-family:sans-serif;padding:24px;line-height:1.5">
<h2>Приложение «Вик»</h2>
<p>Нажмите на файл, чтобы скачать. Затем откройте его на телефоне для установки.</p>
<ul style="font-size:18px">
{0}
</ul>
<p style="color:#666;font-size:14px">
При установке разрешите «Установка из неизвестных источников».
Если ранее стояла другая версия — сначала удалите её.
</p>
</body></html>
"@

while ($true) {
    $client = $listener.AcceptTcpClient()
    try {
        $stream = $client.GetStream()
        $stream.ReadTimeout = 8000

        $buffer = New-Object 'byte[]' 4096
        $read = $stream.Read($buffer, 0, $buffer.Length)
        if ($read -le 0) { $client.Close(); continue }

        $request = [System.Text.Encoding]::ASCII.GetString($buffer, 0, $read)
        $firstLine = ($request -split "`r`n")[0]
        $parts = $firstLine -split ' '
        $path = "/"
        if ($parts.Length -ge 2) { $path = $parts[1] }
        $path = $path.Split('?')[0]
        $path = [System.Uri]::UnescapeDataString($path)

        if ($path -eq "/" -or $path -eq "") {
            $items = @()
            Get-ChildItem -Path $Root -File | Sort-Object Name | ForEach-Object {
                $link = "/" + [System.Uri]::EscapeDataString($_.Name)
                $mb = [math]::Round($_.Length / 1MB, 1)
                $items += ('<li><a href="' + $link + '">' + $_.Name + '</a> — ' + $mb + ' МБ</li>')
            }
            if ($items.Count -eq 0) { $items = @('<li>Пока нет файлов</li>') }

            $html = $pageTemplate.Replace("{0}", ($items -join "`n"))
            $bytes = [System.Text.Encoding]::UTF8.GetBytes($html)
            Send-Response -Stream $stream -Status "200 OK" -ContentType "text/html; charset=utf-8" -Body $bytes
            Write-Host "  открыта страница списка"
        }
        else {
            $name = $path.TrimStart('/')
            $file = Join-Path $Root $name
            $ok = (Test-Path -LiteralPath $file) -and (-not (Get-Item -LiteralPath $file).PSIsContainer)

            if ($ok) {
                $bytes = [System.IO.File]::ReadAllBytes($file)
                $ctype = "application/octet-stream"
                if ($name.ToLower().EndsWith(".apk")) { $ctype = "application/vnd.android.package-archive" }
                $disp = 'Content-Disposition: attachment; filename="' + $name + '"' + "`r`n"
                Send-Response -Stream $stream -Status "200 OK" -ContentType $ctype -Body $bytes -ExtraHeaders $disp
                Write-Host ("  отдан файл: " + $name + " (" + [math]::Round($bytes.Length/1MB,1) + " МБ)")
            }
            else {
                $bytes = [System.Text.Encoding]::UTF8.GetBytes("Файл не найден")
                Send-Response -Stream $stream -Status "404 Not Found" -ContentType "text/plain; charset=utf-8" -Body $bytes
            }
        }
    }
    catch {
        # сбой одного соединения не должен ронять сервер
    }
    finally {
        if ($client) { $client.Close() }
    }
}
