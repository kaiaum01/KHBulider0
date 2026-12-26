param([string]$OutputDir = "$PSScriptRoot\bin")
$ErrorActionPreference = 'Stop'
$fx = "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319"
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null
$exe = Join-Path $OutputDir "KH-Engenharia-PC-v2.6.0.exe"
$source = (Get-ChildItem -Path "$PSScriptRoot\*.cs").FullName
$resources = @("/resource:$PSScriptRoot\Studio.xaml,Studio.xaml")
$logoPath = Join-Path $PSScriptRoot "..\app\src\main\res\drawable\ic_kh_admin_logo.png"
if (Test-Path $logoPath) {
    $resources += "/resource:$logoPath,kh_logo.png"
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$assets = Join-Path $PSScriptRoot '../app/src/main/assets'
$pack = Join-Path $OutputDir 'catalog.pack'
$stream = [IO.File]::Create($pack)
try {
    $zip = [IO.Compression.ZipArchive]::new($stream, [IO.Compression.ZipArchiveMode]::Create)
    try {
        $entries = @('catalog.json')
        foreach ($item in (Get-Content "$assets/catalog.json" -Encoding UTF8 -Raw | ConvertFrom-Json)) {
            $entries += $item.modelPath, $item.iconPath
        }
        foreach ($entry in ($entries | Select-Object -Unique)) {
            [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, (Join-Path $assets $entry), $entry) | Out-Null
        }
    } finally { $zip.Dispose() }
} finally { $stream.Dispose() }
$resources += "/resource:$pack,catalog.pack"
& "$fx\csc.exe" /nologo /target:winexe /platform:anycpu /optimize+ /codepage:65001 "/out:$exe" "/lib:$fx\WPF" /r:WindowsBase.dll,PresentationCore.dll,PresentationFramework.dll,System.Xaml.dll,System.Web.Extensions.dll,System.IO.Compression.dll,ReachFramework.dll,System.Printing.dll $resources $source
if ($LASTEXITCODE -ne 0) { throw "C# compilation failed" }
$test = Start-Process -FilePath $exe -ArgumentList '--check' -WindowStyle Hidden -Wait -PassThru
if ($test.ExitCode -ne 0) { throw "Editor check failed. See $exe.log" }
Write-Output $exe
