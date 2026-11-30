<#
 Starts both built services as separate processes and follows one claim from REST to Insights.
 Usage: pwsh scripts/dev.ps1 up; mvnw -DskipTests package; pwsh scripts/smoke.ps1
#>
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$T = if ($env:PROMISE_TOOLS) { $env:PROMISE_TOOLS } else { Join-Path $HOME 'tools/promise' }
$java = Join-Path $T 'jdk/bin/java.exe'
Get-Content (Join-Path $T 'dev.env') | ForEach-Object { $k, $x = $_ -split '=', 2; Set-Item "Env:$k" $x }
$logs = Join-Path ([IO.Path]::GetTempPath()) 'promise-smoke'; New-Item -ItemType Directory -Force $logs | Out-Null
$core = 'http://localhost:8081'; $ins = 'http://localhost:8082'
$procs = @{}

function Start-App([string]$Name, [string]$Url, [string[]]$Extra) {
  $jar = Get-ChildItem (Join-Path $root "$Name/target/$Name-*.jar") | Select-Object -First 1
  if (-not $jar) { throw "$Name is not built" }
  $p = Start-Process $java -PassThru -WindowStyle Hidden -ArgumentList (@('-Xmx256m', '-jar', "`"$($jar.FullName)`"") + $Extra) `
    -RedirectStandardOutput (Join-Path $logs "$Name.log") -RedirectStandardError (Join-Path $logs "$Name.err")
  $script:procs[$Name] = $p
  for ($i = 0; $i -lt 120; $i++) {
    if ($p.HasExited) { throw "$Name exited; see $logs" }
    try { if ((Invoke-RestMethod "$Url/actuator/health/readiness" -TimeoutSec 2).status -eq 'UP') { return } } catch { }
    Start-Sleep -Milliseconds 500
  }
  throw "$Name not ready; see $logs"
}
function Get-Token([string]$User) {
  (Invoke-RestMethod "$core/api/auth/login" -Method Post -ContentType 'application/json' -Body (@{ username = $User; password = $env:PROMISE_DEMO_PASSWORD } | ConvertTo-Json)).accessToken
}
function Get-Exposure { Invoke-RestMethod "$ins/api/insights/exposure" -Headers @{ Authorization = "Bearer $(Get-Token 'mei')" } }
function Get-Motor { $r = (Get-Exposure).rows | Where-Object { $_.line -eq 'MOTOR' -and $_.currency -eq 'MYR' }; if ($r) { [decimal]$r.exposure } else { [decimal]0 } }
function Send-Claim {
  Invoke-RestMethod "$core/api/claims" -Method Post -ContentType 'application/json' -Headers @{ Authorization = "Bearer $(Get-Token 'aina')"; 'Idempotency-Key' = [guid]::NewGuid().ToString() } `
    -Body (@{ policyId = '00000000-0000-0000-0000-000000000065'; incidentDate = (Get-Date).AddDays(-1).ToString('yyyy-MM-dd'); location = 'Jalan Test'; description = 'Rear bumper hit at a junction' } | ConvertTo-Json)
}
# After a crash (Stop-Process -Force), Kafka keeps the dead consumer's place until its session times out
# (45 s by default), so recovery can take up to about a minute. Returns the seconds it took.
function Wait-Motor([decimal]$Expected) {
  $sw = [Diagnostics.Stopwatch]::StartNew()
  while ($sw.Elapsed.TotalSeconds -lt 90) { if ((Get-Motor) -eq $Expected) { return [int]$sw.Elapsed.TotalSeconds }; Start-Sleep -Milliseconds 500 }
  throw "Exposure is $(Get-Motor), expected $Expected"
}

try {
  Start-App 'claims-core' $core @('--spring.profiles.active=demo'); Start-App 'insights' $ins @()
  'Both services are ready'
  $before = Get-Motor
  $c = Send-Claim; $null = Wait-Motor ($before + 5000)
  "PASS $($c.claimNumber) reached Insights: exposure $before -> $($before + 5000)"
  Stop-Process -Id $procs['insights'].Id -Force -Confirm:$false
  $c2 = Send-Claim
  "PASS $($c2.claimNumber) accepted while Insights was stopped"
  Start-Sleep 1; Start-App 'insights' $ins @(); $took = Wait-Motor ($before + 10000)
  "PASS Insights caught up $took s after restarting from a crash: exposure $($before + 10000)"
  $procs.GetEnumerator() | ForEach-Object { '{0} RAM {1:N0} MB' -f $_.Key, ((Get-Process -Id $_.Value.Id).WorkingSet64 / 1MB) }
} finally {
  $procs.Values | Where-Object { -not $_.HasExited } | ForEach-Object { Stop-Process -Id $_.Id -Force -Confirm:$false }
}
