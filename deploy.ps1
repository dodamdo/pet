<#
  나에개, 반하냥 관리 시스템 배포 스크립트

  사용법 (PowerShell, 프로젝트 폴더에서):
      .\deploy.ps1            # 빌드 → 업로드 → 백업 → 재시작 → 확인
      .\deploy.ps1 -SkipBuild # 이미 만든 jar 로 배포
      .\deploy.ps1 -Rollback  # 바로 전 버전으로 되돌리기

  새 버전이 정상적으로 켜지지 않으면 자동으로 이전 버전으로 되돌립니다.
  서버 설정(DB 비밀번호 등)은 서버의 /home/ubuntu/application.yml 에 있습니다.
#>
param(
    [string]$Server = "ubuntu@152.67.208.206",
    [string]$Key = "$HOME\.ssh\oci.key",
    [switch]$SkipBuild,
    [switch]$Rollback
)
$ErrorActionPreference = "Continue"
[Console]::OutputEncoding = [Text.Encoding]::UTF8
Set-Location $PSScriptRoot
$jarName = "pet-0.0.1-SNAPSHOT.jar"

function Invoke-Remote([string]$script) {
    # 스크립트를 서버의 임시 파일로 보낸 뒤 실행 (따옴표·한글 문제 방지)
    $b64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes(($script -replace "`r", "")))
    ssh -o BatchMode=yes -o ConnectTimeout=15 -i $Key $Server "echo $b64 | base64 -d > /tmp/pet-deploy.sh && bash -n /tmp/pet-deploy.sh && bash /tmp/pet-deploy.sh; rc=`$?; rm -f /tmp/pet-deploy.sh; exit `$rc" | Out-Host
    return $LASTEXITCODE
}

# 서버에서 재시작 후 정상 기동을 기다리는 스크립트 (성공 0, 실패 1)
$waitScript = @'
SINCE="$1"
for i in $(seq 1 60); do
  sleep 5
  LOG=$(sudo journalctl -u pet-app --since "$SINCE" --no-pager 2>/dev/null)
  if echo "$LOG" | grep -q "Started PetApplication"; then
    code=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/login)
    echo "기동 완료 (로그인 화면 응답 $code, $((i*5))초)"
    [ "$code" = "200" ] && exit 0 || exit 1
  fi
  if echo "$LOG" | grep -qE "APPLICATION FAILED|Application run failed|status=1/FAILURE"; then
    echo "기동 실패:"; echo "$LOG" | grep -E "Caused by|ORA-|FAILED" | tail -5 | cut -c1-200
    exit 1
  fi
  [ $((i % 6)) -eq 0 ] && echo "  기동 대기 중... $((i*5))초"
done
echo "시간 초과 (5분)"; exit 1
'@

if ($Rollback) {
    Write-Host "▶ 이전 버전으로 되돌리는 중..." -ForegroundColor Yellow
    $code = Invoke-Remote @"
set -e
cd /home/ubuntu
LAST=`$(ls -t backup/$jarName.* 2>/dev/null | head -1)
[ -z "`$LAST" ] && { echo "백업 파일이 없습니다"; exit 1; }
echo "복원: `$LAST"
cp "`$LAST" $jarName
SINCE=`$(date '+%Y-%m-%d %H:%M:%S')
sudo systemctl restart pet-app
bash -s "`$SINCE" <<'WAIT'
$waitScript
WAIT
"@
    if ($code -eq 0) { Write-Host "✔ 되돌리기 완료" -ForegroundColor Green } else { Write-Host "✖ 되돌리기 실패 — 서버 로그를 확인하세요" -ForegroundColor Red }
    exit $code
}

# 1) 빌드
if (-not $SkipBuild) {
    Write-Host "▶ 1/4 빌드 중..." -ForegroundColor Cyan
    if (-not $env:JAVA_HOME) {
        $jdk = Get-ChildItem "C:\Program Files\Microsoft" -Filter "jdk-17*" -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($jdk) { $env:JAVA_HOME = $jdk.FullName; $env:Path = "$($jdk.FullName)\bin;$env:Path" }
    }
    & .\gradlew.bat bootJar --no-daemon -q
    if ($LASTEXITCODE -ne 0) { Write-Host "✖ 빌드 실패" -ForegroundColor Red; exit 1 }
}
$jar = Join-Path $PSScriptRoot "build\libs\$jarName"
if (-not (Test-Path $jar)) { Write-Host "✖ $jar 가 없습니다" -ForegroundColor Red; exit 1 }
Write-Host ("   jar: {0:N1} MB" -f ((Get-Item $jar).Length / 1MB))

# 2) 업로드 (임시 이름으로 올린 뒤 교체 → 업로드 중에도 서비스는 그대로)
Write-Host "▶ 2/4 서버로 업로드 중..." -ForegroundColor Cyan
scp -o BatchMode=yes -i $Key $jar "${Server}:/home/ubuntu/$jarName.new"
if ($LASTEXITCODE -ne 0) { Write-Host "✖ 업로드 실패" -ForegroundColor Red; exit 1 }

# 3) 백업 후 교체, 재시작, 4) 확인 — 실패하면 자동 되돌리기
Write-Host "▶ 3/4 백업 후 교체·재시작 (기동에 2~3분 걸립니다)..." -ForegroundColor Cyan
$code = Invoke-Remote @"
set -e
cd /home/ubuntu
mkdir -p backup
STAMP=`$(date +%Y%m%d-%H%M%S)
cp $jarName backup/$jarName.`$STAMP
echo "   백업: backup/$jarName.`$STAMP"
ls -t backup/$jarName.* | tail -n +6 | xargs -r rm -f   # 백업은 최근 5개만 보관
mv $jarName.new $jarName
SINCE=`$(date '+%Y-%m-%d %H:%M:%S')
sudo systemctl restart pet-app
echo "▶ 4/4 기동 확인 중..."
if bash -s "`$SINCE" <<'WAIT'
$waitScript
WAIT
then
  exit 0
else
  echo "새 버전 기동 실패 → 이전 버전으로 자동 복원합니다"
  cp backup/$jarName.`$STAMP $jarName
  SINCE=`$(date '+%Y-%m-%d %H:%M:%S')
  sudo systemctl restart pet-app
  bash -s "`$SINCE" <<'WAIT'
$waitScript
WAIT
  exit 2
fi
"@

switch ($code) {
    0 { Write-Host "✔ 배포 완료: http://152.67.208.206:8080" -ForegroundColor Green }
    2 { Write-Host "✖ 새 버전에 문제가 있어 이전 버전으로 되돌렸습니다" -ForegroundColor Red }
    default { Write-Host "✖ 배포 중 오류 (코드 $code) — 서버 상태를 확인하세요" -ForegroundColor Red }
}
exit $code
