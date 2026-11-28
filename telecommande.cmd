@echo off
rem Double-click: phone remote for the slides (see tools\remote\telecommande.py).
where python >nul 2>nul && (python "%~dp0tools\remote\telecommande.py") || (C:\Python313\python.exe "%~dp0tools\remote\telecommande.py")
pause
