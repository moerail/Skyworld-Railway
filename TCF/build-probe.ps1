param([string]$ServerRoot,[string]$JavaHome='C:/Program Files/Java/jdk-25.0.4',[ValidateSet('railway','spawn','push','directions','rolling','destination','switcher','native','spawnmatrix')][string]$Scenario='railway')
$ErrorActionPreference='Stop'
$server=(Resolve-Path -LiteralPath $ServerRoot).Path
$suite=Split-Path $PSScriptRoot -Parent
$build=Join-Path $PSScriptRoot ('target/probe-'+[Guid]::NewGuid().ToString('N'))
$classes=Join-Path $build 'classes';New-Item -ItemType Directory -Force -Path $classes | Out-Null
$dependencies=@((Join-Path $server 'versions/26.3/shiroha-26.3.jar'))+@(Get-ChildItem -LiteralPath (Join-Path $server 'libraries') -Filter '*.jar' -Recurse | ForEach-Object FullName)+@((Join-Path $suite 'Common/artifacts/SkyTrainFolia-5.1.12TC.2.jar'))
$arguments=@('-encoding','UTF-8','--release','25','-cp',('"'+($dependencies -join ';').Replace('\','/')+'"'),'-d',('"'+$classes.Replace('\','/')+'"'))+@(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src/test-server/java') -Filter '*.java' -Recurse | ForEach-Object {'"'+$_.FullName.Replace('\','/')+'"'})
$argfile=Join-Path $build 'compile.args';[IO.File]::WriteAllLines($argfile,$arguments,[Text.UTF8Encoding]::new($false))
& (Join-Path $JavaHome 'bin/javac.exe') "@$argfile";if($LASTEXITCODE -ne 0){throw 'Probe compilation failed'}
$metadata=switch($Scenario){'spawn'{'spawn-probe.yml'}'push'{'push-probe.yml'}'directions'{'direction-probe.yml'}'rolling'{'rolling-probe.yml'}'destination'{'destination-probe.yml'}'switcher'{'switcher-probe.yml'}'native'{'native-probe.yml'}'spawnmatrix'{'spawn-matrix-probe.yml'}default{'plugin.yml'}}
Copy-Item -LiteralPath (Join-Path $PSScriptRoot ('src/test-server/resources/'+$metadata)) -Destination (Join-Path $classes 'plugin.yml')
& (Join-Path $JavaHome 'bin/jar.exe') --create --file (Join-Path $server 'plugins/TCFSmokeProbe.jar') -C $classes .
if($LASTEXITCODE -ne 0){throw 'Probe packaging failed'}
