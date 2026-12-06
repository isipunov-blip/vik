# Обрезает системные панели (строка состояния и панель навигации)
# и складывает готовые скриншоты для RuStore в publication/screenshots.
# Запуск: pwsh -File tools\crop-screenshots.ps1

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$root = Split-Path -Parent $PSScriptRoot
$src = Join-Path $root "shot"
$dst = Join-Path $root "publication\screenshots"
New-Item -ItemType Directory -Force -Path $dst | Out-Null

# Границы контента на устройстве 1080x2400 (из uiautomator dump):
#   строка состояния заканчивается на 111 px,
#   панель навигации начинается с 2270 px.
$cropTop = 111
$cropBottom = 2270

$plan = @(
    @{ file = "main.png";      name = "01-main.png" },
    @{ file = "checklist.png"; name = "02-checklist.png" },
    @{ file = "estimate.png";  name = "03-estimate.png" },
    @{ file = "prices.png";    name = "04-prices.png" },
    @{ file = "history.png";   name = "05-history.png" },
    @{ file = "tips.png";      name = "06-tips.png" }
)

foreach ($item in $plan) {
    $path = Join-Path $src $item.file
    if (-not (Test-Path $path)) {
        Write-Output ("skip (нет файла): " + $item.file)
        continue
    }

    $img = [System.Drawing.Image]::FromFile($path)
    $srcWidth = $img.Width
    $cropHeight = [Math]::Min($cropBottom - $cropTop, $img.Height - $cropTop)

    $bmp = New-Object System.Drawing.Bitmap $srcWidth, $cropHeight
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    # исходная область: x=0, y=cropTop, вся ширина, высота cropHeight
    $srcRect = New-Object System.Drawing.Rectangle 0, $cropTop, $srcWidth, $cropHeight
    $dstRect = New-Object System.Drawing.Rectangle 0, 0, $srcWidth, $cropHeight
    $g.DrawImage($img, $dstRect, $srcRect, [System.Drawing.GraphicsUnit]::Pixel)
    $g.Dispose()

    $target = Join-Path $dst $item.name
    $bmp.Save($target, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    $img.Dispose()

    $size = (Get-Item $target).Length / 1KB
    Write-Output ("{0}  {1}x{2}  {3:N0} КБ" -f $item.name, $srcWidth, $cropHeight, $size)
}
