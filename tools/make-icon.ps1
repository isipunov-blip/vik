# Генератор иконки приложения «Вик»: синий градиент + белая снежинка.
# Запуск:  pwsh -File tools\make-icon.ps1
# Создаёт:
#   app/src/main/res/mipmap-*dpi/ic_launcher.png          (48..192 px, квадрат)
#   app/src/main/res/mipmap-*dpi/ic_launcher_round.png    (48..192 px, круг)
#   app/src/main/res/mipmap-*dpi/ic_launcher_foreground.png (108..432 px, прозрачный фон)
#   publication/icon-512.png                              (512 px для витрины RuStore)

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$root = Split-Path -Parent $PSScriptRoot
$res = Join-Path $root "app\src\main\res"
$pub = Join-Path $root "publication"
New-Item -ItemType Directory -Force -Path $pub | Out-Null

# Палитра градиента
$colorTop = [System.Drawing.Color]::FromArgb(255, 46, 134, 222)   # #2E86DE
$colorBottom = [System.Drawing.Color]::FromArgb(255, 10, 61, 122) # #0A3D7A
$white = [System.Drawing.Color]::White

function Get-SnowflakeSegments([double]$cx, [double]$cy, [double]$arm) {
    $segs = New-Object System.Collections.ArrayList
    $arms = 6
    for ($i = 0; $i -lt $arms; $i++) {
        $a = 2 * [Math]::PI * $i / $arms - [Math]::PI / 2
        $x2 = $cx + $arm * [Math]::Cos($a)
        $y2 = $cy + $arm * [Math]::Sin($a)
        [void]$segs.Add(@($cx, $cy, $x2, $y2))
        # две веточки на каждом луче, ближе к концу
        foreach ($sgn in @(-1, 1)) {
            $b = $a + $sgn * 0.62
            $bx = $cx + $arm * 0.55 * [Math]::Cos($a)
            $by = $cy + $arm * 0.55 * [Math]::Sin($a)
            $ex = $bx + $arm * 0.34 * [Math]::Cos($b)
            $ey = $by + $arm * 0.34 * [Math]::Sin($b)
            [void]$segs.Add(@($bx, $by, $ex, $ey))
        }
    }
    return $segs
}

function Draw-Background($g, [int]$size, [bool]$round) {
    $rect = New-Object System.Drawing.Rectangle 0, 0, $size, $size
    $brush = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        $rect, $colorTop, $colorBottom, [System.Drawing.Drawing2D.LinearGradientMode]::ForwardDiagonal)
    if ($round) {
        $path = New-Object System.Drawing.Drawing2D.GraphicsPath
        $path.AddEllipse(0, 0, $size, $size)
        $g.FillPath($brush, $path)
        $path.Dispose()
    } else {
        $g.FillRectangle($brush, $rect)
    }
    $brush.Dispose()
}

function Draw-Snowflake($g, [int]$size, [double]$armRatio) {
    $arm = $size * $armRatio
    $cx = $size / 2.0
    $cy = $size / 2.0
    $width = [Math]::Max(1.0, $size * 0.052)
    $pen = New-Object System.Drawing.Pen $white, ([float]$width)
    $pen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $pen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round
    $pen.LineJoin = [System.Drawing.Drawing2D.LineJoin]::Round
    foreach ($s in (Get-SnowflakeSegments $cx $cy $arm)) {
        $g.DrawLine($pen, [float]$s[0], [float]$s[1], [float]$s[2], [float]$s[3])
    }
    $pen.Dispose()
}

function New-IconBitmap([int]$size, [string]$kind) {
    $bmp = New-Object System.Drawing.Bitmap $size, $size,
        ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.Clear([System.Drawing.Color]::Transparent)

    switch ($kind) {
        "square" {
            Draw-Background $g $size $false
            Draw-Snowflake $g $size 0.30
        }
        "round" {
            Draw-Background $g $size $true
            Draw-Snowflake $g $size 0.26
        }
        "foreground" {
            # прозрачный фон: снежинка в безопасной зоне адаптивной иконки
            Draw-Snowflake $g $size 0.27
        }
    }

    $g.Dispose()
    return $bmp
}

# density -> (legacy px, adaptive foreground px)
$densities = @{
    "mdpi"    = @(48, 108)
    "hdpi"    = @(72, 162)
    "xhdpi"   = @(96, 216)
    "xxhdpi"  = @(144, 324)
    "xxxhdpi" = @(192, 432)
}

foreach ($d in $densities.Keys) {
    $dir = Join-Path $res "mipmap-$d"
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
    $legacy = $densities[$d][0]
    $fg = $densities[$d][1]

    foreach ($kind in @("square", "round")) {
        $name = if ($kind -eq "square") { "ic_launcher" } else { "ic_launcher_round" }
        $bmp = New-IconBitmap $legacy $kind
        $bmp.Save((Join-Path $dir "$name.png"), [System.Drawing.Imaging.ImageFormat]::Png)
        $bmp.Dispose()
    }

    $bmp = New-IconBitmap $fg "foreground"
    $bmp.Save((Join-Path $dir "ic_launcher_foreground.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()

    Write-Output "mipmap-$d : ${legacy}px / foreground ${fg}px"
}

# Иконка для витрины RuStore: 512x512, без прозрачности по краям
$store = New-IconBitmap 512 "square"
$store.Save((Join-Path $pub "icon-512.png"), [System.Drawing.Imaging.ImageFormat]::Png)
$store.Dispose()
Write-Output "publication\icon-512.png : 512px"

# Удаляем старые webp-иконки, чтобы не осталось дублей
Get-ChildItem -Path $res -Recurse -Filter "ic_launcher*.webp" -File | ForEach-Object {
    Remove-Item -LiteralPath $_.FullName -Force
    Write-Output "removed: $($_.Name)"
}
