<#
 Local services for development. Usage: pwsh scripts/dev.ps1 up | down
 Needs the portable tools described in refdocs/guides/env_setup.md.
 Generated passwords and keys stay in the tools folder, outside the repository.
#>
param([ValidateSet('up','down')][string]$Action = 'up')
$ErrorActionPreference = 'Stop'
$T = if ($env:PROMISE_TOOLS) { $env:PROMISE_TOOLS } else { Join-Path $HOME 'tools/promise' }
$java = Join-Path $T 'jdk/bin/java.exe'
$pgbin = Join-Path $T 'pgsql/bin'
$envFile = Join-Path $T 'dev.env'

function Test-Port([int]$Port) { [bool](Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue) }
function New-Password { [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(16)).ToLower() }
function Invoke-Sql([string]$Db, [string]$Sql) {
  $env:PGPASSWORD = (Get-Content (Join-Path $T 'pg.pw') -Raw).Trim()
  try {
    $out = $Sql | & (Join-Path $pgbin 'psql.exe') -h localhost -p 5433 -U promise_admin -d $Db -v ON_ERROR_STOP=1 -qAt
    if ($LASTEXITCODE -ne 0) { throw "SQL failed on $Db" }
    $out
  } finally { Remove-Item Env:PGPASSWORD }
}
function Get-Broker { Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -like '*kafka.Kafka*kafka-safe.properties*' } }

if ($Action -eq 'down') {
  Get-Broker | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -Confirm:$false; 'Kafka stopped' }
  if (Test-Port 5433) { & (Join-Path $pgbin 'pg_ctl.exe') -D (Join-Path $T 'pgdata') -m fast stop | Select-Object -Last 1 }
  return
}

if (-not (Test-Port 5433)) {
  # No -Wait here: it would also wait for the database server, which keeps running.
  Start-Process -FilePath (Join-Path $pgbin 'pg_ctl.exe') -WindowStyle Hidden -ArgumentList @(
    '-D', "`"$(Join-Path $T 'pgdata')`"", '-o', '"-p 5433 -c listen_addresses=localhost"', '-l', "`"$(Join-Path $T 'pg.log')`"", '-w', 'start')
  $sw = [Diagnostics.Stopwatch]::StartNew()
  while (-not (Test-Port 5433)) {
    if ($sw.Elapsed.TotalSeconds -gt 60) { throw "PostgreSQL did not start; see $(Join-Path $T 'pg.log')" }
    Start-Sleep -Milliseconds 500
  }
}
'PostgreSQL ready on 5433'

if (-not (Test-Path $envFile)) {
  $rsa = [Security.Cryptography.RSA]::Create(2048)
  $priv = Join-Path $T 'jwt-private.pem'; $pub = Join-Path $T 'jwt-public.pem'
  Set-Content $priv $rsa.ExportPkcs8PrivateKeyPem(); Set-Content $pub $rsa.ExportSubjectPublicKeyInfoPem()
  @("PROMISE_CORE_DB_PASSWORD=$(New-Password)", "PROMISE_INSIGHTS_DB_PASSWORD=$(New-Password)", "PROMISE_TEST_DB_PASSWORD=$(New-Password)",
    "PROMISE_JWT_SIGNING_KEY_FILE=$priv", "PROMISE_JWT_PUBLIC_KEY_FILE=$pub") | Set-Content $envFile
}
$v = @{}; Get-Content $envFile | ForEach-Object { $k, $x = $_ -split '=', 2; $v[$k] = $x }
# Each demo user has their own password (D-26). A dev.env made before that gets the missing ones added.
foreach ($user in 'aina', 'omar', 'mei') {
  $k = "PROMISE_DEMO_PASSWORD_$($user.ToUpper())"
  if (-not $v[$k]) { $v[$k] = New-Password; Add-Content $envFile "$k=$($v[$k])" }
}

foreach ($db in 'promise', 'promise_test') {
  if (-not (Invoke-Sql 'postgres' "select 1 from pg_database where datname='$db'")) { Invoke-Sql 'postgres' "create database $db" }
}
foreach ($r in @(@('promise_core', 'PROMISE_CORE_DB_PASSWORD'), @('promise_insights', 'PROMISE_INSIGHTS_DB_PASSWORD'), @('promise_test', 'PROMISE_TEST_DB_PASSWORD'))) {
  $verb = if (Invoke-Sql 'postgres' "select 1 from pg_roles where rolname='$($r[0])'") { 'alter' } else { 'create' }
  Invoke-Sql 'postgres' "$verb role $($r[0]) login password '$($v[$r[1]])'"
}
Invoke-Sql 'promise' @'
revoke all on database promise from public;
grant connect on database promise to promise_core, promise_insights;
create schema if not exists core authorization promise_core;
create schema if not exists insights authorization promise_insights;
'@
Invoke-Sql 'promise_test' 'revoke all on database promise_test from public; grant connect, create on database promise_test to promise_test;'
'Databases ready: each service user reaches only its own schema'

if (-not (Get-Broker)) {
  $log = Join-Path $T 'kafka.out'
  Start-Process -FilePath $java -WindowStyle Hidden -WorkingDirectory $T -RedirectStandardOutput $log -RedirectStandardError (Join-Path $T 'kafka.err') -ArgumentList @(
    '-Xms256m', '-Xmx512m', '-cp', "`"$(Join-Path $T 'kafka/libs/*')`"",
    "-Dlog4j2.configurationFile=`"$(([uri](Join-Path $T 'kafka/config/log4j2.yaml')).AbsoluteUri)`"", "-Dkafka.logs.dir=`"$(Join-Path $T 'kafka-logs')`"",
    'kafka.Kafka', "`"$(Join-Path $T 'kafka-safe.properties')`"")
  $sw = [Diagnostics.Stopwatch]::StartNew()
  while (-not (Select-String -Path $log -Pattern 'Kafka Server started' -Quiet -ErrorAction SilentlyContinue)) {
    if ($sw.Elapsed.TotalSeconds -gt 60) { throw "Kafka did not start; see $log" }
    Start-Sleep -Milliseconds 500
  }
}
'Kafka ready on 9092'
"Settings: $envFile"
