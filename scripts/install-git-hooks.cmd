@echo off
setlocal
for /f "delims=" %%i in ('git rev-parse --show-toplevel') do set "REPO_ROOT=%%i"
if errorlevel 1 exit /b 1
cd /d "%REPO_ROOT%"
git config core.hooksPath .githooks
if errorlevel 1 exit /b 1
echo Installed ModVoxel git hooks via core.hooksPath=.githooks
echo Verify with: git config --get core.hooksPath
exit /b 0
