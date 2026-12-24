@echo off
title Build TradeQuest.exe
cd /d "%~dp0"
set "PY="
where py >nul 2>nul && set "PY=py -3"
if not defined PY where python >nul 2>nul && set "PY=python"
if not defined PY (
  echo Python 3 was not found. Install it from https://www.python.org/downloads/ first.
  pause
  exit /b 1
)
%PY% -m pip install --upgrade pyinstaller
%PY% -m PyInstaller --noconfirm --onefile --noconsole --name TradeQuest --add-data "web;web" tradequest_windows.py
if exist google-services.json copy /y google-services.json dist\ >nul
if exist settings.json copy /y settings.json dist\ >nul
echo.
echo Done. Your program is dist\TradeQuest.exe
echo Keep google-services.json in the same folder as TradeQuest.exe.
pause
