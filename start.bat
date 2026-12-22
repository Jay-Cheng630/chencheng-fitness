@echo off
setlocal
cd /d "%~dp0"
if not exist .venv\Scripts\python.exe (
 python -m venv .venv
 if errorlevel 1 goto failed
)
.venv\Scripts\python.exe -m pip --version >nul 2>&1
if errorlevel 1 .venv\Scripts\python.exe -m ensurepip --upgrade
if errorlevel 1 goto failed
if not exist .venv\desktop-requirements.installed goto install
fc /b requirements.txt .venv\desktop-requirements.installed >nul 2>&1
if not errorlevel 1 goto launch
:install
.venv\Scripts\python.exe -m pip install -r requirements.txt
if errorlevel 1 goto failed
copy /y requirements.txt .venv\desktop-requirements.installed >nul
:launch
.venv\Scripts\python.exe run.py %*
if not errorlevel 1 exit /b 0
:failed
echo Startup failed. Review the message above.
pause
exit /b 1
