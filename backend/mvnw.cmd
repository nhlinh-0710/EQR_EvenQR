@echo off
setlocal enabledelayedexpansion

set "MAVEN_VERSION=3.9.9"
set "MAVEN_DIST_URL=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%MAVEN_VERSION%/apache-maven-%MAVEN_VERSION%-bin.zip"
set "WRAPPER_HOME=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MAVEN_VERSION%"
set "MVN_BIN=%WRAPPER_HOME%\apache-maven-%MAVEN_VERSION%\bin\mvn.cmd"

if exist "%MVN_BIN%" goto run_maven

echo [MVNW] Dang tai Apache Maven %MAVEN_VERSION% (chi tai 1 lan duy nhat)...
if not exist "%WRAPPER_HOME%" mkdir "%WRAPPER_HOME%"
set "ZIP_FILE=%WRAPPER_HOME%\apache-maven-%MAVEN_VERSION%-bin.zip"

powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ProgressPreference='SilentlyContinue'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -Uri '%MAVEN_DIST_URL%' -OutFile '%ZIP_FILE%'; Expand-Archive -Path '%ZIP_FILE%' -DestinationPath '%WRAPPER_HOME%' -Force; Remove-Item '%ZIP_FILE%' -Force"

if errorlevel 1 (
  echo [MVNW] Khong the tai Apache Maven %MAVEN_VERSION%. Vui long kiem tra ket noi mang hoac cai dat Maven thu cong.
  exit /b 1
)

if not exist "%MVN_BIN%" (
  echo [MVNW] Khong tim thay %MVN_BIN% sau khi giai nen.
  exit /b 1
)

:run_maven
call "%MVN_BIN%" %*
exit /b %ERRORLEVEL%
