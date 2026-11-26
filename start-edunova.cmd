@echo off
rem Double-click to start EduNova+ (database, server, web app, Moodle course copy).
rem Pass -SkipBuild to skip compiling the server, or -Stop to shut everything down.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-edunova.ps1" %*
pause
