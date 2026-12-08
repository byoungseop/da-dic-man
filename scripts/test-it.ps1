<#
일회용 PostgreSQL을 만들어 통합 테스트까지 전체 테스트를 돌리고 지운다. 설치된 PostgreSQL 서비스와 dadic DB는 쓰지 않는다.
사용: powershell -ExecutionPolicy Bypass -File scripts\test-it.ps1 [-PgBin "C:\Program Files\PostgreSQL\18\bin"] [-Port 55433]
#>
param(
    [string]$PgBin,
    [int]$Port = 55433
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

if (-not $PgBin) {
    $found = Get-Command pg_ctl -ErrorAction SilentlyContinue
    if ($found) { $PgBin = Split-Path -Parent $found.Source }
}
if (-not $PgBin -or -not (Test-Path (Join-Path $PgBin 'pg_ctl.exe'))) {
    throw 'PostgreSQL의 bin 폴더를 찾지 못했습니다. -PgBin으로 지정하세요.'
}

$work = Join-Path ([IO.Path]::GetTempPath()) ('dadic-it-' + [guid]::NewGuid().ToString('N'))
$data = Join-Path $work 'data'
$names = 'DADIC_IT_URL', 'DADIC_IT_USER', 'DADIC_IT_PASSWORD', 'PGCLIENTENCODING'
$saved = @{}
foreach ($name in $names) { $saved[$name] = [Environment]::GetEnvironmentVariable($name) }
$started = $false
$exitCode = 1

function Assert-Done([string]$step) {
    if ($LASTEXITCODE -ne 0) { throw "$step 실패(종료 코드 $LASTEXITCODE)" }
}

try {
    New-Item -ItemType Directory -Path $work | Out-Null
    & (Join-Path $PgBin 'initdb.exe') -D $data -U postgres --auth=trust -E UTF8 --locale=C | Out-Null
    Assert-Done 'DB 초기화'

    # pg_ctl이 띄운 서버가 이 창의 입출력을 물려받으면 끝나지 않으므로 별도 창에서 시작한다
    $arguments = "start -w -D `"$data`" -l `"$work\server.log`" -o `"-p $Port -h 127.0.0.1`""
    $start = Start-Process (Join-Path $PgBin 'pg_ctl.exe') -ArgumentList $arguments -WindowStyle Hidden -PassThru
    $null = $start.Handle
    $start.WaitForExit()
    if ($start.ExitCode -ne 0) { throw "DB 시작 실패. 포트 $Port 가 사용 중이면 -Port로 바꾸세요." }
    $started = $true

    $env:PGCLIENTENCODING = 'UTF8'
    $connect = '-h', '127.0.0.1', '-p', $Port, '-U', 'postgres'
    & (Join-Path $PgBin 'createdb.exe') @connect dadic_it
    Assert-Done 'dadic_it 만들기'
    foreach ($script in '01-create-tables.sql', '02-initial-data.sql') {
        & (Join-Path $PgBin 'psql.exe') @connect -d dadic_it -v ON_ERROR_STOP=1 -q -f (Join-Path $root "docs\data-design\ddl\$script") | Out-Null
        Assert-Done $script
    }

    $env:DADIC_IT_URL = "jdbc:postgresql://127.0.0.1:$Port/dadic_it"
    $env:DADIC_IT_USER = 'postgres'
    $env:DADIC_IT_PASSWORD = 'unused'
    # 데몬이 남으면 출력을 파이프로 넘겼을 때 명령이 끝나지 않는다
    & (Join-Path $root 'gradlew.bat') -p $root test --rerun-tasks --no-daemon
    $exitCode = $LASTEXITCODE

    if ($exitCode -eq 0) {
        [xml]$result = Get-Content -Raw -Encoding UTF8 (Join-Path $root 'build\test-results\test\TEST-dadic.FlowIT.xml')
        if ([int]$result.testsuite.tests -eq 0 -or [int]$result.testsuite.skipped -ne 0) {
            throw '통합 테스트가 건너뛰어졌습니다.'
        }
        Write-Host "통합 테스트 $($result.testsuite.tests)개를 포함해 통과했습니다."
    }
}
finally {
    if ($started) { & (Join-Path $PgBin 'pg_ctl.exe') stop -w -D $data | Out-Null }
    foreach ($name in $names) { [Environment]::SetEnvironmentVariable($name, $saved[$name]) }
    if (Test-Path $work) { Remove-Item -Recurse -Force $work }
}

exit $exitCode
