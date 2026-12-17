# Optional Windows renderer for store and legacy raster icons. No build-time dependency.
Add-Type -AssemblyName System.Drawing
$root = Split-Path $PSScriptRoot -Parent
[xml]$svg = Get-Content -Raw (Join-Path $root 'design-assets/icon/show-how-stack-foreground-v2.svg')
$culture = [Globalization.CultureInfo]::InvariantCulture
function Num($v) { [float]::Parse($v, $culture) }
function Render-Icon([int]$size, [string]$destination) {
    $bitmap = [Drawing.Bitmap]::new($size, $size)
    $graphics = [Drawing.Graphics]::FromImage($bitmap)
    $graphics.SmoothingMode = [Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $graphics.Clear([Drawing.ColorTranslator]::FromHtml('#E75B50'))
    $graphics.ScaleTransform($size / 108.0, $size / 108.0)
    foreach ($node in $svg.SelectNodes("//*[local-name()='path']")) {
        $path = [Drawing.Drawing2D.GraphicsPath]::new()
        $tokens = [regex]::Matches($node.d, '[MLZ]|-?\d+(?:\.\d+)?')
        $i = 0
        $lastX = 0.0; $lastY = 0.0
        while ($i -lt $tokens.Count) {
            $command = $tokens[$i++].Value
            if ($command -eq 'Z') { $path.CloseFigure(); continue }
            $x = Num $tokens[$i++].Value; $y = Num $tokens[$i++].Value
            if ($command -eq 'M') { $path.StartFigure() }
            else { $path.AddLine([float]$lastX, [float]$lastY, $x, $y) }
            $lastX = $x; $lastY = $y
        }
        if ($node.fill -like 'url*') {
            $id = $node.fill.Replace('url(#','').Replace(')','')
            $g = $svg.SelectSingleNode("//*[@id='$id']")
            $stops = @($g.SelectNodes("*[local-name()='stop']"))
            $brush = [Drawing.Drawing2D.LinearGradientBrush]::new(
                [Drawing.PointF]::new((Num $g.x1), (Num $g.y1)),
                [Drawing.PointF]::new((Num $g.x2), (Num $g.y2)),
                [Drawing.Color]::White, [Drawing.Color]::White)
            # Extend the gradient beyond its endpoints instead of the default tiled brush.
            $blend = [Drawing.Drawing2D.ColorBlend]::new($stops.Count + 2)
            $colors = @([Drawing.ColorTranslator]::FromHtml($stops[0].'stop-color'))
            $positions = @(0.0)
            foreach ($stop in $stops) {
                $colors += [Drawing.ColorTranslator]::FromHtml($stop.'stop-color')
                $positions += (0.25 + (Num $stop.offset) * 0.5)
            }
            $colors += $colors[-1]; $positions += 1.0
            $blend.Colors = [Drawing.Color[]]$colors
            $blend.Positions = [single[]]$positions
            $brush.Dispose()
            $dx = (Num $g.x2) - (Num $g.x1); $dy = (Num $g.y2) - (Num $g.y1)
            $brush = [Drawing.Drawing2D.LinearGradientBrush]::new(
                [Drawing.PointF]::new((Num $g.x1)-$dx/2, (Num $g.y1)-$dy/2),
                [Drawing.PointF]::new((Num $g.x2)+$dx/2, (Num $g.y2)+$dy/2),
                [Drawing.Color]::White, [Drawing.Color]::White)
            $brush.InterpolationColors = $blend
            $graphics.FillPath($brush, $path); $brush.Dispose()
        } elseif ($node.fill -ne 'none') {
            $brush = [Drawing.SolidBrush]::new([Drawing.ColorTranslator]::FromHtml($node.fill))
            $graphics.FillPath($brush, $path); $brush.Dispose()
        }
        if ($node.stroke) {
            $pen = [Drawing.Pen]::new([Drawing.ColorTranslator]::FromHtml($node.stroke), (Num $node.'stroke-width'))
            $pen.StartCap = $pen.EndCap = [Drawing.Drawing2D.LineCap]::Round
            $pen.LineJoin = [Drawing.Drawing2D.LineJoin]::Round
            $graphics.DrawPath($pen, $path); $pen.Dispose()
        }
        $path.Dispose()
    }
    $bitmap.Save($destination, [Drawing.Imaging.ImageFormat]::Png)
    $graphics.Dispose(); $bitmap.Dispose()
}
Render-Icon 512 (Join-Path $root 'store-assets/ic_launcher-playstore.png')
foreach ($entry in @{mdpi=48; hdpi=72; xhdpi=96; xxhdpi=144; xxxhdpi=192}.GetEnumerator()) {
    $dir = Join-Path $root "app/src/main/res/mipmap-$($entry.Key)"
    Render-Icon $entry.Value (Join-Path $dir 'ic_launcher.png')
    $old = Join-Path $dir 'ic_launcher.webp'
    if (Test-Path -LiteralPath $old) { Remove-Item -LiteralPath $old }
}
