param([Parameter(Mandatory=$true)][string]$DocumentPath, [Parameter(Mandatory=$true)][string]$PdfPath)
$ErrorActionPreference = 'Stop'
$reportWord = New-Object -ComObject Word.Application
$reportWord.Visible = $false
$reportWord.DisplayAlerts = 0
try {
    $reportDoc = $reportWord.Documents.Open($DocumentPath, $false, $true)
    try { $reportDoc.ExportAsFixedFormat($PdfPath, 17) }
    finally { $reportDoc.Close(0) }
} finally { $reportWord.Quit(0) }
