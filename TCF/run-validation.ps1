param([Parameter(Mandatory)][string]$ServerRoot,[Parameter(Mandatory)][string]$World,[string[]]$Scenarios=@('railway'))
$ErrorActionPreference='Stop'
$root=(Resolve-Path $ServerRoot).Path
if([IO.File]::ReadAllText((Join-Path $root 'server.properties')) -notmatch '(?m)^server-port=25585\s*$'){throw 'Only the disposable validation server on port 25585 is allowed'}
$pidPath=Join-Path $root 'server.pid'
if(Test-Path $pidPath){$serverPid=[int](Get-Content $pidPath);if(Get-Process -Id $serverPid -ErrorAction SilentlyContinue){& (Join-Path $root 'server-command.ps1') -Command stop;Wait-Process -Id $serverPid -Timeout 20 -ErrorAction SilentlyContinue;if(Get-Process -Id $serverPid -ErrorAction SilentlyContinue){throw 'Validation server did not stop'}}}
$archive=Join-Path $root ('validation-archive/'+(Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Force $archive | Out-Null
foreach($file in @('logs/latest.log','plugins/SkyTrainFolia/trains.yml')){if(Test-Path (Join-Path $root $file)){Move-Item -LiteralPath (Join-Path $root $file) -Destination $archive}}
Get-ChildItem -LiteralPath (Join-Path $root 'plugins') -Filter '*.jar' | Move-Item -Destination $archive
$suite=Split-Path $PSScriptRoot -Parent
Copy-Item -LiteralPath (Join-Path $suite 'Common/artifacts/SkyTrainFolia-5.1.12TC.2.jar'),(Join-Path $suite 'Common/artifacts/TrainCartFolia-B5.1.12TC.2-TCF0.1.6.jar') -Destination (Join-Path $root 'plugins')
foreach($scenario in $Scenarios){& (Join-Path $PSScriptRoot 'build-probe.ps1') -ServerRoot $root -Scenario $scenario;Move-Item -LiteralPath (Join-Path $root 'plugins/TCFSmokeProbe.jar') -Destination (Join-Path $root ('plugins/Validation-'+$scenario+'.jar'))}
$properties=Join-Path $root 'server.properties'
[IO.File]::WriteAllText($properties,([IO.File]::ReadAllText($properties) -replace '(?m)^level-name=.*',('level-name='+$World)))
$process=Start-Process -FilePath 'C:/Program Files/Java/jdk-25.0.4/bin/java.exe' -ArgumentList @('-Xms256M','-Xmx1G','--enable-native-access=ALL-UNNAMED','-jar','shiroha-26.3-dev-26.3-523-d1c0c44.jar','--nogui') -WorkingDirectory $root -WindowStyle Hidden -RedirectStandardOutput (Join-Path $root 'console.out.log') -RedirectStandardError (Join-Path $root 'console.err.log') -PassThru
$process.Id | Set-Content $pidPath
Write-Output ('Validation running: '+$World+'; PID '+$process.Id)
