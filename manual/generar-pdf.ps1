# Regenera MANUAL-DE-DESARROLLO.pdf a partir del HTML (usa Edge headless).
# Ejecutar:  powershell -ExecutionPolicy Bypass -File manual\generar-pdf.ps1
$edge = @(
  "${env:ProgramFiles(x86)}\Microsoft\Edge\Application\msedge.exe",
  "$env:ProgramFiles\Microsoft\Edge\Application\msedge.exe"
) | Where-Object { Test-Path $_ } | Select-Object -First 1

if (-not $edge) { Write-Error "Microsoft Edge no encontrado"; exit 1 }

$raiz   = Split-Path -Parent $MyInvocation.MyCommand.Path
$html   = Join-Path $raiz "MANUAL-DE-DESARROLLO.html"
$pdf    = Join-Path $raiz "MANUAL-DE-DESARROLLO.pdf"
if (Test-Path $pdf) { Remove-Item $pdf -Force }

Start-Process -FilePath $edge -Wait -ArgumentList @(
  '--headless=new','--disable-gpu','--no-pdf-header-footer','--virtual-time-budget=4000',
  "--print-to-pdf=$pdf", "file:///$($html.Replace('\','/'))"
)

if (Test-Path $pdf) {
  Write-Host ("PDF OK: " + $pdf + " (" + [Math]::Round((Get-Item $pdf).Length/1KB) + " KB)")
} else {
  Write-Error "No se genero el PDF"; exit 1
}
