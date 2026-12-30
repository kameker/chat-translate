@echo off
setlocal
cd /d "%~dp0"
if exist "%USERPROFILE%\.jdks\ms-21.0.10\bin\java.exe" set "JAVA_HOME=%USERPROFILE%\.jdks\ms-21.0.10"
for %%V in (1.21.1 1.21.4 1.21.5 1.21.8 1.21.11) do (
    echo Building Chat Translate for NeoForge %%V
    call gradlew.bat --project-cache-dir ".gradle\release-%%V" -PreleaseBuild --max-workers=3 -Pmc=%%V build %*
    if errorlevel 1 exit /b 1
)
echo All five builds are in build\libs
