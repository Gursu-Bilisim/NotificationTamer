@echo off
rem Yayin imza anahtarini olusturur ya da bu bilgisayar icin parolasini kurar.
rem Ayrintilar: imza-anahtari.ps1 ve OKUBENI.md, "Imza ve yayin" bolumu.
chcp 65001 >nul
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0imza-anahtari.ps1"
echo.
pause
