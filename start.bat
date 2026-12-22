@echo off
setlocal
cd /d "%~dp0"
if exist .venv\Scripts\python.exe goto dependencies
python --version >nul 2>&1
if errorlevel 1 (
 echo Python unavailable. Install Python 3.11 or newer and enable PATH.
 pause
 exit /b 1
)
python -m venv .venv
if errorlevel 1 goto failed
:dependencies
.venv\Scripts\python.exe -m pip --version >nul 2>&1
if not errorlevel 1 goto check_dependencies
echo Preparing pip for the project environment...
.venv\Scripts\python.exe -m ensurepip --upgrade
if errorlevel 1 goto failed
:check_dependencies
if not exist .venv\requirements.installed goto install
fc /b requirements.txt .venv\requirements.installed >nul 2>&1
if not errorlevel 1 goto launch
:install
.venv\Scripts\python.exe -m pip install -r requirements.txt
if errorlevel 1 goto failed
copy /y requirements.txt .venv\requirements.installed >nul
:launch
.venv\Scripts\python.exe run.py %*
if errorlevel 1 goto failed
exit /b 0
:failed
echo Startup failed. Review the message above.
pause
exit /b 1
