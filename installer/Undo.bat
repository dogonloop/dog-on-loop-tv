@echo off
title Dog on Loop TV
if not exist "%~dp0install.ps1" (
  echo.
  echo   Please right-click the zip file, choose "Extract All", and start this from the new folder.
  echo.
  pause
  exit /b 1
)
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0install.ps1" -Undo
set "result=%errorlevel%"
pause
exit /b %result%
