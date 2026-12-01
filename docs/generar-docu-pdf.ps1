# Regenera docu_tecnica.pdf a partir de docu_tecnica.md
# Pipeline: marked (markdown -> HTML) + post-proceso de bloques mermaid +
#           mermaid.js (CDN) + Edge headless (HTML -> PDF, con JS ejecutado)
# Ejecutar:  powershell -ExecutionPolicy Bypass -File docs\generar-docu-pdf.ps1
$ErrorActionPreference = "Stop"
$raiz = Split-Path -Parent $MyInvocation.MyCommand.Path
$md   = Join-Path $raiz "docu_tecnica.md"
$html = Join-Path $raiz "docu_tecnica.html"
$pdf  = Join-Path $raiz "docu_tecnica.pdf"

$edge = @(
  "${env:ProgramFiles(x86)}\Microsoft\Edge\Application\msedge.exe",
  "$env:ProgramFiles\Microsoft\Edge\Application\msedge.exe"
) | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $edge) { Write-Error "Microsoft Edge no encontrado"; exit 1 }

Write-Host "1) Markdown -> HTML (marked)..."
npx -y marked --gfm -i "$md" -o "$html.body.tmp" 2>$null | Out-Null
$body = Get-Content "$html.body.tmp" -Raw -Encoding UTF8
Remove-Item "$html.body.tmp" -Force

# marked deja los blo ```mermaid como <pre><code class="language-mermaid">...
# mermaid.js necesita <pre class="mermaid">...</pre> con el texto SIN escapar
$before = ([regex]::Matches($body, 'class="language-mermaid"')).Count
$body = [regex]::Replace($body, '<pre><code class="language-mermaid">([\s\S]*?)</code></pre>', {
    param($m)
    $codigo = $m.Groups[1].Value
    $codigo = $codigo -replace '&lt;','<' -replace '&gt;','>' -replace '&quot;','"' -replace '&#39;',"'" -replace '&amp;','&'
    "<pre class=`"mermaid`">$codigo</pre>"
})
$after = ([regex]::Matches($body, '<pre class="mermaid">')).Count
Write-Host ("   bloques mermaid convertidos: $before -> $after")

Write-Host "2) Envoltorio HTML con estilos + mermaid..."
$css = @"
@page { size: A4; margin: 18mm 16mm; }
* { box-sizing: border-box; }
body { font-family: 'Segoe UI', system-ui, sans-serif; color: #1f2937; font-size: 10.4pt;
       line-height: 1.55; max-width: 100%; margin: 0; }
h1 { font-size: 19pt; color: #14532d; border-bottom: 3px solid #16a34a; padding-bottom: .35rem; }
h2 { font-size: 14.5pt; color: #166534; margin-top: 1.6rem; border-bottom: 1px solid #d1d5db; padding-bottom: .2rem; }
h3 { font-size: 12pt; color: #374151; }
code { background: #f3f4f6; border-radius: 4px; padding: .08rem .32rem; font-family: Consolas, monospace; font-size: 92%; }
pre { background: #0f172a; color: #e2e8f0; border-radius: 8px; padding: .7rem .9rem; overflow: hidden; }
pre code { background: transparent; color: inherit; padding: 0; font-size: 8.2pt; line-height: 1.35; white-space: pre; }
pre.mermaid { background: #ffffff; color: #1f2937; border: 1px solid #e5e7eb; text-align: center;
              padding: .8rem; overflow: visible; }
pre.mermaid svg { max-width: 100%; height: auto; }
table { border-collapse: collapse; width: 100%; margin: .6rem 0 1rem; font-size: 9.4pt; }
th { background: #166534; color: #fff; text-align: left; padding: .35rem .5rem; }
td { border: 1px solid #d1d5db; padding: .32rem .5rem; vertical-align: top; }
tr:nth-child(even) td { background: #f8fafc; }
blockquote { margin: .8rem 0; padding: .55rem .9rem; border-left: 4px solid #16a34a; background: #f0fdf4; }
blockquote p { margin: .2rem 0; }
a { color: #15803d; text-decoration: none; }
hr { border: none; border-top: 1px solid #d1d5db; margin: 1.4rem 0; }
li { margin: .15rem 0; }
strong { color: #111827; }
h1, h2, h3 { page-break-after: avoid; }
pre, table, blockquote { page-break-inside: avoid; }
"@
@"
<!DOCTYPE html>
<html lang="es"><head><meta charset="utf-8"><title>Documentacion Tecnica — Sistema de Noticias INE</title>
<style>$css</style></head><body>
$body
<script src="https://cdn.jsdelivr.net/npm/mermaid@10/dist/mermaid.min.js"></script>
<script>
  mermaid.initialize({ startOnLoad: true, theme: 'neutral', securityLevel: 'loose',
    flowchart: { htmlLabels: true, useMaxWidth: true },
    sequence:  { useMaxWidth: true },
    er:        { useMaxWidth: true },
    themeVariables: { fontSize: '13px', fontFamily: 'Segoe UI, sans-serif' } });
  window.DOCU_MERMAID_DONE = false;
  window.addEventListener('load', function () {
    setTimeout(function () { window.DOCU_MERMAID_DONE = document.querySelectorAll('pre.mermaid svg').length; }, 3500);
  });
</script>
</body></html>
"@ | Set-Content -Path $html -Encoding UTF8

Write-Host "3) HTML -> PDF (Edge headless, presupuesta tiempo para el render de mermaid)..."
if (Test-Path $pdf) { Remove-Item $pdf -Force }
Start-Process -FilePath $edge -Wait -ArgumentList @(
  '--headless=new','--disable-gpu','--no-pdf-header-footer','--virtual-time-budget=20000',
  "--print-to-pdf=$pdf", "file:///$($html.Replace('\','/'))"
)

if (Test-Path $pdf) {
  Write-Host ("PDF OK: " + $pdf + " (" + [Math]::Round((Get-Item $pdf).Length/1KB) + " KB)")
} else { Write-Error "No se genero el PDF"; exit 1 }
