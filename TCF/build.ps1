param(
    [Parameter(Mandatory=$true)][string]$ServerRoot,
    [Parameter(Mandatory=$true)][string]$ServerRoot26_3,
    [string]$JavaHome=$env:JAVA_HOME
)
$ErrorActionPreference='Stop'
& (Join-Path $PSScriptRoot '../Common/build.ps1') -ServerRoot $ServerRoot -ServerRoot26_3 $ServerRoot26_3 -JavaHome $JavaHome -Modules STA,SkyTrainFolia-TC,TCF -SkipLatest
$dist=Join-Path $PSScriptRoot 'dist/B5.1.12TC.2-TCF0.1.6'
New-Item -ItemType Directory -Force -Path $dist | Out-Null
foreach($file in @('SkyTrainFolia-5.1.12TC.2.jar','TrainCartFolia-B5.1.12TC.2-TCF0.1.6.jar')){Copy-Item -LiteralPath (Join-Path $PSScriptRoot ('../Common/artifacts/'+$file)) -Destination $dist}
Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'README.md'),(Join-Path $PSScriptRoot 'TC_REFERENCE.md'),(Join-Path $PSScriptRoot '../Common/LICENSE') -Destination $dist
$hashes=Get-ChildItem -LiteralPath $dist -File | Where-Object Name -ne 'SHA256.json' | ForEach-Object {@{file=$_.Name;sha256=(Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash}}
$hashes | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $dist 'SHA256.json') -Encoding utf8
Write-Output "TCF matching pair: $dist"
