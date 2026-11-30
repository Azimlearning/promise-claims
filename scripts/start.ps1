<#
 Starts everything for trying the app by hand.
   pwsh scripts/start.ps1          # database, Kafka, both services, web app on http://localhost:4200
   pwsh scripts/start.ps1 stop
 Needs the tools described in refdocs/guides/env_setup.md. Logs go to the temp folder.
#>
param([ValidateSet('start', 'stop')][string]$Action = 'start')
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$web = Join-Path $root 'web'
$T = if ($env:PROMISE_TOOLS) { $env:PROMISE_TOOLS } else { Join-Path $HOME 'tools/promise' }
$java = Join-Path $T 'jdk/bin/java.exe'
$node = Join-Path $T 'node/node.exe'
$logs = Join-Path ([IO.Path]::GetTempPath()) 'promise-run'

# Only processes started from this folder, so other Java or Angular projects are left alone.
function Get-AppProcess {
  Get-CimInstance Win32_Process -Filter "Name='java.exe' or Name='node.exe'" | Where-Object {
    $_.CommandLine -like "*$root*.jar*" -or $_.CommandLine -like "*$root*ng.js*serve*"
  }
}

if ($Action -eq 'stop') {
  Get-AppProcess | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -Confirm:$false }
  & (Join-Path $PSScriptRoot 'dev.ps1') down
  'Stopped.'
  return
}

if (Get-AppProcess) { throw 'Already running. Stop it first: pwsh scripts/start.ps1 stop' }
& (Join-Path $PSScriptRoot 'dev.ps1') up
Get-Content (Join-Path $T 'dev.env') | ForEach-Object { $k, $v = $_ -split '=', 2; Set-Item "Env:$k" $v }
$env:JAVA_HOME = Join-Path $T 'jdk'
$env:PATH = "$(Join-Path $T 'node');$env:PATH"
$env:NG_CLI_ANALYTICS = 'false'

'Building both services (about a minute)...'
& (Join-Path $T 'maven/bin/mvn.cmd') -q -B -ntp -f (Join-Path $root 'pom.xml') -DskipTests clean package
if ($LASTEXITCODE) { throw 'The build failed.' }

if (-not (Test-Path (Join-Path $web 'node_modules'))) {
  'Installing web packages (first run only)...'
  Push-Location $web
  try { & (Join-Path $T 'node/npm.cmd') ci --no-audit --no-fund; if ($LASTEXITCODE) { throw 'npm ci failed.' } }
  finally { Pop-Location }
}

New-Item -ItemType Directory -Force $logs | Out-Null
function Start-Part([string]$Name, [string]$Exe, [string[]]$Arguments, [string]$Folder, [string]$ReadyUrl) {
  $p = Start-Process $Exe -ArgumentList $Arguments -WorkingDirectory $Folder -WindowStyle Hidden -PassThru `
    -RedirectStandardOutput (Join-Path $logs "$Name.log") -RedirectStandardError (Join-Path $logs "$Name.err")
  for ($i = 0; $i -lt 180; $i++) {
    if ($p.HasExited) { throw "$Name stopped while starting. See $logs" }
    try { Invoke-WebRequest $ReadyUrl -TimeoutSec 2 | Out-Null; "$Name is ready"; return } catch { Start-Sleep 1 }
  }
  throw "$Name did not start in time. See $logs"
}
function Get-Jar([string]$Module) { (Get-ChildItem (Join-Path $root "$Module/target/$Module-*.jar") | Select-Object -First 1).FullName }

Start-Part 'claims-core' $java @('-Xmx256m', '-jar', "`"$(Get-Jar 'claims-core')`"", '--spring.profiles.active=demo') $root 'http://localhost:8081/actuator/health/readiness'
Start-Part 'insights' $java @('-Xmx256m', '-jar', "`"$(Get-Jar 'insights')`"") $root 'http://localhost:8082/actuator/health/readiness'
$ng = Join-Path $web 'node_modules\@angular\cli\bin\ng.js'
Start-Part 'web' $node @("`"$ng`"", 'serve', '--port', '4200') $web 'http://localhost:4200'

''
'Open http://localhost:4200'
'Users: aina (claimant), omar (officer), mei (manager). Each has their own password:'
"  Select-String PROMISE_DEMO `"$(Join-Path $T 'dev.env')`""
'Stop with: pwsh scripts/start.ps1 stop'
