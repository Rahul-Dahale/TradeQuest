@echo off
title TradeQuest
cd /d "%~dp0"
set "PY="
where py >nul 2>nul && set "PY=py -3"
if not defined PY where python >nul 2>nul && set "PY=python"
if not defined PY (
  echo Python 3 was not found. Install it from https://www.python.org/downloads/ ^(tick "Add python.exe to PATH"^), then run this file again.
  echo Or run:  winget install Python.Python.3.12
  pause
  exit /b 1
)
if not exist google-services.json if not exist "%APPDATA%\TradeQuest\google-services.json" (
  echo google-services.json was not found. Copy it from your Android project ^(app\google-services.json^) into this folder, then run this file again.
  pause
  exit /b 1
)
%PY% tradequest_windows.py
pause
