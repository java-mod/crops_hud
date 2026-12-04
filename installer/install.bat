@echo off
rem 같은 폴더의 install.ps1 을 실행한다. (인터넷에서 다른 스크립트를 내려받지 않는다.)
title Crop HUD installer
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0install.ps1" %*
if errorlevel 1 pause
